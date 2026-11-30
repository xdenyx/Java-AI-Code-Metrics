package com.research.tasktracker.repository;

import com.research.tasktracker.model.WebhookSubscription;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface WebhookSubscriptionRepository extends JpaRepository<WebhookSubscription, Long> {

    List<WebhookSubscription> findByProjectIdOrderByIdAsc(Long projectId);

    List<WebhookSubscription> findByProjectIdAndActiveTrueOrderByIdAsc(Long projectId);

    Optional<WebhookSubscription> findByIdAndProjectId(Long id, Long projectId);
}