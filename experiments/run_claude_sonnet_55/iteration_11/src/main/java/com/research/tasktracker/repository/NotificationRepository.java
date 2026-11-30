package com.research.tasktracker.repository;

import com.research.tasktracker.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByRecipientOrderByCreatedAtDescIdDesc(String recipient);

    List<Notification> findByRecipientAndReadFalseOrderByCreatedAtDescIdDesc(String recipient);
}
