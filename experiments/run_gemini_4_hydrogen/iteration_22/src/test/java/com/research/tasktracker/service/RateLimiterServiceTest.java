package com.research.tasktracker.service;

import com.research.tasktracker.exception.RateLimitExceededException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimiterServiceTest {

    @Test
    void taskAndCommentLimits_shouldEnforcePerUserIsolationAndResetAfterWindow() {
        MutableClock clock = new MutableClock(Instant.parse("2026-09-01T10:00:00Z"));
        RateLimiterService service = new RateLimiterService(clock, 2, 60, 3, 60);

        assertEquals(2, service.getRemainingTaskCreationQuota("alice@team.com"));
        service.checkTaskCreationLimit("alice@team.com");
        assertEquals(1, service.getRemainingTaskCreationQuota("ALICE@TEAM.COM"));
        service.checkTaskCreationLimit("alice@team.com");
        assertEquals(0, service.getRemainingTaskCreationQuota("alice@team.com"));

        RateLimitExceededException ex = assertThrows(
                RateLimitExceededException.class,
                () -> service.checkTaskCreationLimit("alice@team.com")
        );
        assertTrue(ex.getRetryAfterSeconds() >= 1L);

        // Bob has his own independent quota, and Alice's comment quota is independent of her task quota
        assertDoesNotThrow(() -> service.checkTaskCreationLimit("bob@team.com"));
        assertDoesNotThrow(() -> service.checkCommentCreationLimit("alice@team.com"));
        assertDoesNotThrow(() -> service.checkCommentCreationLimit("alice@team.com"));
        assertDoesNotThrow(() -> service.checkCommentCreationLimit("alice@team.com"));
        assertThrows(RateLimitExceededException.class, () -> service.checkCommentCreationLimit("alice@team.com"));

        // Advance 61 seconds: window expires for Alice
        clock.advanceSeconds(61);
        assertEquals(2, service.getRemainingTaskCreationQuota("alice@team.com"));
        assertEquals(3, service.getRemainingCommentCreationQuota("alice@team.com"));
        assertDoesNotThrow(() -> service.checkTaskCreationLimit("alice@team.com"));
    }

    @Test
    void constructor_withInvalidConfig_shouldThrowIllegalArgumentException() {
        Clock clock = Clock.systemUTC();
        assertThrows(IllegalArgumentException.class, () -> new RateLimiterService(null, 5, 60, 5, 60));
        assertThrows(IllegalArgumentException.class, () -> new RateLimiterService(clock, 0, 60, 5, 60));
        assertThrows(IllegalArgumentException.class, () -> new RateLimiterService(clock, 5, 0, 5, 60));
        assertThrows(IllegalArgumentException.class, () -> new RateLimiterService(clock, 5, 60, -1, 60));
        assertThrows(IllegalArgumentException.class, () -> new RateLimiterService(clock, 5, 60, 5, -5));
    }

    private static final class MutableClock extends Clock {

        private Instant current;

        private MutableClock(Instant initial) {
            this.current = initial;
        }

        private void advanceSeconds(long seconds) {
            this.current = this.current.plusSeconds(seconds);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}