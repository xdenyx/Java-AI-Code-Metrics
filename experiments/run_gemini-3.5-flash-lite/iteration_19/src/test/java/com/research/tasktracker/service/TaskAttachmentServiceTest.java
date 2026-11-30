package com.research.tasktracker.service;

import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskAttachment;
import com.research.tasktracker.repository.TaskAttachmentRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskAttachmentServiceTest {

    @Mock
    private TaskAttachmentRepository attachmentRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectService projectService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private TaskAttachmentService attachmentService;

    @Test
    void testAddAttachmentSuccess() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("user@research.com", "password", java.util.Collections.emptyList())
        );

        Project project = new Project("Project", "Desc");
        project.setId(1L);

        Task task = new Task();
        task.setId(10L);
        task.setProject(project);
        project.getTasks().add(task);

        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(projectService.isUserMemberOfProject(eq(1L), any())).thenReturn(true);
        when(attachmentRepository.findByTaskId(10L)).thenReturn(new ArrayList<>());
        when(attachmentRepository.save(any(TaskAttachment.class))).thenAnswer(inv -> {
            TaskAttachment att = inv.getArgument(0);
            att.setId(100L);
            return att;
        });

        TaskAttachment created = attachmentService.addAttachment(10L, "spec.pdf", 2048L, "application/pdf", "checksum123");

        assertNotNull(created);
        assertEquals(100L, created.getId());
        assertEquals("spec.pdf", created.getFilename());
        assertEquals("user@research.com", created.getUploaderEmail());

        SecurityContextHolder.clearContext();
    }

    @Test
    void testExceedTaskAttachmentLimitThrows() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("user@research.com", "password", java.util.Collections.emptyList())
        );

        Project project = new Project("Project", "Desc");
        project.setId(1L);

        Task task = new Task();
        task.setId(10L);
        task.setProject(project);

        List<TaskAttachment> existingList = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            existingList.add(new TaskAttachment(task, "file" + i + ".txt", 100L, "text/plain", "sum" + i, "user@research.com"));
        }

        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(projectService.isUserMemberOfProject(eq(1L), any())).thenReturn(true);
        when(attachmentRepository.findByTaskId(10L)).thenReturn(existingList);

        Exception ex = assertThrows(IllegalStateException.class, () -> {
            attachmentService.addAttachment(10L, "eleven.txt", 100L, "text/plain", "sum11");
        });

        assertTrue(ex.getMessage().contains("maximum limit of 10 attachments"));

        SecurityContextHolder.clearContext();
    }

    @Test
    void testExceedProjectStorageQuotaThrows() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("user@research.com", "password", java.util.Collections.emptyList())
        );

        Project project = new Project(
                "Project", "Desc");
        project.setId(1L);

        Task task = new Task();
        task.setId(10L);
        task.setProject(project);
        project.getTasks().add(task);

        List<TaskAttachment> existingList = new ArrayList<>();
        // Create 50 MB exactly in attachments (50 * 1024 * 1024 bytes)
        long hugeSize = 50L * 1024L * 1024L;
        existingList.add(new TaskAttachment(task, "massive.iso", hugeSize, "application/octet-stream", "checksum", "user@research.com"));

        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(projectService.isUserMemberOfProject(eq(1L), any())).thenReturn(true);
        when(attachmentRepository.findByTaskId(10L)).thenReturn(existingList);

        Exception ex = assertThrows(IllegalStateException.class, () -> {
            attachmentService.addAttachment(10L, "extra.txt", 1024L, "text/plain", "sum");
        });

        assertTrue(ex.getMessage().contains("50 MB storage quota limit"));

        SecurityContextHolder.clearContext();
    }
}
