package com.research.tasktracker.service;

import com.research.tasktracker.exception.RateLimitExceededException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RateLimiterServiceTest {

    private RateLimiterService service(int taskLimit, int commentLimit) {
        return new RateLimiterService(60_000L, taskLimit, commentLimit);
    }

    @Test
    void taskCreationUnderLimitIsAllowed() {
        RateLimiterService limiter = service(3, 3);

        assertDoesNotThrow(() -> {
            limiter.checkTaskCreation("user@example.com");
            limiter.checkTaskCreation("user@example.com");
            limiter.checkTaskCreation("user@example.com");
        });
    }

    @Test
    void taskCreationOverLimitThrows() {
        RateLimiterService limiter = service(2, 2);
        limiter.checkTaskCreation("user@example.com");
        limiter.checkTaskCreation("user@example.com");

        assertThrows(RateLimitExceededException.class,
                () -> limiter.checkTaskCreation("user@example.com"));
    }

    @Test
    void usersHaveIndependentBuckets() {
        RateLimiterService limiter = service(1, 1);
        limiter.checkTaskCreation("a@example.com");

        assertDoesNotThrow(() -> limiter.checkTaskCreation("b@example.com"));
        assertThrows(RateLimitExceededException.class,
                () -> limiter.checkTaskCreation("a@example.com"));
    }

    @Test
    void taskAndCommentBucketsAreIndependent() {
        RateLimiterService limiter = service(1, 1);
        limiter.checkTaskCreation("user@example.com");

        assertDoesNotThrow(() -> limiter.checkCommentCreation("user@example.com"));
        assertThrows(RateLimitExceededException.class,
                () -> limiter.checkCommentCreation("user@example.com"));
    }

    @Test
    void clearResetsAllBuckets() {
        RateLimiterService limiter = service(1, 1);
        limiter.checkTaskCreation("user@example.com");
        assertThrows(RateLimitExceededException.class,
                () -> limiter.checkTaskCreation("user@example.com"));

        limiter.clear();

        assertDoesNotThrow(() -> limiter.checkTaskCreation("user@example.com"));
    }

    @Test
    void anonymousCallerUsesSharedBucket() {
        RateLimiterService limiter = service(1, 1);
        limiter.checkTaskCreation(null);

        assertThrows(RateLimitExceededException.class,
                () -> limiter.checkTaskCreation(null));
    }
}
