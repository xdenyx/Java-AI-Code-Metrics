package com.research.tasktracker.service;

import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskComment;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskCommentRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SoftDeleteServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private TaskCommentRepository commentRepository;

    @Mock
    private ProjectService projectService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private SoftDeleteService softDeleteService;

    @Test
    void testSoftDeleteAndRestoreProjectAsAdmin() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin@research.com", "password", Collections.singletonList(() -> "ROLE_ADMIN"))
        );

        Project project = new Project("Project", "Desc");
        project.setId(1L);

        when(projectRepository.findActiveById(1L)).thenReturn(Optional.of(project));
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));

        softDeleteService.softDeleteProject(1L);
        assertNotNull(project.getDeletedAt());

        softDeleteService.restoreProject(1L);
        assertNull(project.getDeletedAt());

        SecurityContextHolder.clearContext();
    }

    @Test
    void testRestoreEntityAsNonAdminThrows() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("member@research.com", "password", Collections.singletonList(() -> "ROLE_MEMBER"))
        );

        Project project = new Project("Project", "Desc");
        project.setId(1L);

        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));

        assertThrows(SecurityException.class, () -> {
            softDeleteService.restoreProject(1L);
        });

        SecurityContextHolder.clearContext();
    }

    @Test
    void testSoftDeleteCommentAsAuthorSuccess() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("author@research.com", "password", Collections.singletonList(() -> "ROLE_MEMBER"))
        );

        TaskComment comment = new TaskComment();
        comment.setId(10L);
        comment.setAuthorEmail("author@research.com");

        when(commentRepository.findActiveById(10L)).thenReturn(Optional.of(comment));

        softDeleteService.softDeleteComment(10L);
        assertNotNull(comment.getDeletedAt());

        SecurityContextHolder.clearContext();
    }
}
