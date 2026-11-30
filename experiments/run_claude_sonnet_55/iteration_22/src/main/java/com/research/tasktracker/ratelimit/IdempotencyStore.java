package com.research.tasktracker.ratelimit;

import org.springframework.stereotype.Component;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory store of responses for Idempotency-Key requests, valid for 24 hours.
 */
@Component
public class IdempotencyStore {

    public static final long TTL_MILLIS = 24L * 60 * 60 * 1000;

    public static class Entry {
        private final String requestHash;
        private final int status;
        private final byte[] body;
        private final String contentType;
        private final long createdAt;

        public Entry(String requestHash, int status, byte[] body, String contentType, long createdAt) {
            this.requestHash = requestHash;
            this.status = status;
            this.body = body;
            this.contentType = contentType;
            this.createdAt = createdAt;
        }

        public String getRequestHash() {
            return requestHash;
        }

        public int getStatus() {
            return status;
        }

        public byte[] getBody() {
            return body;
        }

        public String getContentType() {
            return contentType;
        }

        public long getCreatedAt() {
            return createdAt;
        }
    }

    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    public Entry find(String key, long now) {
        Entry e = entries.get(key);
        if (e == null) {
            return null;
        }
        if (now - e.getCreatedAt() >= TTL_MILLIS) {
            entries.remove(key);
            return null;
        }
        return e;
    }

    public void put(String key, Entry entry) {
        purge(entry.getCreatedAt());
        entries.put(key, entry);
    }

    private void purge(long now) {
        Iterator<Map.Entry<String, Entry>> it = entries.entrySet().iterator();
        while (it.hasNext()) {
            if (now - it.next().getValue().getCreatedAt() >= TTL_MILLIS) {
                it.remove();
            }
        }
    }

    public int size() {
        return entries.size();
    }

    public void clear() {
        entries.clear();
    }
}
