package com.billing.btprint;

import com.billing.config.GroupContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class BtPrintService {

    private static final Logger logger = LoggerFactory.getLogger(BtPrintService.class);

    static final long TTL_MILLIS = 10 * 60 * 1000L;
    static final int MAX_READS = 5;
    static final int MAX_ENTRIES = 400;
    static final int MAX_IMAGES = 20;
    static final int MAX_IMAGE_BYTES = 400 * 1024;
    static final int MAX_TOTAL_UPLOAD_BYTES = 4 * 1024 * 1024;
    static final int MAX_TEXT_CHARS = 500;
    static final int MAX_IMAGE_WIDTH = 1000;
    static final int MAX_IMAGE_HEIGHT = 1200;

    private static final int MAX_CREATES_PER_MINUTE_PER_USER = 30;
    private static final int MAX_READS_PER_MINUTE_PER_IP = 120;

    private final ConcurrentHashMap<String, BtPrintModels.StoredJob> jobs = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Deque<Long>> createHits = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Deque<Long>> readHits = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final ObjectMapper objectMapper;

    @Value("${bloombuddy.print.public-base-url:}")
    private String configuredPublicBaseUrl;

    public BtPrintService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public BtPrintModels.CreateResponse create(MultipartHttpServletRequest request) throws Exception {
        String userKey = resolveUserKey();
        enforceRateLimit(createHits, userKey, MAX_CREATES_PER_MINUTE_PER_USER);

        String jobJson = request.getParameter("job");
        if (jobJson == null) {
            MultipartFile jobPart = request.getFile("job");
            if (jobPart != null) {
                jobJson = new String(jobPart.getBytes(), StandardCharsets.UTF_8);
            }
        }
        if (jobJson == null || jobJson.trim().isEmpty()) {
            throw new IllegalArgumentException("job is required");
        }

        BtPrintModels.JobRequest jobRequest;
        try {
            jobRequest = objectMapper.readValue(jobJson, BtPrintModels.JobRequest.class);
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid job JSON");
        }
        if (jobRequest == null || jobRequest.entries == null || jobRequest.entries.length == 0) {
            throw new IllegalArgumentException("entries are required");
        }
        if (jobRequest.entries.length > MAX_ENTRIES) {
            throw new IllegalArgumentException("Too many entries");
        }

        // Collect image parts (img0, img1, ...)
        Map<String, byte[]> images = new LinkedHashMap<>();
        long totalUpload = jobJson.getBytes(StandardCharsets.UTF_8).length;
        for (Map.Entry<String, MultipartFile> e : request.getFileMap().entrySet()) {
            String name = e.getKey();
            if ("job".equals(name)) continue;
            if (!name.matches("img\\d{1,3}")) {
                throw new IllegalArgumentException("Unexpected upload part");
            }
            MultipartFile file = e.getValue();
            byte[] bytes = file.getBytes();
            totalUpload += bytes.length;
            if (totalUpload > MAX_TOTAL_UPLOAD_BYTES) {
                throw new IllegalArgumentException("Upload too large");
            }
            validatePng(name, bytes);
            if (images.put(name, bytes) != null) {
                throw new IllegalArgumentException("Duplicate image part");
            }
        }
        if (images.size() > MAX_IMAGES) {
            throw new IllegalArgumentException("Too many images");
        }

        String token = generateToken();
        String jobUrl = publicBaseUrl(request) + "/api/bt-print/" + token;

        // Build vendor-format JSON (numeric-key object, numeric fields as numbers)
        ObjectNode root = objectMapper.createObjectNode();
        for (int i = 0; i < jobRequest.entries.length; i++) {
            BtPrintModels.Entry in = jobRequest.entries[i];
            if (in == null) throw new IllegalArgumentException("Invalid entry");
            root.set(String.valueOf(i), toVendorEntry(in, images, jobUrl));
        }
        byte[] jsonBytes = objectMapper.writeValueAsBytes(root);
        // Rough guard on resulting payload size as well
        if (jsonBytes.length > MAX_TOTAL_UPLOAD_BYTES) {
            throw new IllegalArgumentException("Job too large");
        }

        BtPrintModels.StoredJob stored = new BtPrintModels.StoredJob(
                token, jsonBytes, images, Instant.now().toEpochMilli() + TTL_MILLIS, MAX_READS);
        jobs.put(token, stored);

        logger.info("bt-print job created: user={}, entries={}, images={}, bytes={}",
                safeUserForLog(), jobRequest.entries.length, images.size(), jsonBytes.length);

        String launchUrl = "my.bluetoothprint.scheme://" + jobUrl;
        return new BtPrintModels.CreateResponse(launchUrl, (int) (TTL_MILLIS / 1000));
    }

    public byte[] getJobJson(String token, HttpServletRequest request) {
        if (!isValidToken(token)) return null;
        enforceReadRateLimit(clientIp(request));
        BtPrintModels.StoredJob job = jobs.get(token);
        if (job == null) return null;
        long now = Instant.now().toEpochMilli();
        if (now > job.expiresAtMillis) {
            jobs.remove(token, job);
            return null;
        }
        if (!job.consumeJsonRead(now)) {
            // Do not remove on read-limit exhaustion mid-life? Spec: "read beyond that returns 404".
            return null;
        }
        return job.jsonBytes;
    }

    public byte[] getJobImage(String token, String n, HttpServletRequest request) {
        if (!isValidToken(token) || n == null || !n.matches("\\d{1,3}")) return null;
        enforceReadRateLimit(clientIp(request));
        BtPrintModels.StoredJob job = jobs.get(token);
        if (job == null) return null;
        long now = Instant.now().toEpochMilli();
        if (now > job.expiresAtMillis) {
            jobs.remove(token, job);
            return null;
        }
        String name = "img" + n;
        byte[] bytes = job.images.get(name);
        if (bytes == null) return null;
        if (!job.consumeImageRead(name, now)) {
            return null;
        }
        return bytes;
    }

    @Scheduled(fixedDelay = 60000)
    public void cleanupExpired() {
        long now = Instant.now().toEpochMilli();
        jobs.entrySet().removeIf(e -> e.getValue().expiresAtMillis < now);
        cleanupHits(createHits, now);
        cleanupHits(readHits, now);
    }

    private ObjectNode toVendorEntry(BtPrintModels.Entry in, Map<String, byte[]> images, String jobUrl) {
        ObjectNode out = objectMapper.createObjectNode();
        int type = requireInt(in.type, "type");
        if (type < 0 || type > 4) throw new IllegalArgumentException("Invalid entry type");
        out.put("type", type);
        int align = in.align == null ? 0 : in.align;
        if (align < 0 || align > 2) throw new IllegalArgumentException("Invalid align");
        out.put("align", align);

        switch (type) {
            case 0: { // text
                String content = sanitizeText(in.content);
                if (content.length() > MAX_TEXT_CHARS) throw new IllegalArgumentException("Text too long");
                out.put("content", content);
                int bold = in.bold == null ? 0 : in.bold;
                if (bold != 0 && bold != 1) throw new IllegalArgumentException("Invalid bold");
                out.put("bold", bold);
                int format = in.format == null ? 0 : in.format;
                if (format < 0 || format > 4) throw new IllegalArgumentException("Invalid format");
                out.put("format", format);
                break;
            }
            case 1: { // image
                if (in.path != null && !in.path.trim().isEmpty()) {
                    throw new IllegalArgumentException("External image URL not allowed");
                }
                String img = in.img;
                if (img == null || !img.matches("img\\d{1,3}")) {
                    throw new IllegalArgumentException("Invalid image reference");
                }
                if (!images.containsKey(img)) {
                    throw new IllegalArgumentException("Missing image part");
                }
                // expose as full URL to this job's own image
                String n = img.substring(3);
                out.put("path", jobUrl + "/img/" + n);
                break;
            }
            case 2: // barcode
            case 3: // qr
            case 4: { // html
                String content = sanitizeText(in.content);
                if (content.length() > MAX_TEXT_CHARS) throw new IllegalArgumentException("Content too long");
                out.put("content", content);
                if (type == 4) {
                    // html type - keep content as provided (sanitized of control chars)
                }
                break;
            }
            default:
                throw new IllegalArgumentException("Invalid entry type");
        }
        return out;
    }

    private static int requireInt(Integer v, String field) {
        if (v == null) throw new IllegalArgumentException("Missing " + field);
        return v;
    }

    private static String sanitizeText(String s) {
        if (s == null) return "";
        // remove control chars except \n \r \t
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\n' || c == '\r' || c == '\t' || c >= 0x20) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private void validatePng(String name, byte[] bytes) {
        if (bytes == null || bytes.length == 0) throw new IllegalArgumentException("Empty image");
        if (bytes.length > MAX_IMAGE_BYTES) throw new IllegalArgumentException("Image too large");
        // PNG signature
        if (bytes.length < 24 ||
                (bytes[0] & 0xff) != 0x89 || bytes[1] != 0x50 || bytes[2] != 0x4E || bytes[3] != 0x47 ||
                bytes[4] != 0x0D || bytes[5] != 0x0A || bytes[6] != 0x1A || bytes[7] != 0x0A) {
            throw new IllegalArgumentException("Invalid PNG");
        }
        // IHDR chunk at offset 8: length(4) type(4)="IHDR" width(4) height(4)
        if (!(bytes[12] == 'I' && bytes[13] == 'H' && bytes[14] == 'D' && bytes[15] == 'R')) {
            throw new IllegalArgumentException("Invalid PNG");
        }
        int width = readInt(bytes, 16);
        int height = readInt(bytes, 20);
        if (width <= 0 || height <= 0 || width > MAX_IMAGE_WIDTH || height > MAX_IMAGE_HEIGHT) {
            throw new IllegalArgumentException("Image dimensions not allowed");
        }
    }

    private static int readInt(byte[] b, int off) {
        return ((b[off] & 0xff) << 24) | ((b[off + 1] & 0xff) << 16)
                | ((b[off + 2] & 0xff) << 8) | (b[off + 3] & 0xff);
    }

    private String generateToken() {
        byte[] bytes = new byte[16]; // 128 bits
        String token;
        do {
            random.nextBytes(bytes);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        } while (jobs.containsKey(token));
        return token;
    }

    private static boolean isValidToken(String token) {
        return token != null && token.matches("[A-Za-z0-9_-]{22,32}");
    }

    private String publicBaseUrl(HttpServletRequest request) {
        if (configuredPublicBaseUrl != null && !configuredPublicBaseUrl.trim().isEmpty()) {
            return configuredPublicBaseUrl.trim().replaceAll("/+$", "");
        }
        String scheme = headerOr(request, "X-Forwarded-Proto", request.getScheme());
        String host = headerOr(request, "X-Forwarded-Host", request.getHeader("Host"));
        if (host == null || host.isBlank()) {
            host = request.getServerName();
            int port = request.getServerPort();
            boolean def = ("http".equalsIgnoreCase(scheme) && port == 80)
                    || ("https".equalsIgnoreCase(scheme) && port == 443);
            if (!def) host = host + ":" + port;
        }
        // X-Forwarded-Host can be a list
        if (host.contains(",")) host = host.split(",")[0].trim();
        if (scheme.contains(",")) scheme = scheme.split(",")[0].trim();
        return scheme + "://" + host;
    }

    private static String headerOr(HttpServletRequest req, String name, String fallback) {
        String v = req.getHeader(name);
        return (v == null || v.isBlank()) ? fallback : v.trim();
    }

    private void enforceRateLimit(ConcurrentHashMap<String, Deque<Long>> map, String key, int maxPerMinute) {
        if (key == null) key = "unknown";
        long now = Instant.now().toEpochMilli();
        long windowStart = now - 60_000L;
        Deque<Long> q = map.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && q.peekFirst() < windowStart) q.pollFirst();
            if (q.size() >= maxPerMinute) {
                throw new RateLimitException();
            }
            q.addLast(now);
        }
    }

    private void enforceReadRateLimit(String ip) {
        try {
            enforceRateLimit(readHits, ip, MAX_READS_PER_MINUTE_PER_IP);
        } catch (RateLimitException e) {
            throw e;
        }
    }

    private void cleanupHits(ConcurrentHashMap<String, Deque<Long>> map, long now) {
        long windowStart = now - 60_000L;
        map.entrySet().removeIf(e -> {
            Deque<Long> q = e.getValue();
            synchronized (q) {
                while (!q.isEmpty() && q.peekFirst() < windowStart) q.pollFirst();
                return q.isEmpty();
            }
        });
    }

    private String resolveUserKey() {
        try {
            String u = GroupContext.getUsername();
            if (u != null && !u.isBlank()) return "u:" + u;
        } catch (Exception ignored) { }
        Long cid = null;
        try { cid = GroupContext.getClientId(); } catch (Exception ignored) { }
        return cid != null ? "c:" + cid : "u:unknown";
    }

    private String safeUserForLog() {
        try {
            String u = GroupContext.getUsername();
            return (u == null || u.isBlank()) ? "unknown" : u;
        } catch (Exception e) {
            return "unknown";
        }
    }

    private static String clientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        String xr = request.getHeader("X-Real-IP");
        if (xr != null && !xr.isBlank()) return xr.trim();
        return request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
    }

    public static class RateLimitException extends RuntimeException {
        public RateLimitException() { super("Too many requests"); }
    }
}
