package com.research.tasktracker.repository;

import com.research.tasktracker.model.WebhookDeliveryLog;
import com.research.tasktracker.model.WebhookDeliveryStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface WebhookDeliveryLogRepository extends JpaRepository<WebhookDeliveryLog, Long> {

    Page<WebhookDeliveryLog> findBySubscriptionIdOrderByCreatedAtDescIdDesc(Long subscriptionId, Pageable pageable);

    Page<WebhookDeliveryLog> findBySubscriptionIdAndStatusOrderByCreatedAtDescIdDesc(
            Long subscriptionId, WebhookDeliveryStatus status, Pageable pageable);

    Optional<WebhookDeliveryLog> findByIdAndSubscriptionId(Long id, Long subscriptionId);

    List<WebhookDeliveryLog> findByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAscIdAsc(
            WebhookDeliveryStatus status, LocalDateTime referenceTime);
}