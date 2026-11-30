package com.research.tasktracker.service;

import com.research.tasktracker.exception.IdempotencyConflictException;
import com.research.tasktracker.model.IdempotencyRecord;
import com.research.tasktracker.repository.IdempotencyRecordRepository;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IdempotencyServiceTest {

    @Mock
    private IdempotencyRecordRepository idempotencyRecordRepository;

    @Test
    void findValidRecord_within24Hours_shouldReplayMatchingAndRejectMismatchedPayload() {
        MutableClock clock = new MutableClock(Instant.parse("2026-09-01T10:00:00Z"));
        IdempotencyService service = new IdempotencyService(idempotencyRecordRepository, clock, 24L);

        String hash = service.computeRequestHash("{\"title\":\"Task 1\"}".getBytes(StandardCharsets.UTF_8));
        String otherHash = service.computeRequestHash("{\"title\":\"Task 2\"}".getBytes(StandardCharsets.UTF_8));
        LocalDateTime createdAt = LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
        IdempotencyRecord stored = new IdempotencyRecord(
                "key-1", "alice@team.com", "POST", "/api/projects/1/tasks", hash,
                201, "application/json", "{\"id\":10}", createdAt, createdAt.plusHours(24)
        );

        when(idempotencyRecordRepository.findByPrincipalAndHttpMethodAndRequestPathAndIdempotencyKey(
                "alice@team.com", "POST", "/api/projects/1/tasks", "key-1"))
                .thenReturn(Optional.of(stored));

        // At +23 hours: still valid
        clock.advanceHours(23);
        Optional<IdempotencyRecord> hit = service.findValidRecord(
                "ALICE@TEAM.COM", "POST", "/api/projects/1/tasks", "key-1", hash);
        assertTrue(hit.isPresent());
        assertEquals(201, hit.get().getResponseStatus());
        assertEquals("{\"id\":10}", hit.get().getResponseBody());

        // Different payload with same key within 24 hours -> 409 Conflict
        assertThrows(IdempotencyConflictException.class, () -> service.findValidRecord(
                "alice@team.com", "POST", "/api/projects/1/tasks", "key-1", otherHash));

        // At +25 hours: expired -> deleted and returns empty
        clock.advanceHours(2);
        Optional<IdempotencyRecord> expired = service.findValidRecord(
                "alice@team.com", "POST", "/api/projects/1/tasks", "key-1", hash);
        assertFalse(expired.isPresent());
        verify(idempotencyRecordRepository).delete(stored);
    }

    @Test
    void saveRecord_shouldSet24HourExpirationWindow() {
        MutableClock clock = new MutableClock(Instant.parse("2026-09-01T10:00:00Z"));
        IdempotencyService service = new IdempotencyService(idempotencyRecordRepository, clock, 24L);

        when(idempotencyRecordRepository.findByPrincipalAndHttpMethodAndRequestPathAndIdempotencyKey(
                any(), any(), any(), any())).thenReturn(Optional.empty());
        when(idempotencyRecordRepository.save(any(IdempotencyRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        IdempotencyRecord saved = service.saveRecord(
                "alice@team.com", "POST", "/api/tasks/1/comments", "key-abc", "hash",
                201, "application/json", "{\"id\":5}");

        assertEquals(LocalDateTime.of(2026, 9, 1, 10, 0), saved.getCreatedAt());
        assertEquals(LocalDateTime.of(2026, 9, 2, 10, 0), saved.getExpiresAt());
    }

    private static final class MutableClock extends Clock {

        private Instant current;

        private MutableClock(Instant initial) {
            this.current = initial;
        }

        private void advanceHours(long hours) {
            this.current = this.current.plusSeconds(hours * 3600L);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
