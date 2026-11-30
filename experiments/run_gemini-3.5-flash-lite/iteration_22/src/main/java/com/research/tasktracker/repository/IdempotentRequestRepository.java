package com.research.tasktracker.repository;

import com.research.tasktracker.model.IdempotentRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface IdempotentRequestRepository extends JpaRepository<IdempotentRequest, Long> {
    Optional<IdempotentRequest> findByUserEmailAndIdempotencyKey(String userEmail, String idempotencyKey);
}
