package com.research.tasktracker.repository;

import com.research.tasktracker.model.IdempotencyRecord;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, Long> {

    Optional<IdempotencyRecord> findByPrincipalAndHttpMethodAndRequestPathAndIdempotencyKey(
            String principal,
            String httpMethod,
            String requestPath,
            String idempotencyKey
    );

    long deleteByExpiresAtBefore(LocalDateTime cutoff);
}