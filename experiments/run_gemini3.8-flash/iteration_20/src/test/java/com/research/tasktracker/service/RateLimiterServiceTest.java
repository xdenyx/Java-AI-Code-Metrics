package com.research.tasktracker.service;

import com.research.tasktracker.exception.RateLimitExceededException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class RateLimiterServiceTest {

    private RateLimiterService rateLimiterService;

    @BeforeEach
    public void setup() {
        rateLimiterService = new RateLimiterService(3, 3, 60);
    }

    @Test
    public void testTaskCreationWithinRateLimitSucceeds() {
        assertDoesNotThrow(() -> {
            rateLimiterService.checkTaskCreationLimit("user_alice");
            rateLimiterService.checkTaskCreationLimit("user_alice");
            rateLimiterService.checkTaskCreationLimit("user_alice");
        });
    }

    @Test
    public void testTaskCreationExceedingRateLimitThrowsException() {
        rateLimiterService.checkTaskCreationLimit("user_alice");
        rateLimiterService.checkTaskCreationLimit("user_alice");
        rateLimiterService.checkTaskCreationLimit("user_alice");

        RateLimitExceededException ex = assertThrows(RateLimitExceededException.class, () -> {
            rateLimiterService.checkTaskCreationLimit("user_alice");
        });
        assertTrue(ex.getMessage().contains("Rate limit exceeded for task creation"));
    }

    @Test
    public void testRateLimitsAreIsolatedPerUser() {
        rateLimiterService.checkTaskCreationLimit("user_alice");
        rateLimiterService.checkTaskCreationLimit("user_alice");
        rateLimiterService.checkTaskCreationLimit("user_alice");

        // Alice is limited
        assertThrows(RateLimitExceededException.class, () -> {
            rateLimiterService.checkTaskCreationLimit("user_alice");
        });

        // Bob should be unaffected
        assertDoesNotThrow(() -> {
            rateLimiterService.checkTaskCreationLimit("user_bob");
            rateLimiterService.checkTaskCreationLimit("user_bob");
        });
    }

    @Test
    public void testCommentCreationHasSeparateRateLimit() {
        rateLimiterService.checkTaskCreationLimit("user_alice");
        rateLimiterService.checkTaskCreationLimit("user_alice");
        rateLimiterService.checkTaskCreationLimit("user_alice");

        assertThrows(RateLimitExceededException.class, () -> {
            rateLimiterService.checkTaskCreationLimit("user_alice");
        });

        // Alice's comment limit is independent from task limit
        assertDoesNotThrow(() -> {
            rateLimiterService.checkCommentCreationLimit("user_alice");
            rateLimiterService.checkCommentCreationLimit("user_alice");
            rateLimiterService.checkCommentCreationLimit("user_alice");
        });

        assertThrows(RateLimitExceededException.class, () -> {
            rateLimiterService.checkCommentCreationLimit("user_alice");
        });
    }

    @Test
    public void testResetClearsRateLimits() {
        rateLimiterService.checkTaskCreationLimit("user_alice");
        rateLimiterService.checkTaskCreationLimit("user_alice");
        rateLimiterService.checkTaskCreationLimit("user_alice");
        assertThrows(RateLimitExceededException.class, () -> rateLimiterService.checkTaskCreationLimit("user_alice"));

        rateLimiterService.reset();

        assertDoesNotThrow(() -> rateLimiterService.checkTaskCreationLimit("user_alice"));
    }
}
