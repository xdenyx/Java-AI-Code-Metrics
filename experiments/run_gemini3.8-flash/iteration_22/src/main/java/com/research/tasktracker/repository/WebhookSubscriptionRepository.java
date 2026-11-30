package com.research.tasktracker.repository;

import com.research.tasktracker.model.WebhookSubscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface WebhookSubscriptionRepository extends JpaRepository<WebhookSubscription, Long> {
    List<WebhookSubscription> findByProjectId(Long projectId);
    List<WebhookSubscription> findByProjectIdAndActiveTrue(Long projectId);
    List<WebhookSubscription> findByActiveTrue();
    void deleteByProjectId(Long projectId);
}
