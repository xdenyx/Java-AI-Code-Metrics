package com.research.tasktracker.repository;

import com.research.tasktracker.model.WebhookDeliveryLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface WebhookDeliveryLogRepository extends JpaRepository<WebhookDeliveryLog, Long> {
    List<WebhookDeliveryLog> findBySubscriptionId(Long subscriptionId);
    List<WebhookDeliveryLog> findBySuccessFalseAndNextRetryTimeLessThanEqual(LocalDateTime now);
}
