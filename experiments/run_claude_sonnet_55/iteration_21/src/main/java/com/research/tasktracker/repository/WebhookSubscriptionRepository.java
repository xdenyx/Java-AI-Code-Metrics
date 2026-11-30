package com.research.tasktracker.repository;

import com.research.tasktracker.model.WebhookSubscription;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WebhookSubscriptionRepository extends JpaRepository<WebhookSubscription, Long> {

    List<WebhookSubscription> findByProjectIdOrderByIdAsc(Long projectId);

    Optional<WebhookSubscription> findByProjectIdAndUrl(Long projectId, String url);

    long countByProjectId(Long projectId);

    void deleteByProjectId(Long projectId);
}
