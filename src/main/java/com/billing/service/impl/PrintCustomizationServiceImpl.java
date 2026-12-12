package com.billing.service.impl;

import com.billing.dao.PrintCustomizationDao;
import com.billing.dto.PrintCustomizationRequest;
import com.billing.entity.PrintCustomization;
import com.billing.service.PrintCustomizationService;
import com.billing.service.PrintHeaderProvider;
import com.billing.util.SalesUtil;
import com.billing.util.ShopLogoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class PrintCustomizationServiceImpl implements PrintCustomizationService {

    private static final Set<String> RELIGIONS = Set.of("CHRISTIAN", "HINDU", "MUSLIM");
    private static final Set<String> PAPER_SIZES = Set.of("3in", "4in");
    private static final String DEFAULT_PAPER_SIZE = "3in";
    private static final Pattern LOGO_TEXT = Pattern.compile("^[A-Za-z0-9]{3,5}$");
    private static final Pattern SHORT_CODE = Pattern.compile("^[A-Za-z0-9]{1,4}$");
    private static final Pattern LOGO_CHOICES = Pattern.compile("^\\d{3,4}$");
    private static final Pattern MOBILE_NUMBER = Pattern.compile("^\\d{10}$");
    private static final int MAX_MOBILE_NUMBERS = 5;
    private static final int CLIENT_USERNAME_LENGTH = 50;

    private final PrintCustomizationDao dao;
    private final PrintHeaderProvider printHeaderProvider;

    @Autowired
    public PrintCustomizationServiceImpl(PrintCustomizationDao dao,
                                         PrintHeaderProvider printHeaderProvider) {
        this.dao = dao;
        this.printHeaderProvider = printHeaderProvider;
    }

    @Override
    public PrintCustomization getConfig(Long groupId) {
        if (groupId == null) {
            return null;
        }
        return dao.findByGroupId(groupId);
    }

    @Override
    public PrintCustomization save(Long clientId, Long groupId, String username,
                                   PrintCustomizationRequest request) {
        if (clientId == null) {
            throw new IllegalArgumentException("Client is required");
        }
        if (groupId == null) {
            throw new IllegalArgumentException("Group is required");
        }
        if (request == null) {
            throw new IllegalArgumentException("Print customization details are required");
        }

        PrintCustomization config = new PrintCustomization();
        // Used only for a new group row; the DAO preserves the existing id on update.
        config.setPrintCustomizationId(UUID.randomUUID().toString());
        config.setClientId(clientId);
        config.setGroupId(groupId);
        config.setClientUsername(truncate(username, CLIENT_USERNAME_LENGTH));
        config.setReligionLogo(normalizeReligion(request.getReligionLogo()));
        config.setReligionSentence(requiredMax(trimToNull(request.getReligionSentence()),
                1000, "Religion sentence"));
        config.setShopLogoText(normalizeLogoText(request.getShopLogoText()));
        config.setShopLogoColor(resolveLogoColor(config.getShopLogoText(), request.getShopLogoColor()));
        config.setShopName(requiredMax(trimToNull(request.getShopName()), 1000, "Shop name"));
        config.setShopAddress(requiredMax(trimToNull(request.getShopAddress()), 1000, "Shop address"));
        config.setShopDistrict(requiredMax(trimToNull(request.getShopDistrict()), 100, "Shop district"));
        config.setShopState(requiredMax(trimToNull(request.getShopState()), 100, "Shop state"));
        config.setMobileNumbers(normalizeMobileNumbers(request.getMobileNumbers()));
        config.setPaperSize(normalizePaperSize(request.getPaperSize()));

        String actor = truncate(username, 100);
        LocalDateTime now = SalesUtil.now();
        config.setCreatedBy(actor);
        config.setCreatedDate(now);
        config.setUpdatedBy(actor);
        config.setUpdatedDate(now);

        PrintCustomization saved = dao.saveOrUpdate(config);
        // The next print must see the new values immediately; do not wait for TTL.
        printHeaderProvider.evict(groupId);
        return saved;
    }

    private String normalizeReligion(String value) {
        String raw = trimToNull(value);
        if (raw == null) {
            return null;
        }
        String[] parts = raw.split("\\|", 2);
        String religion = parts[0].trim().toUpperCase(Locale.ROOT);
        if (!RELIGIONS.contains(religion)) {
            throw new IllegalArgumentException("Religion logo must be CHRISTIAN, HINDU or MUSLIM");
        }
        if (parts.length == 1) {
            return religion;
        }
        String symbolCode = parts[1].trim();
        if (!SHORT_CODE.matcher(symbolCode).matches()) {
            throw new IllegalArgumentException("Religion symbol is invalid");
        }
        String stored = religion + "|" + symbolCode.toUpperCase(Locale.ROOT);
        if (stored.length() > 20) {
            throw new IllegalArgumentException("Religion symbol is too long");
        }
        return stored;
    }

    private String normalizeLogoText(String value) {
        String raw = trimToNull(value);
        if (raw == null) {
            return null;
        }
        String[] parts = raw.split("\\|", 2);
        String text = parts[0].trim().toUpperCase(Locale.ROOT);
        if (!LOGO_TEXT.matcher(text).matches()) {
            throw new IllegalArgumentException("Shop logo text must be 3-5 letters or numbers");
        }
        if (parts.length == 1) {
            return text;
        }
        String choices = parts[1].trim();
        if (!LOGO_CHOICES.matcher(choices).matches()) {
            throw new IllegalArgumentException("Shop logo choices are invalid");
        }
        return text + "|" + choices;
    }

    private String resolveLogoColor(String logoText, String value) {
        if (logoText == null) {
            return null;
        }
        String text = logoText.split("\\|", 2)[0];
        String color = trimToNull(value);
        if (color == null) {
            return ShopLogoUtil.colorFor(text);
        }
        if (!ShopLogoUtil.isHexColor(color)) {
            throw new IllegalArgumentException("Shop logo color must be a hex color like #7267ef");
        }
        return color.toLowerCase(Locale.ROOT);
    }

    private String normalizePaperSize(String value) {
        String raw = trimToNull(value);
        if (raw == null) {
            return DEFAULT_PAPER_SIZE;
        }
        String normalized = raw.toLowerCase(Locale.ROOT);
        if (!PAPER_SIZES.contains(normalized)) {
            throw new IllegalArgumentException("Paper size must be 3in or 4in");
        }
        return normalized;
    }

    private String normalizeMobileNumbers(String value) {
        String raw = trimToNull(value);
        if (raw == null) {
            return null;
        }
        List<String> numbers = new ArrayList<>();
        for (String part : raw.split("/")) {
            String number = part.trim();
            if (number.isEmpty()) {
                continue;
            }
            if (!MOBILE_NUMBER.matcher(number).matches()) {
                throw new IllegalArgumentException("Each mobile number must be exactly 10 digits");
            }
            numbers.add(number);
        }
        if (numbers.isEmpty()) {
            return null;
        }
        if (numbers.size() > MAX_MOBILE_NUMBERS) {
            throw new IllegalArgumentException("Maximum " + MAX_MOBILE_NUMBERS + " mobile numbers allowed");
        }
        String joined = String.join(" / ", numbers);
        if (joined.length() > 255) {
            throw new IllegalArgumentException("Mobile numbers are too long");
        }
        return joined;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String requiredMax(String value, int max, String label) {
        if (value == null) {
            return null;
        }
        if (value.length() > max) {
            throw new IllegalArgumentException(label + " must be at most " + max + " characters");
        }
        return value;
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() > max ? value.substring(0, max) : value;
    }
}
