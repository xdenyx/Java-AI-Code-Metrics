package com.research.tasktracker.repository;

import com.research.tasktracker.model.Notification;
import com.research.tasktracker.model.NotificationType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findAllByOrderByCreatedAtDesc();

    List<Notification> findByRecipientOrderByCreatedAtDesc(String recipient);

    List<Notification> findByTypeOrderByCreatedAtDesc(NotificationType type);

    List<Notification> findByRecipientAndTypeOrderByCreatedAtDesc(String recipient, NotificationType type);

    List<Notification> findByTaskId(Long taskId);
}
