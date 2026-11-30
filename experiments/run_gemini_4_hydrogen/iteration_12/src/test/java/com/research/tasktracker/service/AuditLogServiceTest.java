package com.research.tasktracker.service;

import com.research.tasktracker.dto.AuditLogResponse;
import com.research.tasktracker.dto.PagedResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.AuditLog;
import com.research.tasktracker.repository.AuditLogRepository;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditLogServiceTest {

    @Mock
    private AuditLogRepository auditLogRepository;

    @InjectMocks
    private AuditLogService auditLogService;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void record_whenAuthenticated_shouldCapturePrincipalAndRoles() {
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                "admin@team.com",
                null,
                Arrays.asList(new SimpleGrantedAuthority("ROLE_ADMIN"))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);

        when(auditLogRepository.save(any(AuditLog.class))).thenAnswer(invocation -> {
            AuditLog log = invocation.getArgument(0);
            log.setId(10L);
            log.setTimestamp(LocalDateTime.of(2025, 11, 1, 12, 0));
            return log;
        });

        AuditLogResponse response = auditLogService.record("Project", 5L, AuditAction.CREATE, "Created project");

        assertNotNull(response);
        assertEquals(10L, response.getId());
        assertEquals("Project", response.getEntityType());
        assertEquals(5L, response.getEntityId());
        assertEquals(AuditAction.CREATE, response.getAction());
        assertEquals("admin@team.com", response.getPrincipal());
        assertEquals("ROLE_ADMIN", response.getPrincipalRoles());
        assertEquals("Created project", response.getDetails());
        assertNotNull(response.getTimestamp());

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(captor.capture());
        assertEquals("admin@team.com", captor.getValue().getPrincipal());
    }

    @Test
    void record_whenUnauthenticatedAndNoFallback_shouldDefaultToSystem() {
        SecurityContextHolder.clearContext();
        when(auditLogRepository.save(any(AuditLog.class))).thenAnswer(invocation -> {
            AuditLog log = invocation.getArgument(0);
            log.setId(11L);
            log.setTimestamp(LocalDateTime.now());
            return log;
        });

        AuditLogResponse response = auditLogService.record("Task", 2L, AuditAction.DELETE, "Deleted task");

        assertEquals("SYSTEM", response.getPrincipal());
        assertEquals("SYSTEM", response.getPrincipalRoles());
    }

    @Test
    void record_whenUnauthenticatedWithFallback_shouldUseFallbackPrincipal() {
        SecurityContextHolder.clearContext();
        when(auditLogRepository.save(any(AuditLog.class))).thenAnswer(invocation -> {
            AuditLog log = invocation.getArgument(0);
            log.setId(12L);
            log.setTimestamp(LocalDateTime.now());
            return log;
        });

        AuditLogResponse response = auditLogService.record(
                "User",
                3L,
                AuditAction.CREATE,
                "newuser@team.com",
                "ROLE_MEMBER",
                "Registered user"
        );

        assertEquals("newuser@team.com", response.getPrincipal());
        assertEquals("ROLE_MEMBER", response.getPrincipalRoles());
    }

    @Test
    void searchAuditLogs_shouldReturnMappedPagedResponse() {
        AuditLog log = new AuditLog("Task", 1L, AuditAction.UPDATE, "member@team.com", "ROLE_MEMBER", "Updated");
        log.setId(100L);
        log.setTimestamp(LocalDateTime.of(2025, 11, 2, 10, 0));
        Pageable pageable = PageRequest.of(0, 10, Sort.by("timestamp").descending());
        Page<AuditLog> page = new PageImpl<>(Collections.singletonList(log), pageable, 1);

        when(auditLogRepository.findAll(ArgumentMatchers.<Specification<AuditLog>>any(), any(Pageable.class))) 
                .thenReturn(page);

        PagedResponse<AuditLogResponse> result = auditLogService.searchAuditLogs(
                "Task", 1L, AuditAction.UPDATE, "member@team.com", null, null, pageable
        );

        assertEquals(1, result.getContent().size());
        assertEquals(100L, result.getContent().get(0).getId());
        assertEquals(1L, result.getTotalElements());
        assertTrue(result.isFirst());
        assertTrue(result.isLast());
    }

    @Test
    void searchAuditLogs_whenFromAfterTo_shouldThrowIllegalArgument() {
        LocalDateTime from = LocalDateTime.of(2025, 11, 10, 0, 0);
        LocalDateTime to = LocalDateTime.of(2025, 11, 1, 0, 0);

        assertThrows(IllegalArgumentException.class, () -> auditLogService.searchAuditLogs(
                null, null, null, null, from, to, PageRequest.of(0, 10)
        ));
        verify(auditLogRepository, never()).findAll(ArgumentMatchers.<Specification<AuditLog>>any(), any(Pageable.class));
    }

    @Test
    void searchAuditLogs_whenPageSizeExceedsMax_shouldThrowIllegalArgument() {
        assertThrows(IllegalArgumentException.class, () -> auditLogService.searchAuditLogs(
                null, null, null, null, null, null, PageRequest.of(0, 101)
        ));
    }

    @Test
    void searchAuditLogs_whenInvalidSortField_shouldThrowIllegalArgument() {
        assertThrows(IllegalArgumentException.class, () -> auditLogService.searchAuditLogs(
                null, null, null, null, null, null, PageRequest.of(0, 10, Sort.by("badField"))
        ));
    }

    @Test
    void getAuditLogById_whenMissing_shouldThrowResourceNotFound() {
        when(auditLogRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> auditLogService.getAuditLogById(999L));
    }

    @Test
    void getAuditLogsForEntity_whenBlankEntityType_shouldThrowIllegalArgument() {
        assertThrows(IllegalArgumentException.class, () -> auditLogService.getAuditLogsForEntity(" ", 1L));
    }

    @Test
    void getAuditLogsForEntity_shouldReturnOrderedList() {
        AuditLog l1 = new AuditLog("Project", 7L, AuditAction.CREATE, "a@team.com", "ROLE_ADMIN", "Created");
        l1.setId(1L);
        l1.setTimestamp(LocalDateTime.of(2025, 11, 1, 9, 0));
        AuditLog l2 = new AuditLog("Project", 7L, AuditAction.UPDATE, "b@team.com", "ROLE_MEMBER", "Updated");
        l2.setId(2L);
        l2.setTimestamp(LocalDateTime.of(2025, 11, 1, 10, 0));

        when(auditLogRepository.findByEntityTypeIgnoreCaseAndEntityIdOrderByTimestampAsc("Project", 7L))
                .thenReturn(Arrays.asList(l1, l2));

        List<AuditLogResponse> responses = auditLogService.getAuditLogsForEntity("Project", 7L);

        assertEquals(2, responses.size());
        assertEquals(AuditAction.CREATE, responses.get(0).getAction());
        assertEquals(AuditAction.UPDATE, responses.get(1).getAction());
    }
}
