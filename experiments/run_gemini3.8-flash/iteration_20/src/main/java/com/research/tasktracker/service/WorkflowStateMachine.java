package com.research.tasktracker.service;

import com.research.tasktracker.model.TaskStatus;
import org.springframework.stereotype.Component;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class WorkflowStateMachine {

    private final Map<TaskStatus, Set<TaskStatus>> memberTransitions = new EnumMap<TaskStatus, Set<TaskStatus>>(TaskStatus.class);
    private final Map<TaskStatus, Set<TaskStatus>> adminTransitions = new EnumMap<TaskStatus, Set<TaskStatus>>(TaskStatus.class);

    public WorkflowStateMachine() {
        initTransitions();
    }

    private void initTransitions() {
        // MEMBER strict workflow transitions
        memberTransitions.put(TaskStatus.BACKLOG, EnumSet.of(TaskStatus.TODO));
        memberTransitions.put(TaskStatus.TODO, EnumSet.of(TaskStatus.IN_PROGRESS, TaskStatus.BACKLOG, TaskStatus.BLOCKED));
        memberTransitions.put(TaskStatus.IN_PROGRESS, EnumSet.of(TaskStatus.IN_REVIEW, TaskStatus.TODO, TaskStatus.BLOCKED));
        memberTransitions.put(TaskStatus.IN_REVIEW, EnumSet.of(TaskStatus.DONE, TaskStatus.IN_PROGRESS, TaskStatus.BLOCKED));
        memberTransitions.put(TaskStatus.BLOCKED, EnumSet.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.IN_REVIEW));
        memberTransitions.put(TaskStatus.DONE, EnumSet.of(TaskStatus.IN_PROGRESS, TaskStatus.TODO));
        memberTransitions.put(TaskStatus.ARCHIVED, EnumSet.noneOf(TaskStatus.class));

        // ADMIN workflow transitions (includes shortcuts, emergency unblocking/resolution, and archiving)
        adminTransitions.put(TaskStatus.BACKLOG, EnumSet.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.ARCHIVED));
        adminTransitions.put(TaskStatus.TODO, EnumSet.of(TaskStatus.IN_PROGRESS, TaskStatus.BACKLOG, TaskStatus.BLOCKED, TaskStatus.DONE, TaskStatus.ARCHIVED));
        adminTransitions.put(TaskStatus.IN_PROGRESS, EnumSet.of(TaskStatus.IN_REVIEW, TaskStatus.TODO, TaskStatus.BLOCKED, TaskStatus.DONE, TaskStatus.BACKLOG, TaskStatus.ARCHIVED));
        adminTransitions.put(TaskStatus.IN_REVIEW, EnumSet.of(TaskStatus.DONE, TaskStatus.IN_PROGRESS, TaskStatus.BLOCKED, TaskStatus.TODO, TaskStatus.ARCHIVED));
        adminTransitions.put(TaskStatus.BLOCKED, EnumSet.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.IN_REVIEW, TaskStatus.DONE, TaskStatus.BACKLOG, TaskStatus.ARCHIVED));
        adminTransitions.put(TaskStatus.DONE, EnumSet.of(TaskStatus.IN_PROGRESS, TaskStatus.TODO, TaskStatus.BACKLOG, TaskStatus.ARCHIVED));
        adminTransitions.put(TaskStatus.ARCHIVED, EnumSet.of(TaskStatus.BACKLOG, TaskStatus.TODO));
    }

    public boolean isTransitionAllowed(TaskStatus from, TaskStatus to, String role) {
        if (from == null || to == null) {
            return false;
        }
        if (from == to) {
            return false;
        }
        boolean isAdmin = role != null && ("ADMIN".equalsIgnoreCase(role) || "ROLE_ADMIN".equalsIgnoreCase(role));
        Map<TaskStatus, Set<TaskStatus>> transitionMap = isAdmin ? adminTransitions : memberTransitions;
        Set<TaskStatus> allowed = transitionMap.get(from);
        return allowed != null && allowed.contains(to);
    }

    public List<TaskStatus> getAllowedTransitions(TaskStatus from, String role) {
        if (from == null) {
            return Collections.emptyList();
        }
        boolean isAdmin = role != null && ("ADMIN".equalsIgnoreCase(role) || "ROLE_ADMIN".equalsIgnoreCase(role));
        Map<TaskStatus, Set<TaskStatus>> transitionMap = isAdmin ? adminTransitions : memberTransitions;
        Set<TaskStatus> allowed = transitionMap.get(from);
        if (allowed == null) {
            return Collections.emptyList();
        }
        return new ArrayList<TaskStatus>(allowed);
    }
}
