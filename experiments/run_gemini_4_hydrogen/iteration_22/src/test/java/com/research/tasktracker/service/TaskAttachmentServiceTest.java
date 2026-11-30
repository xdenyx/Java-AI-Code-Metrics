package com.research.tasktracker.service;

import com.research.tasktracker.dto.ProjectStorageSummaryResponse;
import com.research.tasktracker.dto.TaskAttachmentRequest;
import com.research.tasktracker.dto.TaskAttachmentResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.exception.StorageQuotaExceededException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskAttachment;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.TaskAttachmentRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskAttachmentServiceTest {

    @Mock
    private TaskAttachmentRepository taskAttachmentRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectService projectService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditLogService auditLogService;

    private TaskAttachmentService taskAttachmentService;

    private Project project;
    private Task task;
    private User alice;

    @BeforeEach
    void setUp() {
        taskAttachmentService = new TaskAttachmentService(
                taskAttachmentRepository,
                taskRepository,
                projectService,
                userRepository,
                auditLogService
        );
        project = new Project("Attachment Project", "Storage tests");
        project.setId(1L);
        task = new Task(project, "Upload Specs", "Attach diagrams", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, null, "alice@team.com");
        task.setId(10L);
        alice = new User("Alice", "alice@team.com", "pw", Role.MEMBER);
        alice.setId(100L);
    }

    @Test
    void addAttachment_whenValidAndWithinQuotas_shouldSaveAndRecordAudit() {
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(taskAttachmentRepository.countByTaskId(10L)).thenReturn(2L);
        when(taskAttachmentRepository.sumSizeByProjectId(1L)).thenReturn(1024L * 1024L);
        when(userRepository.findByEmailIgnoreCase("alice@team.com")).thenReturn(Optional.of(alice));
        when(taskAttachmentRepository.save(any(TaskAttachment.class))).thenAnswer(inv -> {
            TaskAttachment att = inv.getArgument(0);
            att.setId(50L);
            att.setUploadedAt(LocalDateTime.now());
            return att;
        });

        TaskAttachmentRequest request = new TaskAttachmentRequest(
                "  architecture.pdf  ",
                2048L,
                "application/pdf",
                "sha256:abc123"
        );
        TaskAttachmentResponse response = taskAttachmentService.addAttachment(10L, request, "alice@team.com");

        assertNotNull(response);
        assertEquals(50L, response.getId());
        assertEquals(10L, response.getTaskId());
        assertEquals(1L, response.getProjectId());
        assertEquals("architecture.pdf", response.getFilename());
        assertEquals(2048L, response.getSize());
        assertEquals("application/pdf", response.getMimeType());
        assertEquals("sha256:abc123", response.getChecksum());
        assertEquals("alice@team.com", response.getUploader());
        assertEquals("Alice", response.getUploaderName());
        verify(auditLogService).record(eq("TaskAttachment"), eq(50L), eq(AuditAction.CREATE), contains("architecture.pdf"));
    }

    @Test
    void addAttachment_whenTaskHasMax10Files_shouldThrowStorageQuotaExceededException() {
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(taskAttachmentRepository.countByTaskId(10L)).thenReturn(10L);

        TaskAttachmentRequest request = new TaskAttachmentRequest(
                "eleventh.txt",
                512L,
                "text/plain",
                "sha256:11"
        );

        assertThrows(StorageQuotaExceededException.class,
                () -> taskAttachmentService.addAttachment(10L, request, "alice@team.com"));
        verify(taskAttachmentRepository, never()).save(any(TaskAttachment.class));
    }

    @Test
    void addAttachment_whenProjectExceeds50MbQuota_shouldThrowStorageQuotaExceededException() {
        long fiftyMb = 50L * 1024L * 1024L;
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(taskAttachmentRepository.countByTaskId(10L)).thenReturn(1L);
        when(taskAttachmentRepository.sumSizeByProjectId(1L)).thenReturn(fiftyMb - 100L);

        TaskAttachmentRequest overQuota = new TaskAttachmentRequest(
                "too-big.bin",
                101L,
                "application/octet-stream",
                "sha256:over"
        );

        assertThrows(StorageQuotaExceededException.class,
                () -> taskAttachmentService.addAttachment(10L, overQuota, "alice@team.com"));
        verify(taskAttachmentRepository, never()).save(any(TaskAttachment.class));
    }

    @Test
    void addAttachment_whenExactly50MbBoundary_shouldSucceed() {
        long fiftyMb = 50L * 1024L * 1024L;
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(taskAttachmentRepository.countByTaskId(10L)).thenReturn(9L);
        when(taskAttachmentRepository.sumSizeByProjectId(1L)).thenReturn(fiftyMb - 1024L);
        when(userRepository.findByEmailIgnoreCase("alice@team.com")).thenReturn(Optional.of(alice));
        when(taskAttachmentRepository.save(any(TaskAttachment.class))).thenAnswer(inv -> {
            TaskAttachment att = inv.getArgument(0);
            att.setId(99L);
            att.setUploadedAt(LocalDateTime.now());
            return att;
        });

        TaskAttachmentRequest exactBoundary = new TaskAttachmentRequest(
                "exact-boundary.zip",
                1024L,
                "application/zip",
                "sha256:exact"
        );

        TaskAttachmentResponse response = taskAttachmentService.addAttachment(10L, exactBoundary, "alice@team.com");
        assertEquals(99L, response.getId());
        assertEquals(1024L, response.getSize());
    }

    @Test
    void addAttachment_whenInvalidInputsOrMissingTask_shouldThrowExpectedExceptions() {
        assertThrows(IllegalArgumentException.class, () -> taskAttachmentService.addAttachment(
                10L, new TaskAttachmentRequest("file.txt", 100L, "text/plain", "abc"), " "));
        assertThrows(IllegalArgumentException.class, () -> taskAttachmentService.addAttachment(
                10L, new TaskAttachmentRequest("  ", 100L, "text/plain", "abc"), "alice@team.com"));
        assertThrows(IllegalArgumentException.class, () -> taskAttachmentService.addAttachment(
                10L, new TaskAttachmentRequest("file.txt", 0L, "text/plain", "abc"), "alice@team.com"));
        assertThrows(IllegalArgumentException.class, () -> taskAttachmentService.addAttachment(
                10L, new TaskAttachmentRequest("file.txt", -10L, "text/plain", "abc"), "alice@team.com"));
        assertThrows(IllegalArgumentException.class, () -> taskAttachmentService.addAttachment(
                10L, new TaskAttachmentRequest("file.txt", 100L, "", "abc"), "alice@team.com"));
        assertThrows(IllegalArgumentException.class, () -> taskAttachmentService.addAttachment(
                10L, new TaskAttachmentRequest("file.txt", 100L, "text/plain", "  "), "alice@team.com"));

        when(taskRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> taskAttachmentService.addAttachment(
                999L, new TaskAttachmentRequest("file.txt", 100L, "text/plain", "abc"), "alice@team.com"));
    }

    @Test
    void deleteAttachment_shouldEnforceUploaderOrAdminPermissions() {
        TaskAttachment existing = new TaskAttachment(
                task, "notes.txt", 256L, "text/plain", "sha256:notes", "alice@team.com", "Alice");
        existing.setId(77L);

        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(taskAttachmentRepository.findByIdAndTaskId(77L, 10L)).thenReturn(Optional.of(existing));

        assertThrows(AccessDeniedException.class,
                () -> taskAttachmentService.deleteAttachment(10L, 77L, "bob@team.com", false));
        verify(taskAttachmentRepository, never()).delete(any(TaskAttachment.class));

        taskAttachmentService.deleteAttachment(10L, 77L, "ALICE@TEAM.COM", false);
        verify(taskAttachmentRepository).delete(existing);
        verify(auditLogService).record(eq("TaskAttachment"), eq(77L), eq(AuditAction.DELETE), contains("notes.txt"));
    }

    @Test
    void getProjectStorageSummary_andListing_shouldReturnAccurateUsage() {
        when(projectService.findProjectEntityById(1L)).thenReturn(project);
        when(taskAttachmentRepository.countByTaskProjectId(1L)).thenReturn(3L);
        when(taskAttachmentRepository.sumSizeByProjectId(1L)).thenReturn(10L * 1024L * 1024L);

        ProjectStorageSummaryResponse summary = taskAttachmentService.getProjectStorageSummary(1L);
        assertEquals(1L, summary.getProjectId());
        assertEquals("Attachment Project", summary.getProjectName());
        assertEquals(3L, summary.getTotalAttachmentCount());
        assertEquals(10L * 1024L * 1024L, summary.getTotalUsedBytes());
        assertEquals(50L * 1024L * 1024L, summary.getMaxProjectStorageBytes());
        assertEquals(40L * 1024L * 1024L, summary.getRemainingBytes());
        assertEquals(10, summary.getMaxAttachmentsPerTask());

        TaskAttachment a1 = new TaskAttachment(task, "a.png", 500L, "image/png", "sum1", "alice@team.com", "Alice");
        a1.setId(1L);
        TaskAttachment a2 = new TaskAttachment(task, "b.png", 600L, "image/png", "sum2", "alice@team.com", "Alice");
        a2.setId(2L);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(taskAttachmentRepository.findByTaskIdOrderByUploadedAtDescIdDesc(10L)).thenReturn(Arrays.asList(a2, a1));

        List<TaskAttachmentResponse> list = taskAttachmentService.getAttachmentsByTaskId(10L);
        assertEquals(2, list.size());
        assertEquals("b.png", list.get(0).getFilename());
    }
}
