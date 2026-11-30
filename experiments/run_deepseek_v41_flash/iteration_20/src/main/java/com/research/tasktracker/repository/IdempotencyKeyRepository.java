package com.research.tasktracker.repository;

import com.research.tasktracker.model.IdempotencyKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface IdempotencyKeyRepository extends JpaRepository<IdempotencyKey, Long> {

    Optional<IdempotencyKey> findByIdempotencyKeyAndPrincipalAndMethodAndPath(
            String idempotencyKey, String principal, String method, String path);

    long deleteByExpiresAtBefore(LocalDateTime threshold);
}
