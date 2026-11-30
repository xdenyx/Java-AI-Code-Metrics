package com.research.tasktracker.service;

import com.research.tasktracker.model.IdempotencyRecord;
import com.research.tasktracker.repository.IdempotencyRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
@Transactional
public class IdempotencyService {

    private final IdempotencyRecordRepository repository;

    public IdempotencyService(IdempotencyRecordRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Optional<IdempotencyRecord> getValidRecord(String key, String principal) {
        Optional<IdempotencyRecord> opt = repository.findByIdempotencyKeyAndPrincipal(key, principal);
        if (opt.isPresent()) {
            IdempotencyRecord record = opt.get();
            if (record.isExpired()) {
                return Optional.empty();
            }
            return Optional.of(record);
        }
        return Optional.empty();
    }

    public IdempotencyRecord saveRecord(String key, String principal, String requestPath, int status, String responseBody) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = now.plusHours(24);

        Optional<IdempotencyRecord> existingOpt = repository.findByIdempotencyKeyAndPrincipal(key, principal);
        IdempotencyRecord record;
        if (existingOpt.isPresent()) {
            record = existingOpt.get();
            record.setRequestPath(requestPath);
            record.setResponseStatus(status);
            record.setResponseBody(responseBody);
            record.setCreatedAt(now);
            record.setExpiresAt(expiresAt);
        } else {
            record = new IdempotencyRecord(key, principal, requestPath, status, responseBody, now, expiresAt);
        }
        return repository.save(record);
    }

    public void removeExpiredRecords() {
        repository.deleteAll(repository.findByExpiresAtBefore(LocalDateTime.now()));
    }

    public void clearAll() {
        repository.deleteAll();
    }
}
