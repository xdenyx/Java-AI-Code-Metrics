package com.research.tasktracker.service;

import com.research.tasktracker.exception.ForbiddenOperationException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMembership;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskWorkflowServiceTest {

    @Mock
    private MembershipService membershipService;

    @InjectMocks
    private TaskWorkflowService workflowService;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void auth(String email, String... authorities) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(email, null,
                        AuthorityUtils.createAuthorityList(authorities)));
    }

    private Project project(Long id) {
        Project project = new Project("P", "d");
        project.setId(id);
        return project;
    }

    private Task task(TaskStatus status, Project project) {
        Task task = new Task();
        task.setId(1L);
        task.setTitle("T");
        task.setStatus(status);
        task.setProject(project);
        return task;
    }

    @Test
    void sameStatusIsNoOp() {
        workflowService.validateTransition(task(TaskStatus.TODO, null),
                TaskStatus.TODO, TaskStatus.TODO, null);
    }

    @Test
    void nullTargetStatusIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> workflowService.validateTransition(task(TaskStatus.TODO, null),
                        TaskStatus.TODO, null, null));
    }

    @Test
    void todoToInProgressIsAllowed() {
        workflowService.validateTransition(task(TaskStatus.TODO, null),
                TaskStatus.TODO, TaskStatus.IN_PROGRESS, null);
    }

    @Test
    void inProgressToInReviewIsAllowed() {
        workflowService.validateTransition(task(TaskStatus.IN_PROGRESS, null),
                TaskStatus.IN_PROGRESS, TaskStatus.IN_REVIEW, null);
    }

    @Test
    void backlogToDoneIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> workflowService.validateTransition(task(TaskStatus.BACKLOG, null),
                        TaskStatus.BACKLOG, TaskStatus.DONE, "done"));
    }

    @Test
    void archivedIsTerminalExceptRestore() {
        auth("admin@example.com", "ROLE_ADMIN");
        assertThrows(IllegalArgumentException.class,
                () -> workflowService.validateTransition(task(TaskStatus.ARCHIVED, null),
                        TaskStatus.ARCHIVED, TaskStatus.IN_PROGRESS, "restore"));
    }

    @Test
    void todoToBlockedRequiresComment() {
        Task task = task(TaskStatus.TODO, null);
        assertThrows(IllegalArgumentException.class,
                () -> workflowService.validateTransition(task, TaskStatus.TODO, TaskStatus.BLOCKED, null));
        assertThrows(IllegalArgumentException.class,
                () -> workflowService.validateTransition(task, TaskStatus.TODO, TaskStatus.BLOCKED, "   "));
        workflowService.validateTransition(task, TaskStatus.TODO, TaskStatus.BLOCKED, "Waiting on API");
    }

    @Test
    void inProgressToDoneRequiresComment() {
        Task task = task(TaskStatus.IN_PROGRESS, null);
        assertThrows(IllegalArgumentException.class,
                () -> workflowService.validateTransition(task, TaskStatus.IN_PROGRESS, TaskStatus.DONE, null));
        workflowService.validateTransition(task, TaskStatus.IN_PROGRESS, TaskStatus.DONE, "Delivered");
    }

    @Test
    void inReviewToDoneRequiresComment() {
        Task task = task(TaskStatus.IN_REVIEW, null);
        assertThrows(IllegalArgumentException.class,
                () -> workflowService.validateTransition(task, TaskStatus.IN_REVIEW, TaskStatus.DONE, null));
        workflowService.validateTransition(task, TaskStatus.IN_REVIEW, TaskStatus.DONE, "Approved");
    }

    @Test
    void todoToDoneDoesNotRequireComment() {
        workflowService.validateTransition(task(TaskStatus.TODO, null),
                TaskStatus.TODO, TaskStatus.DONE, null);
    }

    @Test
    void contributorCannotArchive() {
        Project project = project(11L);
        auth("contributor@example.com", "ROLE_MEMBER");
        ProjectMembership membership = new ProjectMembership();
        membership.setRole(ProjectRole.CONTRIBUTOR);
        when(membershipService.findByProjectAndEmail(11L, "contributor@example.com"))
                .thenReturn(membership);

        assertThrows(ForbiddenOperationException.class,
                () -> workflowService.validateTransition(task(TaskStatus.DONE, project),
                        TaskStatus.DONE, TaskStatus.ARCHIVED, null));
    }

    @Test
    void ownerCanArchive() {
        Project project = project(12L);
        auth("owner@example.com", "ROLE_MEMBER");
        ProjectMembership membership = new ProjectMembership();
        membership.setRole(ProjectRole.OWNER);
        when(membershipService.findByProjectAndEmail(12L, "owner@example.com"))
                .thenReturn(membership);

        workflowService.validateTransition(task(TaskStatus.DONE, project),
                TaskStatus.DONE, TaskStatus.ARCHIVED, null);
    }

    @Test
    void maintainerCanRestoreFromArchive() {
        Project project = project(13L);
        auth("maint@example.com", "ROLE_MEMBER");
        ProjectMembership membership = new ProjectMembership();
        membership.setRole(ProjectRole.MAINTAINER);
        when(membershipService.findByProjectAndEmail(13L, "maint@example.com"))
                .thenReturn(membership);

        workflowService.validateTransition(task(TaskStatus.ARCHIVED, project),
                TaskStatus.ARCHIVED, TaskStatus.TODO, null);
    }

    @Test
    void adminCanArchiveWithoutMembership() {
        auth("admin@example.com", "ROLE_ADMIN");
        workflowService.validateTransition(task(TaskStatus.DONE, project(14L)),
                TaskStatus.DONE, TaskStatus.ARCHIVED, null);
    }

    @Test
    void isTransitionAllowedReportsCorrectly() {
        assertTrue(workflowService.isTransitionAllowed(TaskStatus.TODO, TaskStatus.IN_PROGRESS));
        assertTrue(workflowService.isTransitionAllowed(TaskStatus.TODO, TaskStatus.TODO));
        assertFalse(workflowService.isTransitionAllowed(TaskStatus.BACKLOG, TaskStatus.DONE));
        assertFalse(workflowService.isTransitionAllowed(null, TaskStatus.DONE));
    }
}
