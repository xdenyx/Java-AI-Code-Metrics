package com.research.tasktracker.service;

import com.research.tasktracker.model.IdempotencyKey;
import com.research.tasktracker.repository.IdempotencyKeyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
@Transactional
public class IdempotencyService {

    public static final long TTL_HOURS = 24L;

    private final IdempotencyKeyRepository repository;

    public IdempotencyService(IdempotencyKeyRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Optional<IdempotencyKey> find(String key, String principal, String method, String path) {
        if (key == null || principal == null || method == null || path == null) {
            return Optional.empty();
        }
        Optional<IdempotencyKey> found = repository
                .findByIdempotencyKeyAndPrincipalAndMethodAndPath(key, principal, method, path);
        if (!found.isPresent()) {
            return Optional.empty();
        }
        IdempotencyKey record = found.get();
        if (record.getExpiresAt() != null && record.getExpiresAt().isBefore(LocalDateTime.now())) {
            repository.delete(record);
            return Optional.empty();
        }
        return found;
    }

    public IdempotencyKey store(String key, String principal, String method, String path,
                                int status, String body, String contentType) {
        IdempotencyKey record = new IdempotencyKey();
        record.setIdempotencyKey(key);
        record.setPrincipal(principal);
        record.setMethod(method);
        record.setPath(path);
        record.setResponseStatus(status);
        record.setResponseBody(body == null ? "" : body);
        record.setContentType(contentType == null ? "application/json" : contentType);
        LocalDateTime now = LocalDateTime.now();
        record.setCreatedAt(now);
        record.setExpiresAt(now.plusHours(TTL_HOURS));
        return repository.save(record);
    }

    public long purgeExpired() {
        return repository.deleteByExpiresAtBefore(LocalDateTime.now());
    }
}
