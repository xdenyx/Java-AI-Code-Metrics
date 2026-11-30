package com.research.tasktracker;

import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.service.WorkflowRules;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkflowRulesTest {

    @Test
    void happyPathTransitionsAreAllowed() {
        assertTrue(WorkflowRules.isAllowed(TaskStatus.BACKLOG, TaskStatus.TODO));
        assertTrue(WorkflowRules.isAllowed(TaskStatus.TODO, TaskStatus.IN_PROGRESS));
        assertTrue(WorkflowRules.isAllowed(TaskStatus.IN_PROGRESS, TaskStatus.IN_REVIEW));
        assertTrue(WorkflowRules.isAllowed(TaskStatus.IN_REVIEW, TaskStatus.DONE));
        assertTrue(WorkflowRules.isAllowed(TaskStatus.DONE, TaskStatus.ARCHIVED));
    }

    @Test
    void skippingStepsIsNotAllowed() {
        assertFalse(WorkflowRules.isAllowed(TaskStatus.TODO, TaskStatus.DONE));
        assertFalse(WorkflowRules.isAllowed(TaskStatus.BACKLOG, TaskStatus.IN_PROGRESS));
        assertFalse(WorkflowRules.isAllowed(TaskStatus.TODO, TaskStatus.ARCHIVED));
        assertFalse(WorkflowRules.isAllowed(TaskStatus.BLOCKED, TaskStatus.DONE));
        assertFalse(WorkflowRules.isAllowed(TaskStatus.ARCHIVED, TaskStatus.DONE));
        assertFalse(WorkflowRules.isAllowed(TaskStatus.TODO, TaskStatus.TODO));
        assertFalse(WorkflowRules.isAllowed(null, TaskStatus.TODO));
    }

    @Test
    void adminOnlyTransitions() {
        assertTrue(WorkflowRules.isAdminOnly(TaskStatus.IN_PROGRESS, TaskStatus.DONE));
        assertTrue(WorkflowRules.isAdminOnly(TaskStatus.DONE, TaskStatus.ARCHIVED));
        assertTrue(WorkflowRules.isAdminOnly(TaskStatus.DONE, TaskStatus.IN_PROGRESS));
        assertTrue(WorkflowRules.isAdminOnly(TaskStatus.ARCHIVED, TaskStatus.BACKLOG));
        assertFalse(WorkflowRules.isAdminOnly(TaskStatus.IN_REVIEW, TaskStatus.DONE));
        assertFalse(WorkflowRules.isAdminOnly(TaskStatus.TODO, TaskStatus.IN_PROGRESS));
    }

    @Test
    void commentRequiredForBlockedAndDoneOnly() {
        assertTrue(WorkflowRules.requiresComment(TaskStatus.BLOCKED));
        assertTrue(WorkflowRules.requiresComment(TaskStatus.DONE));
        assertFalse(WorkflowRules.requiresComment(TaskStatus.IN_REVIEW));
        assertFalse(WorkflowRules.requiresComment(TaskStatus.TODO));
    }

    @Test
    void allowedForDependsOnRole() {
        assertEquals(Arrays.asList(TaskStatus.IN_REVIEW, TaskStatus.BLOCKED, TaskStatus.TODO),
                WorkflowRules.allowedFor(TaskStatus.IN_PROGRESS, false));
        assertEquals(Arrays.asList(TaskStatus.IN_REVIEW, TaskStatus.BLOCKED, TaskStatus.TODO,
                TaskStatus.DONE), WorkflowRules.allowedFor(TaskStatus.IN_PROGRESS, true));
        assertTrue(WorkflowRules.allowedFor(TaskStatus.ARCHIVED, false).isEmpty());
    }

    @Test
    void workflowOnlyStatuses() {
        assertTrue(WorkflowRules.isWorkflowOnly(TaskStatus.BLOCKED));
        assertTrue(WorkflowRules.isWorkflowOnly(TaskStatus.ARCHIVED));
        assertFalse(WorkflowRules.isWorkflowOnly(TaskStatus.TODO));
        assertFalse(WorkflowRules.isWorkflowOnly(TaskStatus.DONE));
    }
}
