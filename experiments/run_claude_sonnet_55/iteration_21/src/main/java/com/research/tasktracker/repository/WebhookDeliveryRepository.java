package com.research.tasktracker.repository;

import com.research.tasktracker.model.WebhookDelivery;
import com.research.tasktracker.model.WebhookDeliveryStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface WebhookDeliveryRepository extends JpaRepository<WebhookDelivery, Long> {

    List<WebhookDelivery> findBySubscriptionIdOrderByIdDesc(Long subscriptionId);

    List<WebhookDelivery> findByProjectIdAndStatusAndNextAttemptAtLessThanEqualOrderByIdAsc(
            Long projectId, WebhookDeliveryStatus status, LocalDateTime now);

    void deleteBySubscriptionId(Long subscriptionId);

    void deleteByProjectId(Long projectId);
}
