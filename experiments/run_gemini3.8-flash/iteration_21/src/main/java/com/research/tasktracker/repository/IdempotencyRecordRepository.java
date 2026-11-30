package com.research.tasktracker.repository;

import com.research.tasktracker.model.IdempotencyRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, Long> {
    Optional<IdempotencyRecord> findByIdempotencyKeyAndPrincipal(String idempotencyKey, String principal);
    List<IdempotencyRecord> findByExpiresAtBefore(LocalDateTime dateTime);
    void deleteByIdempotencyKeyAndPrincipal(String idempotencyKey, String principal);
}
