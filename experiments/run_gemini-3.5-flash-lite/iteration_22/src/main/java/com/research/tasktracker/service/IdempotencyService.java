package com.research.tasktracker.service;

import com.research.tasktracker.model.IdempotentRequest;
import com.research.tasktracker.repository.IdempotentRequestRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
public class IdempotencyService {

    private final IdempotentRequestRepository idempotentRequestRepository;

    public IdempotencyService(IdempotentRequestRepository idempotentRequestRepository) {
        this.idempotentRequestRepository = idempotentRequestRepository;
    }

    public Optional<IdempotentRequest> getCachedResponse(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.trim().isEmpty()) {
            return Optional.empty();
        }
        String userEmail = getCurrentUserEmail();
        Optional<IdempotentRequest> reqOpt = idempotentRequestRepository.findByUserEmailAndIdempotencyKey(userEmail, idempotencyKey);
        if (reqOpt.isPresent()) {
            IdempotentRequest req = reqOpt.get();
            // 24 hour window check
            if (req.getCreatedAt().plusHours(24).isAfter(LocalDateTime.now())) {
                return Optional.of(req);
            } else {
                idempotentRequestRepository.delete(req);
            }
        }
        return Optional.empty();
    }

    @Transactional
    public void saveResponse(String idempotencyKey, String responseJson, int responseStatus) {
        if (idempotencyKey == null || idempotencyKey.trim().isEmpty()) {
            return;
        }
        String userEmail = getCurrentUserEmail();
        Optional<IdempotentRequest> existing = idempotentRequestRepository.findByUserEmailAndIdempotencyKey(userEmail, idempotencyKey);
        if (existing.isPresent()) {
            IdempotentRequest req = existing.get();
            req.setResponseJson(responseJson);
            req.setResponseStatus(responseStatus);
            req.setCreatedAt(LocalDateTime.now());
            idempotentRequestRepository.save(req);
        } else {
            IdempotentRequest req = new IdempotentRequest(userEmail, idempotencyKey, responseJson, responseStatus);
            idempotentRequestRepository.save(req);
        }
    }

    private String getCurrentUserEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getName() != null && !auth.getName().equals("anonymousUser")) {
            return auth.getName();
        }
        return "system@research.com";
    }
}
