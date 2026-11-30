package com.research.tasktracker.service;

import com.research.tasktracker.exception.IdempotencyConflictException;
import com.research.tasktracker.model.IdempotencyRecord;
import com.research.tasktracker.repository.IdempotencyRecordRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class IdempotencyService {

    public static final long DEFAULT_TTL_HOURS = 24L;

    private final IdempotencyRecordRepository idempotencyRecordRepository;
    private final Clock clock;
    private final long ttlHours;

    @Autowired
    public IdempotencyService(IdempotencyRecordRepository idempotencyRecordRepository) {
        this(idempotencyRecordRepository, Clock.systemUTC(), DEFAULT_TTL_HOURS);
    }

    public IdempotencyService(
            IdempotencyRecordRepository idempotencyRecordRepository,
            Clock clock,
            long ttlHours) {
        if (idempotencyRecordRepository == null) {
            throw new IllegalArgumentException("IdempotencyRecordRepository is required");
        }
        if (clock == null) {
            throw new IllegalArgumentException("Clock is required");
        }
        if (ttlHours <= 0L) {
            throw new IllegalArgumentException("TTL hours must be greater than 0");
        }
        this.idempotencyRecordRepository = idempotencyRecordRepository;
        this.clock = clock;
        this.ttlHours = ttlHours;
    }

    public Optional<IdempotencyRecord> findValidRecord(
            String principal,
            String httpMethod,
            String requestPath,
            String idempotencyKey,
            String requestHash) {
        String normalizedPrincipal = normalizePrincipal(principal);
        String normalizedMethod = normalizeMethod(httpMethod);
        String normalizedPath = normalizePath(requestPath);
        String normalizedKey = normalizeKey(idempotencyKey);

        Optional<IdempotencyRecord> existingOpt = idempotencyRecordRepository
                .findByPrincipalAndHttpMethodAndRequestPathAndIdempotencyKey(
                        normalizedPrincipal, normalizedMethod, normalizedPath, normalizedKey);
        if (existingOpt.isEmpty()) {
            return Optional.empty();
        }

        IdempotencyRecord existing = existingOpt.get();
        LocalDateTime now = LocalDateTime.now(clock);
        if (existing.getExpiresAt() == null || !existing.getExpiresAt().isAfter(now)) {
            idempotencyRecordRepository.delete(existing);
            idempotencyRecordRepository.flush();
            return Optional.empty();
        }

        if (!existing.getRequestHash().equals(requestHash)) {
            throw new IdempotencyConflictException(
                    "Idempotency-Key '" + normalizedKey + "' was already used with a different request payload"
            );
        }

        return Optional.of(existing);
    }

    public IdempotencyRecord saveRecord(
            String principal,
            String httpMethod,
            String requestPath,
            String idempotencyKey,
            String requestHash,
            int responseStatus,
            String contentType,
            String responseBody) {
        String normalizedPrincipal = normalizePrincipal(principal);
        String normalizedMethod = normalizeMethod(httpMethod);
        String normalizedPath = normalizePath(requestPath);
        String normalizedKey = normalizeKey(idempotencyKey);

        Optional<IdempotencyRecord> existingOpt = idempotencyRecordRepository
                .findByPrincipalAndHttpMethodAndRequestPathAndIdempotencyKey(
                        normalizedPrincipal, normalizedMethod, normalizedPath, normalizedKey);
        if (existingOpt.isPresent()) {
            IdempotencyRecord existing = existingOpt.get();
            LocalDateTime now = LocalDateTime.now(clock);
            if (existing.getExpiresAt() != null && existing.getExpiresAt().isAfter(now)) {
                return existing;
            }
            idempotencyRecordRepository.delete(existing);
            idempotencyRecordRepository.flush();
        }

        LocalDateTime now = LocalDateTime.now(clock);
        IdempotencyRecord record = new IdempotencyRecord(
                normalizedKey,
                normalizedPrincipal,
                normalizedMethod,
                normalizedPath,
                requestHash,
                responseStatus,
                contentType,
                responseBody,
                now,
                now.plusHours(ttlHours)
        );
        return idempotencyRecordRepository.save(record);
    }

    public long purgeExpiredRecords() {
        LocalDateTime now = LocalDateTime.now(clock);
        return idempotencyRecordRepository.deleteByExpiresAtBefore(now);
    }

    public String computeRequestHash(byte[] body) {
        byte[] safeBody = body != null ? body : new byte[0];
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(safeBody);
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(Character.forDigit((b >> 4) & 0xF, 16));
                hex.append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }

    private String normalizePrincipal(String principal) {
        if (principal == null || principal.trim().isEmpty()) {
            return "ANONYMOUS";
        }
        return principal.trim().toLowerCase();
    }

    private String normalizeMethod(String method) {
        return method != null ? method.trim().toUpperCase() : "POST";
    }

    private String normalizePath(String path) {
        return path != null ? path.trim() : "/";
    }

    private String normalizeKey(String key) {
        if (key == null || key.trim().isEmpty()) {
            throw new IllegalArgumentException("Idempotency-Key header must not be blank");
        }
        String trimmed = key.trim();
        if (trimmed.length() > 255) {
            throw new IllegalArgumentException("Idempotency-Key header must not exceed 255 characters");
        }
        return trimmed;
    }

    public String extractCharsetOrDefault(String encoding) {
        return (encoding != null && !encoding.trim().isEmpty()) ? encoding : StandardCharsets.UTF_8.name();
    }
}