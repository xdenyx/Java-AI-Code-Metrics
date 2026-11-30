package com.research.tasktracker.repository;

import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    List<AuditLog> findAllByOrderByTimestampDesc();

    List<AuditLog> findByEntityTypeOrderByTimestampDesc(String entityType);

    List<AuditLog> findByEntityIdOrderByTimestampDesc(Long entityId);

    List<AuditLog> findByEntityTypeAndEntityIdOrderByTimestampDesc(String entityType, Long entityId);

    List<AuditLog> findByPrincipalOrderByTimestampDesc(String principal);

    List<AuditLog> findByActionOrderByTimestampDesc(AuditAction action);
}
