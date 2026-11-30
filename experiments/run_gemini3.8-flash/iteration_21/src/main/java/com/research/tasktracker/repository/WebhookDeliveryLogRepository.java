package com.research.tasktracker.repository;

import com.research.tasktracker.model.DeliveryStatus;
import com.research.tasktracker.model.WebhookDeliveryLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface WebhookDeliveryLogRepository extends JpaRepository<WebhookDeliveryLog, Long> {
    List<WebhookDeliveryLog> findBySubscriptionIdOrderByCreatedAtDesc(Long subscriptionId);
    List<WebhookDeliveryLog> findBySubscriptionIdAndStatusOrderByCreatedAtDesc(Long subscriptionId, DeliveryStatus status);
    List<WebhookDeliveryLog> findBySubscriptionProjectIdOrderByCreatedAtDesc(Long projectId);
    List<WebhookDeliveryLog> findByStatusAndNextRetryAtLessThanEqualAndAttemptCountLessThan(DeliveryStatus status, LocalDateTime dateTime, int maxAttempts);
    void deleteBySubscriptionId(Long subscriptionId);
}
