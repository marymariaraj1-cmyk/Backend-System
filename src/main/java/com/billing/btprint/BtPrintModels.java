package com.billing.btprint;

import java.util.Map;

public final class BtPrintModels {

    private BtPrintModels() {
    }

    public static final class JobRequest {
        public Entry[] entries;
    }

    public static final class Entry {
        public Integer type;
        public String content;
        public Integer bold;
        public Integer align;
        public Integer format;
        public String img;   // part name, e.g. "img0" (type 1 only)
        public String path;  // never accepted from client
    }

    public static final class StoredJob {
        public final String token;
        public final byte[] jsonBytes;
        public final Map<String, byte[]> images; // name -> png bytes
        public final long expiresAtMillis;
        public int jsonReadsLeft;
        public final Map<String, Integer> imageReadsLeft;

        public StoredJob(String token, byte[] jsonBytes, Map<String, byte[]> images,
                         long expiresAtMillis, int maxReads) {
            this.token = token;
            this.jsonBytes = jsonBytes;
            this.images = images;
            this.expiresAtMillis = expiresAtMillis;
            this.jsonReadsLeft = maxReads;
            this.imageReadsLeft = new java.util.concurrent.ConcurrentHashMap<>();
            for (String k : images.keySet()) {
                this.imageReadsLeft.put(k, maxReads);
            }
        }

        public synchronized boolean consumeJsonRead(long now) {
            if (now > expiresAtMillis || jsonReadsLeft <= 0) {
                return false;
            }
            jsonReadsLeft--;
            return true;
        }

        public synchronized boolean consumeImageRead(String name, long now) {
            Integer left = imageReadsLeft.get(name);
            if (now > expiresAtMillis || left == null || left <= 0) {
                return false;
            }
            imageReadsLeft.put(name, left - 1);
            return true;
        }
    }

    public static final class CreateResponse {
        public String launchUrl;
        public int expiresInSeconds;

        public CreateResponse(String launchUrl, int expiresInSeconds) {
            this.launchUrl = launchUrl;
            this.expiresInSeconds = expiresInSeconds;
        }
    }
}
