package com.research.tasktracker.service;

import com.research.tasktracker.model.IdempotencyKey;
import com.research.tasktracker.repository.IdempotencyKeyRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IdempotencyServiceTest {

    @Mock
    private IdempotencyKeyRepository repository;

    @InjectMocks
    private IdempotencyService service;

    @Test
    void storePersistsRecordWithExpiry() {
        when(repository.save(any(IdempotencyKey.class))).thenAnswer(invocation -> {
            IdempotencyKey toSave = invocation.getArgument(0);
            toSave.setId(1L);
            return toSave;
        });

        IdempotencyKey saved = service.store("key-1", "user@example.com", "POST",
                "/api/projects/1/tasks", 201, "{\"id\":1}", "application/json");

        assertEquals(1L, saved.getId());
        assertEquals("key-1", saved.getIdempotencyKey());
        assertEquals("user@example.com", saved.getPrincipal());
        assertEquals(201, saved.getResponseStatus());
        assertNotNull(saved.getExpiresAt());
        assertTrue(saved.getExpiresAt().isAfter(LocalDateTime.now()));
    }

    @Test
    void findReturnsCachedRecordWhenNotExpired() {
        IdempotencyKey stored = new IdempotencyKey();
        stored.setId(2L);
        stored.setIdempotencyKey("key-1");
        stored.setPrincipal("user@example.com");
        stored.setMethod("POST");
        stored.setPath("/api/tasks");
        stored.setResponseStatus(201);
        stored.setResponseBody("body");
        stored.setExpiresAt(LocalDateTime.now().plusHours(1));

        when(repository.findByIdempotencyKeyAndPrincipalAndMethodAndPath(
                "key-1", "user@example.com", "POST", "/api/tasks"))
                .thenReturn(Optional.of(stored));

        Optional<IdempotencyKey> result = service.find("key-1", "user@example.com", "POST", "/api/tasks");

        assertTrue(result.isPresent());
        assertEquals(2L, result.get().getId());
    }

    @Test
    void findDeletesExpiredRecordAndReturnsEmpty() {
        IdempotencyKey expired = new IdempotencyKey();
        expired.setId(3L);
        expired.setExpiresAt(LocalDateTime.now().minusMinutes(1));

        when(repository.findByIdempotencyKeyAndPrincipalAndMethodAndPath(
                "old", "user@example.com", "POST", "/api/tasks"))
                .thenReturn(Optional.of(expired));

        Optional<IdempotencyKey> result = service.find("old", "user@example.com", "POST", "/api/tasks");

        assertFalse(result.isPresent());
        verify(repository).delete(expired);
    }

    @Test
    void findReturnsEmptyWhenMissing() {
        when(repository.findByIdempotencyKeyAndPrincipalAndMethodAndPath(
                "none", "user@example.com", "POST", "/api/tasks"))
                .thenReturn(Optional.empty());

        Optional<IdempotencyKey> result = service.find("none", "user@example.com", "POST", "/api/tasks");

        assertFalse(result.isPresent());
    }
}
