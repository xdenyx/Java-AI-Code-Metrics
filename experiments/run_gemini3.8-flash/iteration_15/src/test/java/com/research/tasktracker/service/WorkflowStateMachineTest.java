package com.research.tasktracker.service;

import com.research.tasktracker.model.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class WorkflowStateMachineTest {

    private WorkflowStateMachine stateMachine;

    @BeforeEach
    public void setup() {
        stateMachine = new WorkflowStateMachine();
    }

    @Test
    public void testMemberAllowedTransitions() {
        // Backlog transitions
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.BACKLOG, TaskStatus.TODO, "MEMBER"));
        assertFalse(stateMachine.isTransitionAllowed(TaskStatus.BACKLOG, TaskStatus.IN_PROGRESS, "MEMBER"));
        assertFalse(stateMachine.isTransitionAllowed(TaskStatus.BACKLOG, TaskStatus.DONE, "MEMBER"));
        assertFalse(stateMachine.isTransitionAllowed(TaskStatus.BACKLOG, TaskStatus.ARCHIVED, "MEMBER"));

        // Todo transitions
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.TODO, TaskStatus.IN_PROGRESS, "MEMBER"));
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.TODO, TaskStatus.BACKLOG, "MEMBER"));
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.TODO, TaskStatus.BLOCKED, "MEMBER"));
        assertFalse(stateMachine.isTransitionAllowed(TaskStatus.TODO, TaskStatus.DONE, "MEMBER"));
        assertFalse(stateMachine.isTransitionAllowed(TaskStatus.TODO, TaskStatus.ARCHIVED, "MEMBER"));

        // In-progress transitions
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.IN_PROGRESS, TaskStatus.IN_REVIEW, "MEMBER"));
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.IN_PROGRESS, TaskStatus.BLOCKED, "MEMBER"));
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.IN_PROGRESS, TaskStatus.TODO, "MEMBER"));
        assertFalse(stateMachine.isTransitionAllowed(TaskStatus.IN_PROGRESS, TaskStatus.DONE, "MEMBER"));
        assertFalse(stateMachine.isTransitionAllowed(TaskStatus.IN_PROGRESS, TaskStatus.ARCHIVED, "MEMBER"));

        // In-review transitions
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.IN_REVIEW, TaskStatus.DONE, "MEMBER"));
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.IN_REVIEW, TaskStatus.IN_PROGRESS, "MEMBER"));
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.IN_REVIEW, TaskStatus.BLOCKED, "MEMBER"));
        assertFalse(stateMachine.isTransitionAllowed(TaskStatus.IN_REVIEW, TaskStatus.BACKLOG, "MEMBER"));
        assertFalse(stateMachine.isTransitionAllowed(TaskStatus.IN_REVIEW, TaskStatus.ARCHIVED, "MEMBER"));

        // Blocked transitions
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.BLOCKED, TaskStatus.TODO, "MEMBER"));
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.BLOCKED, TaskStatus.IN_PROGRESS, "MEMBER"));
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.BLOCKED, TaskStatus.IN_REVIEW, "MEMBER"));
        assertFalse(stateMachine.isTransitionAllowed(TaskStatus.BLOCKED, TaskStatus.DONE, "MEMBER"));
        assertFalse(stateMachine.isTransitionAllowed(TaskStatus.BLOCKED, TaskStatus.ARCHIVED, "MEMBER"));

        // Done transitions
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.DONE, TaskStatus.IN_PROGRESS, "MEMBER"));
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.DONE, TaskStatus.TODO, "MEMBER"));
        assertFalse(stateMachine.isTransitionAllowed(TaskStatus.DONE, TaskStatus.ARCHIVED, "MEMBER"));
        assertFalse(stateMachine.isTransitionAllowed(TaskStatus.DONE, TaskStatus.BACKLOG, "MEMBER"));

        // Archived transitions (cannot leave archived)
        assertFalse(stateMachine.isTransitionAllowed(TaskStatus.ARCHIVED, TaskStatus.BACKLOG, "MEMBER"));
        assertFalse(stateMachine.isTransitionAllowed(TaskStatus.ARCHIVED, TaskStatus.TODO, "MEMBER"));
    }

    @Test
    public void testAdminAllowedTransitions() {
        // Admin can archive from any status
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.BACKLOG, TaskStatus.ARCHIVED, "ADMIN"));
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.TODO, TaskStatus.ARCHIVED, "ADMIN"));
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.IN_PROGRESS, TaskStatus.ARCHIVED, "ADMIN"));
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.IN_REVIEW, TaskStatus.ARCHIVED, "ADMIN"));
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.BLOCKED, TaskStatus.ARCHIVED, "ADMIN"));
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.DONE, TaskStatus.ARCHIVED, "ADMIN"));

        // Admin can restore archived tasks
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.ARCHIVED, TaskStatus.BACKLOG, "ADMIN"));
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.ARCHIVED, TaskStatus.TODO, "ADMIN"));
        assertFalse(stateMachine.isTransitionAllowed(TaskStatus.ARCHIVED, TaskStatus.DONE, "ADMIN"));

        // Admin shortcuts / emergency resolutions
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.TODO, TaskStatus.DONE, "ADMIN"));
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.IN_PROGRESS, TaskStatus.DONE, "ADMIN"));
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.BLOCKED, TaskStatus.DONE, "ADMIN"));
        assertTrue(stateMachine.isTransitionAllowed(TaskStatus.BACKLOG, TaskStatus.IN_PROGRESS, "ADMIN"));
    }

    @Test
    public void testSameStatusTransitionRejected() {
        assertFalse(stateMachine.isTransitionAllowed(TaskStatus.TODO, TaskStatus.TODO, "MEMBER"));
        assertFalse(stateMachine.isTransitionAllowed(TaskStatus.TODO, TaskStatus.TODO, "ADMIN"));
        assertFalse(stateMachine.isTransitionAllowed(TaskStatus.DONE, TaskStatus.DONE, "ADMIN"));
    }

    @Test
    public void testGetAllowedTransitionsList() {
        List<TaskStatus> memberTodo = stateMachine.getAllowedTransitions(TaskStatus.TODO, "MEMBER");
        assertTrue(memberTodo.contains(TaskStatus.IN_PROGRESS));
        assertTrue(memberTodo.contains(TaskStatus.BACKLOG));
        assertTrue(memberTodo.contains(TaskStatus.BLOCKED));
        assertFalse(memberTodo.contains(TaskStatus.DONE));
        assertFalse(memberTodo.contains(TaskStatus.ARCHIVED));

        List<TaskStatus> adminTodo = stateMachine.getAllowedTransitions(TaskStatus.TODO, "ADMIN");
        assertTrue(adminTodo.contains(TaskStatus.DONE));
        assertTrue(adminTodo.contains(TaskStatus.ARCHIVED));
    }
}
