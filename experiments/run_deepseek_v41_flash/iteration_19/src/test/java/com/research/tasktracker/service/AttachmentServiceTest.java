package com.research.tasktracker.service;

import com.research.tasktracker.dto.AttachmentRequest;
import com.research.tasktracker.dto.AttachmentResponse;
import com.research.tasktracker.dto.AttachmentUsageResponse;
import com.research.tasktracker.exception.ForbiddenOperationException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Attachment;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.repository.AttachmentRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AttachmentServiceTest {

    @Mock
    private AttachmentRepository attachmentRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectRepository projectRepository;

    @InjectMocks
    private AttachmentService attachmentService;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(String email, String... authorities) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(email, null,
                        AuthorityUtils.createAuthorityList(authorities)));
    }

    private Project project(Long id) {
        Project project = new Project("Alpha", "Alpha project");
        project.setId(id);
        return project;
    }

    private Task task(Long id, Project project) {
        Task task = new Task();
        task.setId(id);
        task.setTitle("Task");
        task.setProject(project);
        return task;
    }

    private Attachment attachment(Long id, Long taskId, Long projectId, String uploader, long sizeBytes) {
        Attachment attachment = new Attachment();
        attachment.setId(id);
        attachment.setTaskId(taskId);
        attachment.setProjectId(projectId);
        attachment.setFilename("file.txt");
        attachment.setSizeBytes(sizeBytes);
        attachment.setMimeType("text/plain");
        attachment.setChecksum("checksum");
        attachment.setUploaderEmail(uploader);
        attachment.setCreatedAt(LocalDateTime.now());
        return attachment;
    }

    @Test
    void createAttachmentStoresMetadata() {
        authenticate("dev@example.com", "ROLE_MEMBER");
        Project project = project(1L);
        Task task = task(10L, project);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(attachmentRepository.countByTaskId(10L)).thenReturn(0L);
        when(attachmentRepository.sumSizeBytesByProjectId(1L)).thenReturn(0L);
        when(attachmentRepository.save(any(Attachment.class))).thenAnswer(invocation -> {
            Attachment saved = invocation.getArgument(0);
            saved.setId(100L);
            return saved;
        });

        AttachmentResponse response = attachmentService.create(10L,
                new AttachmentRequest("file.txt", 1024L, "text/plain", "checksum"));

        assertEquals(100L, response.getId());
        assertEquals(10L, response.getTaskId());
        assertEquals(1L, response.getProjectId());
        assertEquals("file.txt", response.getFilename());
        assertEquals(1024L, response.getSizeBytes());
        assertEquals("text/plain", response.getMimeType());
        assertEquals("checksum", response.getChecksum());
        assertEquals("dev@example.com", response.getUploaderEmail());
        verify(attachmentRepository).save(any(Attachment.class));
    }

    @Test
    void createRejectsWhenTaskMissing() {
        when(taskRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> attachmentService.create(99L, new AttachmentRequest("file.txt", 1L, "text/plain", "checksum")));
        verify(attachmentRepository, never()).save(any(Attachment.class));
    }

    @Test
    void createRejectsWhenNotAuthenticated() {
        Project project = project(1L);
        Task task = task(10L, project);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));

        assertThrows(ForbiddenOperationException.class,
                () -> attachmentService.create(10L, new AttachmentRequest("file.txt", 1L, "text/plain", "checksum")));
        verify(attachmentRepository, never()).save(any(Attachment.class));
    }

    @Test
    void createRejectsWhenTaskLimitReached() {
        authenticate("dev@example.com", "ROLE_MEMBER");
        Project project = project(1L);
        Task task = task(10L, project);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(attachmentRepository.countByTaskId(10L)).thenReturn(10L);

        assertThrows(IllegalArgumentException.class,
                () -> attachmentService.create(10L, new AttachmentRequest("file.txt", 1L, "text/plain", "checksum")));
        verify(attachmentRepository, never()).save(any(Attachment.class));
    }

    @Test
    void createRejectsWhenProjectQuotaExceeded() {
        authenticate("dev@example.com", "ROLE_MEMBER");
        Project project = project(1L);
        Task task = task(10L, project);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(attachmentRepository.countByTaskId(10L)).thenReturn(0L);
        when(attachmentRepository.sumSizeBytesByProjectId(1L))
                .thenReturn(AttachmentService.MAX_PROJECT_STORAGE_BYTES - 10L);

        assertThrows(IllegalArgumentException.class,
                () -> attachmentService.create(10L, new AttachmentRequest("file.txt", 20L, "text/plain", "checksum")));
        verify(attachmentRepository, never()).save(any(Attachment.class));
    }

    @Test
    void createAllowsExactQuota() {
        authenticate("dev@example.com", "ROLE_MEMBER");
        Project project = project(1L);
        Task task = task(10L, project);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(attachmentRepository.countByTaskId(10L)).thenReturn(0L);
        when(attachmentRepository.sumSizeBytesByProjectId(1L))
                .thenReturn(AttachmentService.MAX_PROJECT_STORAGE_BYTES - 100L);
        when(attachmentRepository.save(any(Attachment.class))).thenAnswer(invocation -> {
            Attachment saved = invocation.getArgument(0);
            saved.setId(101L);
            return saved;
        });

        AttachmentResponse response = attachmentService.create(10L,
                new AttachmentRequest("file.txt", 100L, "text/plain", "checksum"));

        assertEquals(101L, response.getId());
        verify(attachmentRepository).save(any(Attachment.class));
    }

    @Test
    void createRejectsInvalidSize() {
        authenticate("dev@example.com", "ROLE_MEMBER");
        Project project = project(1L);
        Task task = task(10L, project);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));

        assertThrows(IllegalArgumentException.class,
                () -> attachmentService.create(10L, new AttachmentRequest("file.txt", 0L, "text/plain", "checksum")));
        verify(attachmentRepository, never()).save(any(Attachment.class));
    }

    @Test
    void findByTaskReturnsAttachments() {
        Project project = project(1L);
        Task task = task(10L, project);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(attachmentRepository.findByTaskIdOrderByIdAsc(10L))
                .thenReturn(List.of(attachment(1L, 10L, 1L, "dev@example.com", 100L)));

        List<AttachmentResponse> responses = attachmentService.findByTask(10L);

        assertEquals(1, responses.size());
        assertEquals(1L, responses.get(0).getId());
    }

    @Test
    void findByTaskMissingThrows() {
        when(taskRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> attachmentService.findByTask(404L));
    }

    @Test
    void findByProjectMissingThrows() {
        when(projectRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> attachmentService.findByProject(404L));
    }

    @Test
    void findByIdMissingThrows() {
        when(attachmentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> attachmentService.findById(99L));
    }

    @Test
    void deleteByUploaderSucceeds() {
        authenticate("author@example.com", "ROLE_MEMBER");
        Attachment attachment = attachment(1L, 10L, 1L, "author@example.com", 100L);
        when(attachmentRepository.findById(1L)).thenReturn(Optional.of(attachment));

        attachmentService.delete(1L);

        verify(attachmentRepository).delete(attachment);
    }

    @Test
    void deleteByOtherUserThrowsForbidden() {
        authenticate("other@example.com", "ROLE_MEMBER");
        Attachment attachment = attachment(1L, 10L, 1L, "author@example.com", 100L);
        when(attachmentRepository.findById(1L)).thenReturn(Optional.of(attachment));

        assertThrows(ForbiddenOperationException.class, () -> attachmentService.delete(1L));
        verify(attachmentRepository, never()).delete(any(Attachment.class));
    }

    @Test
    void deleteByAdminSucceeds() {
        authenticate("admin@example.com", "ROLE_ADMIN");
        Attachment attachment = attachment(1L, 10L, 1L, "author@example.com", 100L);
        when(attachmentRepository.findById(1L)).thenReturn(Optional.of(attachment));

        attachmentService.delete(1L);

        verify(attachmentRepository).delete(attachment);
    }

    @Test
    void projectUsageReturnsTotals() {
        Project project = project(1L);
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(attachmentRepository.sumSizeBytesByProjectId(1L)).thenReturn(123L);

        AttachmentUsageResponse usage = attachmentService.projectUsage(1L);

        assertEquals(1L, usage.getProjectId());
        assertEquals(123L, usage.getUsedBytes());
        assertEquals(AttachmentService.MAX_PROJECT_STORAGE_BYTES, usage.getQuotaBytes());
        assertEquals(AttachmentService.MAX_PROJECT_STORAGE_BYTES - 123L, usage.getRemainingBytes());
    }

    @Test
    void projectUsageMissingThrows() {
        when(projectRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> attachmentService.projectUsage(99L));
    }
}
