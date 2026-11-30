package com.research.tasktracker.service;

import com.research.tasktracker.dto.CommentResponse;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.dto.TaskStatusTransitionRequest;
import com.research.tasktracker.model.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
public class WorkflowServiceTest {

    @Autowired
    private TaskService taskService;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private CommentService commentService;

    @Autowired
    private AuthService authService;

    private Long projectId;
    private Long taskId;

    @BeforeEach
    public void setup() {
        ProjectResponse project = projectService.createProject(new ProjectRequest("Workflow Test Project", "Testing state machine"));
        this.projectId = project.getId();

        try {
            authService.register(new RegisterRequest("workflow_member", "member_wf@test.com", "password123", "MEMBER"));
        } catch (Exception ignored) {}

        try {
            authService.register(new RegisterRequest("workflow_admin", "admin_wf@test.com", "password123", "ADMIN"));
        } catch (Exception ignored) {}

        TaskRequest initialTask = new TaskRequest("Workflow Feature Task", "State transition test", TaskStatus.BACKLOG, null, "member_wf@test.com");
        TaskResponse created = taskService.createTask(projectId, initialTask);
        this.taskId = created.getId();
    }

    @Test
    @WithMockUser(username = "workflow_member", roles = {"MEMBER"})
    public void testMemberCompleteLifecycleHappyPath() {
        // 1. BACKLOG -> TODO
        TaskResponse s1 = taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.TODO));
        assertEquals(TaskStatus.TODO, s1.getStatus());

        // 2. TODO -> IN_PROGRESS
        TaskResponse s2 = taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.IN_PROGRESS));
        assertEquals(TaskStatus.IN_PROGRESS, s2.getStatus());

        // 3. IN_PROGRESS -> IN_REVIEW
        TaskResponse s3 = taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.IN_REVIEW));
        assertEquals(TaskStatus.IN_REVIEW, s3.getStatus());

        // 4. IN_REVIEW -> DONE with resolution comment
        TaskResponse s4 = taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.DONE, "All automated and manual tests passed successfully"));
        assertEquals(TaskStatus.DONE, s4.getStatus());
        assertEquals("All automated and manual tests passed successfully", s4.getResolutionComment());

        List<CommentResponse> comments = commentService.getCommentsByTaskId(taskId);
        assertEquals(1, comments.size());
        assertEquals("All automated and manual tests passed successfully", comments.get(0).getContent());
    }

    @Test
    @WithMockUser(username = "workflow_member", roles = {"MEMBER"})
    public void testMovingToBlockedRequiresResolutionComment() {
        taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.TODO));
        taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.IN_PROGRESS));

        IllegalArgumentException exNoComment = assertThrows(IllegalArgumentException.class, () -> {
            taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.BLOCKED, ""));
        });
        assertTrue(exNoComment.getMessage().contains("Resolution comment is required when moving to BLOCKED"));

        TaskResponse blocked = taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.BLOCKED, "Waiting for backend API deployment"));
        assertEquals(TaskStatus.BLOCKED, blocked.getStatus());
        assertEquals("Waiting for backend API deployment", blocked.getResolutionComment());

        // Unblock back to IN_PROGRESS
        TaskResponse resumed = taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.IN_PROGRESS));
        assertEquals(TaskStatus.IN_PROGRESS, resumed.getStatus());
        assertNull(resumed.getResolutionComment());
    }

    @Test
    @WithMockUser(username = "workflow_member", roles = {"MEMBER"})
    public void testMovingToDoneWithoutResolutionCommentThrowsException() {
        taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.TODO));
        taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.IN_PROGRESS));
        taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.IN_REVIEW));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.DONE, null));
        });
        assertTrue(ex.getMessage().contains("Resolution comment is required when moving to DONE"));
    }

    @Test
    @WithMockUser(username = "workflow_member", roles = {"MEMBER"})
    public void testMemberCannotSkipStepsDirectlyToDone() {
        taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.TODO));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.DONE, "Trying to finish early"));
        });
        assertTrue(ex.getMessage().contains("Transition from TODO to DONE is not allowed for role MEMBER"));
    }

    @Test
    @WithMockUser(username = "workflow_member", roles = {"MEMBER"})
    public void testMemberCannotArchiveTasks() {
        taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.TODO));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.ARCHIVED));
        });
        assertTrue(ex.getMessage().contains("is not allowed for role MEMBER"));
    }

    @Test
    @WithMockUser(username = "workflow_admin", roles = {"ADMIN"})
    public void testAdminCanArchiveAndRestoreTask() {
        taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.TODO));

        TaskResponse archived = taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.ARCHIVED));
        assertEquals(TaskStatus.ARCHIVED, archived.getStatus());

        TaskResponse restored = taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.BACKLOG));
        assertEquals(TaskStatus.BACKLOG, restored.getStatus());
    }

    @Test
    @WithMockUser(username = "workflow_admin", roles = {"ADMIN"})
    public void testAdminMovingToDoneRequiresResolutionCommentInStrictEndpoint() {
        taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.TODO));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.DONE, ""));
        });
        assertTrue(ex.getMessage().contains("Resolution comment is required when moving to DONE"));

        TaskResponse done = taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.DONE, "Admin verified and approved"));
        assertEquals(TaskStatus.DONE, done.getStatus());
    }

    @Test
    @WithMockUser(username = "workflow_member", roles = {"MEMBER"})
    public void testUnfinishedBlockersPreventMovingToDoneEvenWhenWorkflowAllowed() {
        TaskResponse blocker = taskService.createTask(projectId, new TaskRequest("Blocker Task", "Must finish first", TaskStatus.TODO, null, null));
        taskService.addBlocker(taskId, blocker.getId());

        taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.TODO));
        taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.IN_PROGRESS));
        taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.IN_REVIEW));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            taskService.transitionTaskStatus(taskId, new TaskStatusTransitionRequest(TaskStatus.DONE, "Everything done"));
        });
        assertTrue(ex.getMessage().contains("Cannot complete task because blocker task"));
    }
}
