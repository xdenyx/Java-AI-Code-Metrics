package com.research.tasktracker.service;

import com.research.tasktracker.model.IdempotencyRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
public class IdempotencyServiceTest {

    @Autowired
    private IdempotencyService idempotencyService;

    @BeforeEach
    public void setup() {
        idempotencyService.clearAll();
    }

    @Test
    public void testSaveAndRetrieveValidRecord() {
        String key = "key-unique-001";
        String principal = "dev@example.com";
        String path = "/api/projects/1/tasks";
        String body = "{\"id\":101,\"title\":\"Test Task\"}";

        IdempotencyRecord saved = idempotencyService.saveRecord(key, principal, path, 201, body);
        assertNotNull(saved.getId());

        Optional<IdempotencyRecord> retrieved = idempotencyService.getValidRecord(key, principal);
        assertTrue(retrieved.isPresent());
        assertEquals(201, retrieved.get().getResponseStatus());
        assertEquals(body, retrieved.get().getResponseBody());
        assertEquals(path, retrieved.get().getRequestPath());
        assertFalse(retrieved.get().isExpired());
    }

    @Test
    public void testRecordsAreScopedPerPrincipal() {
        String key = "shared-key";
        idempotencyService.saveRecord(key, "alice", "/api/tasks", 201, "alice-body");

        Optional<IdempotencyRecord> aliceRecord = idempotencyService.getValidRecord(key, "alice");
        assertTrue(aliceRecord.isPresent());
        assertEquals("alice-body", aliceRecord.get().getResponseBody());

        Optional<IdempotencyRecord> bobRecord = idempotencyService.getValidRecord(key, "bob");
        assertFalse(bobRecord.isPresent());
    }

    @Test
    public void testExpiredRecordNotReturnedAsValid() {
        String key = "expired-key";
        String principal = "test_user";
        IdempotencyRecord record = idempotencyService.saveRecord(key, principal, "/api/tasks", 201, "body");

        // Manually backdate expiration to 1 hour ago (past 24h window)
        record.setExpiresAt(LocalDateTime.now().minusHours(1));

        Optional<IdempotencyRecord> validRecord = idempotencyService.getValidRecord(key, principal);
        assertFalse(validRecord.isPresent(), "Expired record should not be returned as valid");
    }

    @Test
    public void testRemoveExpiredRecords() {
        String keyValid = "key-valid";
        String keyExpired = "key-expired";
        IdempotencyRecord r1 = idempotencyService.saveRecord(keyValid, "user", "/api/tasks", 201, "body1");
        IdempotencyRecord r2 = idempotencyService.saveRecord(keyExpired, "user", "/api/tasks", 201, "body2");

        r2.setExpiresAt(LocalDateTime.now().minusHours(2));

        idempotencyService.removeExpiredRecords();

        assertTrue(idempotencyService.getValidRecord(keyValid, "user").isPresent());
        assertFalse(idempotencyService.getValidRecord(keyExpired, "user").isPresent());
    }
}
