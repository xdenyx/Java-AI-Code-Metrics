package com.research.tasktracker.service;

import com.research.tasktracker.exception.InvalidWorkflowTransitionException;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.TaskStatus;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

@Component
public class WorkflowStateMachine {

    public static final int MAX_RESOLUTION_COMMENT_LENGTH = 1000;

    private static final Map<TaskStatus, Map<TaskStatus, Set<Role>>> ALLOWED_TRANSITIONS;

    static {
        Map<TaskStatus, Map<TaskStatus, Set<Role>>> matrix = new EnumMap<>(TaskStatus.class);
        Set<Role> bothRoles = EnumSet.of(Role.ADMIN, Role.MEMBER);
        Set<Role> adminOnly = EnumSet.of(Role.ADMIN);

        Map<TaskStatus, Set<Role>> fromBacklog = new EnumMap<>(TaskStatus.class);
        fromBacklog.put(TaskStatus.TODO, bothRoles);
        fromBacklog.put(TaskStatus.ARCHIVED, adminOnly);
        matrix.put(TaskStatus.BACKLOG, Collections.unmodifiableMap(fromBacklog));

        Map<TaskStatus, Set<Role>> fromTodo = new EnumMap<>(TaskStatus.class);
        fromTodo.put(TaskStatus.BACKLOG, bothRoles);
        fromTodo.put(TaskStatus.IN_PROGRESS, bothRoles);
        fromTodo.put(TaskStatus.BLOCKED, bothRoles);
        fromTodo.put(TaskStatus.DONE, bothRoles);
        matrix.put(TaskStatus.TODO, Collections.unmodifiableMap(fromTodo));

        Map<TaskStatus, Set<Role>> fromInProgress = new EnumMap<>(TaskStatus.class);
        fromInProgress.put(TaskStatus.TODO, bothRoles);
        fromInProgress.put(TaskStatus.IN_REVIEW, bothRoles);
        fromInProgress.put(TaskStatus.BLOCKED, bothRoles);
        fromInProgress.put(TaskStatus.DONE, bothRoles);
        matrix.put(TaskStatus.IN_PROGRESS, Collections.unmodifiableMap(fromInProgress));

        Map<TaskStatus, Set<Role>> fromInReview = new EnumMap<>(TaskStatus.class);
        fromInReview.put(TaskStatus.IN_PROGRESS, bothRoles);
        fromInReview.put(TaskStatus.BLOCKED, bothRoles);
        fromInReview.put(TaskStatus.DONE, bothRoles);
        matrix.put(TaskStatus.IN_REVIEW, Collections.unmodifiableMap(fromInReview));

        Map<TaskStatus, Set<Role>> fromBlocked = new EnumMap<>(TaskStatus.class);
        fromBlocked.put(TaskStatus.TODO, bothRoles);
        fromBlocked.put(TaskStatus.IN_PROGRESS, bothRoles);
        matrix.put(TaskStatus.BLOCKED, Collections.unmodifiableMap(fromBlocked));

        Map<TaskStatus, Set<Role>> fromDone = new EnumMap<>(TaskStatus.class);
        fromDone.put(TaskStatus.TODO, adminOnly);
        fromDone.put(TaskStatus.IN_PROGRESS, adminOnly);
        fromDone.put(TaskStatus.ARCHIVED, adminOnly);
        matrix.put(TaskStatus.DONE, Collections.unmodifiableMap(fromDone));

        Map<TaskStatus, Set<Role>> fromArchived = new EnumMap<>(TaskStatus.class);
        fromArchived.put(TaskStatus.BACKLOG, adminOnly);
        fromArchived.put(TaskStatus.TODO, adminOnly);
        matrix.put(TaskStatus.ARCHIVED, Collections.unmodifiableMap(fromArchived));

        ALLOWED_TRANSITIONS = Collections.unmodifiableMap(matrix);
    }

    public boolean isValidTransition(TaskStatus from, TaskStatus to) {
        if (from == null || to == null || from == to) {
            return false;
        }
        Map<TaskStatus, Set<Role>> targets = ALLOWED_TRANSITIONS.get(from);
        return targets != null && targets.containsKey(to);
    }

    public boolean isTransitionAllowed(TaskStatus from, TaskStatus to, Role role) {
        if (!isValidTransition(from, to)) {
            return false;
        }
        Role effectiveRole = role != null ? role : Role.MEMBER;
        Set<Role> allowedRoles = ALLOWED_TRANSITIONS.get(from).get(to);
        return allowedRoles != null && allowedRoles.contains(effectiveRole);
    }

    public boolean requiresResolutionComment(TaskStatus targetStatus) {
        return targetStatus == TaskStatus.BLOCKED;
    }

    public void validateTransition(TaskStatus from, TaskStatus to, Role role, String resolutionComment) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("Source and target task status are required");
        }
        if (from == to) {
            throw new InvalidWorkflowTransitionException("Task is already in status " + to);
        }
        Map<TaskStatus, Set<Role>> targets = ALLOWED_TRANSITIONS.get(from);
        if (targets == null || !targets.containsKey(to)) {
            throw new InvalidWorkflowTransitionException(
                    "Transition from " + from + " to " + to + " is not allowed"
            );
        }
        Role effectiveRole = role != null ? role : Role.MEMBER;
        Set<Role> allowedRoles = targets.get(to);
        if (allowedRoles == null || !allowedRoles.contains(effectiveRole)) {
            throw new AccessDeniedException(
                    "Role " + effectiveRole + " is not allowed to transition task from " + from + " to " + to
            );
        }
        if (requiresResolutionComment(to)) {
            if (resolutionComment == null || resolutionComment.trim().isEmpty()) {
                throw new InvalidWorkflowTransitionException(
                        "Resolution comment is required when moving task to " + to
                );
            }
        }
        if (resolutionComment != null && resolutionComment.trim().length() > MAX_RESOLUTION_COMMENT_LENGTH) {
            throw new IllegalArgumentException(
                    "Resolution comment must not exceed " + MAX_RESOLUTION_COMMENT_LENGTH + " characters"
            );
        }
    }

    public List<TaskStatus> getAllowedTransitions(TaskStatus from, Role role) {
        if (from == null) {
            return Collections.emptyList();
        }
        Role effectiveRole = role != null ? role : Role.MEMBER;
        List<TaskStatus> allowed = new ArrayList<>();
        for (TaskStatus candidate : TaskStatus.values()) {
            if (isTransitionAllowed(from, candidate, effectiveRole)) {
                allowed.add(candidate);
            }
        }
        return allowed;
    }
}
