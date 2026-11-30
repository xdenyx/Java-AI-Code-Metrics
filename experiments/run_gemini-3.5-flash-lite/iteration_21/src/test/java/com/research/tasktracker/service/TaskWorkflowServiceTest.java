package com.research.tasktracker.service;

import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskWorkflowServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectService projectService;

    @Mock
    private AuditService auditService;

    @Mock
    private TaskCommentService taskCommentService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private TaskService taskService;

    @Test
    void testValidTransitionWorkflow() {
        Project project = new Project("Project", "Desc");
        project.setId(1L);

        Task task = new Task();
        task.setId(1L);
        task.setStatus(TaskStatus.BACKLOG);
        task.setProject(project);

        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));
        when(projectService.isUserMemberOfProject(any(), any())).thenReturn(true);

        // BACKLOG -> TODO
        Task updated = taskService.transitionTask(1L, TaskStatus.TODO, null);
        assertEquals(TaskStatus.TODO, updated.getStatus());

        // TODO -> IN_PROGRESS
        updated = taskService.transitionTask(1L, TaskStatus.IN_PROGRESS, null);
        assertEquals(TaskStatus.IN_PROGRESS, updated.getStatus());

        // IN_PROGRESS -> BLOCKED (Requires comment)
        Exception ex = assertThrows(IllegalArgumentException.class, () -> {
            taskService.transitionTask(1L, TaskStatus.BLOCKED, null);
        });
        assertTrue(ex.getMessage().contains("resolution comment is required"));

        // IN_PROGRESS -> BLOCKED with comment
        updated = taskService.transitionTask(1L, TaskStatus.BLOCKED, "Waiting on API spec");
        assertEquals(TaskStatus.BLOCKED, updated.getStatus());
    }

    @Test
    void testInvalidTransitionThrows() {
        Project project = new Project("Project", "Desc");
        project.setId(1L);

        Task task = new Task();
        task.setId(2L);
        task.setStatus(TaskStatus.BACKLOG);
        task.setProject(project);

        when(taskRepository.findById(2L)).thenReturn(Optional.of(task));
        when(projectService.isUserMemberOfProject(any(), any())).thenReturn(true);

        // BACKLOG -> DONE is not directly allowed
        Exception ex = assertThrows(IllegalStateException.class, () -> {
            taskService.transitionTask(2L, TaskStatus.DONE, "Done");
        });
        assertTrue(ex.getMessage().contains("Invalid status transition"));
    }

    @Test
    void testArchiveTaskUnauthorizedRoleThrows() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("contributor@research.com", "password", java.util.Collections.singletonList(() -> "ROLE_MEMBER"))
        );

        Project project = new Project("Project", "Desc");
        project.setId(1L);

        Task task = new Task();
        task.setId(3L);
        task.setStatus(TaskStatus.DONE);
        task.setProject(project);

        when(taskRepository.findById(3L)).thenReturn(Optional.of(task));
        when(projectService.isUserMemberOfProject(any(), any())).thenReturn(true);
        when(projectService.isUserMaintainerOrOwner(1L, "contributor@research.com")).thenReturn(false);

        Exception ex = assertThrows(SecurityException.class, () -> {
            taskService.transitionTask(3L, TaskStatus.ARCHIVED, null);
        });

        assertTrue(ex.getMessage().contains("Only Admins, Owners, or Maintainers can archive tasks"));

        SecurityContextHolder.clearContext();
    }
}
