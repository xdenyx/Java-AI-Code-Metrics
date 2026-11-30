package com.research.tasktracker.service;

import com.research.tasktracker.dto.AuditLogResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.AuditLog;
import com.research.tasktracker.repository.AuditLogRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditLogServiceTest {

    @Mock
    private AuditLogRepository auditLogRepository;

    @InjectMocks
    private AuditLogService auditLogService;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(String email) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(email, null,
                        AuthorityUtils.createAuthorityList("ROLE_MEMBER")));
    }

    @Test
    void recordUsesAuthenticatedPrincipal() {
        authenticate("dev@example.com");
        when(auditLogRepository.save(any(AuditLog.class))).thenAnswer(invocation -> {
            AuditLog toSave = invocation.getArgument(0);
            toSave.setId(1L);
            return toSave;
        });

        AuditLogResponse response = auditLogService.record("PROJECT", 7L, AuditAction.CREATE, "created project");

        assertEquals(1L, response.getId());
        assertEquals("PROJECT", response.getEntityType());
        assertEquals(7L, response.getEntityId());
        assertEquals(AuditAction.CREATE, response.getAction());
        assertEquals("dev@example.com", response.getPrincipal());
        assertEquals("created project", response.getDetails());
        assertNotNull(response.getTimestamp());

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(captor.capture());
        assertEquals("PROJECT", captor.getValue().getEntityType());
        assertEquals("dev@example.com", captor.getValue().getPrincipal());
    }

    @Test
    void recordFallsBackToSystemWhenUnauthenticated() {
        SecurityContextHolder.clearContext();
        when(auditLogRepository.save(any(AuditLog.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AuditLogResponse response = auditLogService.record("TASK", 3L, AuditAction.DELETE, "deleted task");

        assertEquals(AuditLogService.PRINCIPAL_SYSTEM, response.getPrincipal());
    }

    @Test
    void recordFallsBackToSystemForAnonymousUser() {
        SecurityContextHolder.getContext().setAuthentication(
                new AnonymousAuthenticationToken("key", "anonymousUser",
                        AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
        when(auditLogRepository.save(any(AuditLog.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AuditLogResponse response = auditLogService.record("TASK", 4L, AuditAction.UPDATE, "updated task");

        assertEquals(AuditLogService.PRINCIPAL_SYSTEM, response.getPrincipal());
    }

    @Test
    void findWithoutFiltersReturnsAllLogs() {
        when(auditLogRepository.findAllByOrderByTimestampDesc()).thenReturn(Arrays.asList(log(1L), log(2L)));

        List<AuditLogResponse> responses = auditLogService.find(null, null, null);

        assertEquals(2, responses.size());
    }

    @Test
    void findWithEntityTypeAndIdUsesCombinedQuery() {
        when(auditLogRepository.findByEntityTypeAndEntityIdOrderByTimestampDesc("TASK", 9L))
                .thenReturn(Arrays.asList(log(5L)));

        List<AuditLogResponse> responses = auditLogService.find("TASK", 9L, null);

        assertEquals(1, responses.size());
        assertEquals(5L, responses.get(0).getId());
    }

    @Test
    void findWithPrincipalUsesPrincipalQuery() {
        when(auditLogRepository.findByPrincipalOrderByTimestampDesc("dev@example.com"))
                .thenReturn(Arrays.asList(log(6L)));

        List<AuditLogResponse> responses = auditLogService.find(null, null, "dev@example.com");

        assertEquals(1, responses.size());
    }

    @Test
    void findByIdThrowsWhenMissing() {
        when(auditLogRepository.findById(123L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> auditLogService.findById(123L));
    }

    @Test
    void findByIdReturnsMappedResponse() {
        when(auditLogRepository.findById(11L)).thenReturn(Optional.of(log(11L)));

        AuditLogResponse response = auditLogService.findById(11L);

        assertEquals(11L, response.getId());
        assertEquals("TASK", response.getEntityType());
    }

    private AuditLog log(Long id) {
        AuditLog auditLog = new AuditLog("TASK", id, AuditAction.CREATE, "tester@example.com", "details");
        auditLog.setId(id);
        auditLog.setTimestamp(java.time.LocalDateTime.now());
        return auditLog;
    }
}
