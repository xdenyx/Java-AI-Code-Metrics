package com.research.tasktracker.service;

import com.research.tasktracker.model.AuditLog;
import com.research.tasktracker.repository.AuditLogRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock
    private AuditLogRepository auditLogRepository;

    @InjectMocks
    private AuditService auditService;

    @Test
    void testLogWithAuthenticatedUser() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin@research.com", "password", java.util.Collections.emptyList())
        );

        auditService.log("CREATE", "Project", 1L, "Created test project");

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository, times(1)).save(captor.capture());

        AuditLog savedLog = captor.getValue();
        assertEquals("CREATE", savedLog.getAction());
        assertEquals("Project", savedLog.getEntityName());
        assertEquals(1L, savedLog.getEntityId());
        assertEquals("admin@research.com", savedLog.getPrincipal());
        assertEquals("Created test project", savedLog.getDetails());
        assertNotNull(savedLog.getTimestamp());

        SecurityContextHolder.clearContext();
    }

    @Test
    void testLogWithoutAuthenticatedUser() {
        SecurityContextHolder.clearContext();

        auditService.log("DELETE", "Task", 5L, "Deleted test task");

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository, times(1)).save(captor.capture());

        AuditLog savedLog = captor.getValue();
        assertEquals("DELETE", savedLog.getAction());
        assertEquals("Task", savedLog.getEntityName());
        assertEquals(5L, savedLog.getEntityId());
        assertEquals("anonymous", savedLog.getPrincipal());
        assertEquals("Deleted test task", savedLog.getDetails());
        assertNotNull(savedLog.getTimestamp());
    }
}
