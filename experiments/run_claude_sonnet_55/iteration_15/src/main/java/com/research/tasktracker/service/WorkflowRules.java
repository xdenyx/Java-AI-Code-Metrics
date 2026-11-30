package com.research.tasktracker.service;

import com.research.tasktracker.model.TaskStatus;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Static definition of the task workflow state machine. The boolean value of each
 * transition tells whether it is restricted to admins.
 */
public final class WorkflowRules {

    private static final Map<TaskStatus, Map<TaskStatus, Boolean>> RULES =
            new EnumMap<>(TaskStatus.class);

    static {
        for (TaskStatus s : TaskStatus.values()) {
            RULES.put(s, new LinkedHashMap<TaskStatus, Boolean>());
        }
        add(TaskStatus.BACKLOG, TaskStatus.TODO, false);
        add(TaskStatus.BACKLOG, TaskStatus.ARCHIVED, true);
        add(TaskStatus.TODO, TaskStatus.IN_PROGRESS, false);
        add(TaskStatus.TODO, TaskStatus.BACKLOG, false);
        add(TaskStatus.IN_PROGRESS, TaskStatus.IN_REVIEW, false);
        add(TaskStatus.IN_PROGRESS, TaskStatus.BLOCKED, false);
        add(TaskStatus.IN_PROGRESS, TaskStatus.TODO, false);
        add(TaskStatus.IN_PROGRESS, TaskStatus.DONE, true);
        add(TaskStatus.IN_REVIEW, TaskStatus.DONE, false);
        add(TaskStatus.IN_REVIEW, TaskStatus.IN_PROGRESS, false);
        add(TaskStatus.IN_REVIEW, TaskStatus.BLOCKED, false);
        add(TaskStatus.BLOCKED, TaskStatus.IN_PROGRESS, false);
        add(TaskStatus.BLOCKED, TaskStatus.TODO, false);
        add(TaskStatus.DONE, TaskStatus.IN_PROGRESS, true);
        add(TaskStatus.DONE, TaskStatus.ARCHIVED, true);
        add(TaskStatus.ARCHIVED, TaskStatus.BACKLOG, true);
    }

    private WorkflowRules() {
    }

    private static void add(TaskStatus from, TaskStatus to, boolean adminOnly) {
        RULES.get(from).put(to, adminOnly);
    }

    public static boolean isAllowed(TaskStatus from, TaskStatus to) {
        return from != null && to != null && RULES.get(from).containsKey(to);
    }

    public static boolean isAdminOnly(TaskStatus from, TaskStatus to) {
        Boolean b = from == null ? null : RULES.get(from).get(to);
        return b != null && b;
    }

    public static boolean requiresComment(TaskStatus to) {
        return to == TaskStatus.BLOCKED || to == TaskStatus.DONE;
    }

    /**
     * Statuses that can only be reached or left through the transition endpoint.
     */
    public static boolean isWorkflowOnly(TaskStatus s) {
        return s == TaskStatus.BACKLOG || s == TaskStatus.IN_REVIEW
                || s == TaskStatus.BLOCKED || s == TaskStatus.ARCHIVED;
    }

    public static List<TaskStatus> allowedFor(TaskStatus from, boolean admin) {
        List<TaskStatus> result = new ArrayList<>();
        if (from == null) {
            return result;
        }
        for (Map.Entry<TaskStatus, Boolean> e : RULES.get(from).entrySet()) {
            if (admin || !e.getValue()) {
                result.add(e.getKey());
            }
        }
        return result;
    }
}
