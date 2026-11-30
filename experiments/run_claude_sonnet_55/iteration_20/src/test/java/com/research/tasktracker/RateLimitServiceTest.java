package com.research.tasktracker;

import com.research.tasktracker.ratelimit.IdempotencyStore;
import com.research.tasktracker.ratelimit.RateLimitService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimitServiceTest {

    @Test
    void allowsUpToMaxThenDenies() {
        RateLimitService s = new RateLimitService(3, 60);
        assertEquals(0, s.tryAcquire("a", 1000));
        assertEquals(0, s.tryAcquire("a", 1001));
        assertEquals(0, s.tryAcquire("a", 1002));
        assertTrue(s.tryAcquire("a", 1003) > 0);
    }

    @Test
    void usersAreIndependent() {
        RateLimitService s = new RateLimitService(1, 60);
        assertEquals(0, s.tryAcquire("a", 0));
        assertEquals(0, s.tryAcquire("b", 0));
        assertTrue(s.tryAcquire("a", 1) > 0);
    }

    @Test
    void windowSlidesAndRetryAfterIsReported() {
        RateLimitService s = new RateLimitService(1, 60);
        assertEquals(0, s.tryAcquire("a", 0));
        assertEquals(60, s.tryAcquire("a", 0));
        assertEquals(30, s.tryAcquire("a", 30000));
        assertEquals(0, s.tryAcquire("a", 60000));
    }

    @Test
    void deniedRequestsDoNotConsumeQuota() {
        RateLimitService s = new RateLimitService(1, 10);
        assertEquals(0, s.tryAcquire("a", 0));
        for (int i = 0; i < 5; i++) {
            assertTrue(s.tryAcquire("a", 5000) > 0);
        }
        assertEquals(0, s.tryAcquire("a", 10000));
    }

    @Test
    void idempotencyEntriesExpireAfter24Hours() {
        IdempotencyStore store = new IdempotencyStore();
        store.put("k", new IdempotencyStore.Entry("h", 201, new byte[] {1}, "application/json", 0L));
        assertNotNull(store.find("k", IdempotencyStore.TTL_MILLIS - 1));
        assertNull(store.find("k", IdempotencyStore.TTL_MILLIS));
        assertEquals(0, store.size());
        assertNull(store.find("missing", 0));
    }
}
