package com.billing.service;

import com.billing.dao.PrintCustomizationDao;
import com.billing.dto.PrintHeaderDTO;
import com.billing.entity.PrintCustomization;
import com.billing.util.ShopLogoUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Group-keyed in-memory cache for the print header.
 *
 * <p>The first print for a GROUP_ID loads BLOOMBUDDY_PRINT_CUSTOMIZATION and
 * builds a ready-to-render {@link PrintHeaderDTO}. Later prints for the same
 * group are served from memory. Missing configurations are cached as an empty
 * DTO too, so a group without customization does not hit the database on every
 * print.</p>
 *
 * <p>Thread safety: {@link ConcurrentHashMap#computeIfAbsent} guarantees a
 * single published value per group. Under a race the loader may run twice, but
 * both copies are identical, so no lock is required on the read path.</p>
 *
 * <p>Multi-instance deployments: this cache lives inside one JVM. With more
 * than one application server each node caches its own copy, so a save on node
 * A would not update node B. Use a shared cache (Redis/Hazelcast) or publish a
 * cache-eviction event to every node. A short TTL is only a fallback; without
 * it, different nodes can keep serving different headers until restart.</p>
 */
@Service
public class PrintHeaderProvider {

    private static final Logger logger = LoggerFactory.getLogger(PrintHeaderProvider.class);

    private static final Set<String> RELIGIONS = Set.of("CHRISTIAN", "HINDU", "MUSLIM");
    private static final Map<String, String> DEFAULT_SYMBOLS = Map.of(
            "CHRISTIAN", "LC",
            "HINDU", "OM",
            "MUSLIM", "CS");
    private static final String DEFAULT_EMBLEM = "1";
    private static final String DEFAULT_PALETTE = "1";
    private static final String DEFAULT_LAYOUT = "1";
    private static final String DEFAULT_EMBLEM_POSITION = "1";
    private static final String RELIGION_LOGO_DIR = "religion-logos/";
    private static final String RELIGION_LOGO_CLASSPATH = "static/religion-logos/";

    private final PrintCustomizationDao dao;

    /** groupId -> fully built header. Empty headers are cached as well. */
    private final ConcurrentHashMap<Long, PrintHeaderDTO> cache = new ConcurrentHashMap<>();

    @Autowired
    public PrintHeaderProvider(PrintCustomizationDao dao) {
        this.dao = dao;
    }

    /**
     * Return the cached header for the group, loading it on first use.
     * The group id always comes from the server-side GroupContext, never from
     * the request body or query string.
     */
    public PrintHeaderDTO getHeader(Long groupId) {
        if (groupId == null || groupId <= 0L) {
            return PrintHeaderDTO.empty();
        }
        return cache.computeIfAbsent(groupId, this::load);
    }

    /** Drop one group so the next print reloads it (called after save/update). */
    public void evict(Long groupId) {
        if (groupId != null) {
            cache.remove(groupId);
        }
    }

    /** Drop everything; useful for tests or an administrative refresh. */
    public void clear() {
        cache.clear();
    }

    private PrintHeaderDTO load(Long groupId) {
        PrintCustomization config;
        try {
            config = dao.findByGroupId(groupId);
        } catch (RuntimeException e) {
            // Do not cache a failed read; the next print should retry the DB.
            logger.error("Could not load print customization for group {}", groupId, e);
            throw e;
        }

        if (config == null) {
            return PrintHeaderDTO.empty();
        }

        PrintHeaderDTO header = new PrintHeaderDTO();
        header.setConfigured(true);

        String religionRaw = trimToNull(config.getReligionLogo());
        String religion = null;
        String religionSymbol = null;
        if (religionRaw != null) {
            String[] parts = religionRaw.split("\\|", 2);
            religion = normalizeReligion(parts[0]);
            if (religion != null) {
                religionSymbol = parts.length > 1 ? safeCode(parts[1]) : null;
                if (religionSymbol == null) {
                    religionSymbol = DEFAULT_SYMBOLS.get(religion);
                }
            }
        }
        header.setReligionLogo(religion);
        header.setReligionSymbol(religionSymbol);
        header.setReligionSentence(trimToNull(config.getReligionSentence()));
        if (religion != null) {
            header.setReligionLogoPath(RELIGION_LOGO_DIR + religion.toLowerCase(Locale.ROOT) + ".svg");
            header.setReligionLogoDataUri(religionLogoDataUri(religion));
        }

        String logoRaw = trimToNull(config.getShopLogoText());
        String logoText = null;
        String emblem = DEFAULT_EMBLEM;
        String palette = DEFAULT_PALETTE;
        String layout = DEFAULT_LAYOUT;
        String emblemPosition = DEFAULT_EMBLEM_POSITION;
        if (logoRaw != null) {
            String[] parts = logoRaw.split("\\|", 2);
            logoText = ShopLogoUtil.normalize(parts[0]);
            if (parts.length > 1 && parts[1].trim().matches("\\d{3,4}")) {
                String code = parts[1].trim();
                emblem = code.substring(0, 1);
                palette = code.substring(1, 2);
                layout = code.substring(2, 3);
                // Old 3-digit rows have no position digit: default to "front".
                emblemPosition = code.length() > 3 ? code.substring(3, 4) : DEFAULT_EMBLEM_POSITION;
            }
        }
        if (ShopLogoUtil.isSafeText(logoText)) {
            header.setShopLogoText(logoText);
            header.setShopLogoEmblem(emblem);
            header.setShopLogoPalette(palette);
            header.setShopLogoLayout(layout);
            header.setShopLogoEmblemPosition(emblemPosition);
            String logoColor = ShopLogoUtil.isHexColor(config.getShopLogoColor())
                    ? config.getShopLogoColor().trim().toLowerCase(Locale.ROOT)
                    : ShopLogoUtil.colorFor(logoText);
            header.setShopLogoColor(logoColor);
            // Kept for older frontends; the current frontend regenerates the
            // selected lockup from shopLogoEmblem/Palette/Layout.
            header.setShopLogoDataUri(svgDataUri(ShopLogoUtil.svg(logoText, logoColor)));
        }

        header.setShopName(trimToNull(config.getShopName()));
        header.setShopAddress(trimToNull(config.getShopAddress()));
        header.setShopDistrict(trimToNull(config.getShopDistrict()));
        header.setShopState(trimToNull(config.getShopState()));
        header.setMobileNumbers(splitMobileNumbers(config.getMobileNumbers()));
        header.setPaperSize(normalizePaperSize(config.getPaperSize()));
        return header;
    }

    /** Old rows (or a database without V11 applied) fall back to 3-inch paper. */
    private static String normalizePaperSize(String value) {
        String size = trimToNull(value);
        if (size == null) {
            return "3in";
        }
        size = size.toLowerCase(Locale.ROOT);
        return "4in".equals(size) ? "4in" : "3in";
    }

    private static String normalizeReligion(String value) {
        String religion = trimToNull(value);
        if (religion == null) {
            return null;
        }
        religion = religion.toUpperCase(Locale.ROOT);
        return RELIGIONS.contains(religion) ? religion : null;
    }

    /** 1-4 letters/digits used to store a selected religion symbol in a 20-char column. */
    private static String safeCode(String value) {
        String code = trimToNull(value);
        if (code == null) {
            return null;
        }
        code = code.toUpperCase(Locale.ROOT);
        return code.matches("[A-Z0-9]{1,4}") ? code : null;
    }

    private static List<String> splitMobileNumbers(String value) {
        List<String> numbers = new ArrayList<>();
        String raw = trimToNull(value);
        if (raw == null) {
            return numbers;
        }
        for (String part : raw.split("/")) {
            String number = part.trim();
            if (!number.isEmpty()) {
                numbers.add(number);
            }
        }
        return List.copyOf(numbers);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String svgDataUri(String svg) {
        return "data:image/svg+xml;base64,"
                + Base64.getEncoder().encodeToString(svg.getBytes(StandardCharsets.UTF_8));
    }

    private String religionLogoDataUri(String religion) {
        String resource = RELIGION_LOGO_CLASSPATH + religion.toLowerCase(Locale.ROOT) + ".svg";
        try (InputStream in = new ClassPathResource(resource).getInputStream()) {
            return "data:image/svg+xml;base64,"
                    + Base64.getEncoder().encodeToString(in.readAllBytes());
        } catch (IOException e) {
            // The path is still returned, so the browser can load it from /religion-logos.
            logger.warn("Religion logo {} not found on classpath", resource);
            return null;
        }
    }
}
