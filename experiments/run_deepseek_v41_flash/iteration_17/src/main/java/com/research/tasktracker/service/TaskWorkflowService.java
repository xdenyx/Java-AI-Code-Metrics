package com.research.tasktracker.service;

import com.research.tasktracker.exception.ForbiddenOperationException;
import com.research.tasktracker.model.ProjectMembership;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

@Service
public class TaskWorkflowService {

    private static final Map<TaskStatus, Set<TaskStatus>> ALLOWED_TRANSITIONS;

    static {
        Map<TaskStatus, Set<TaskStatus>> transitions = new EnumMap<>(TaskStatus.class);
        transitions.put(TaskStatus.BACKLOG, EnumSet.of(TaskStatus.TODO, TaskStatus.ARCHIVED));
        transitions.put(TaskStatus.TODO, EnumSet.of(
                TaskStatus.IN_PROGRESS, TaskStatus.BLOCKED, TaskStatus.DONE, TaskStatus.ARCHIVED));
        transitions.put(TaskStatus.IN_PROGRESS, EnumSet.of(
                TaskStatus.TODO, TaskStatus.IN_REVIEW, TaskStatus.BLOCKED,
                TaskStatus.DONE, TaskStatus.ARCHIVED));
        transitions.put(TaskStatus.IN_REVIEW, EnumSet.of(
                TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.BLOCKED,
                TaskStatus.DONE, TaskStatus.ARCHIVED));
        transitions.put(TaskStatus.BLOCKED, EnumSet.of(
                TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.DONE, TaskStatus.ARCHIVED));
        transitions.put(TaskStatus.DONE, EnumSet.of(TaskStatus.IN_PROGRESS, TaskStatus.ARCHIVED));
        transitions.put(TaskStatus.ARCHIVED, EnumSet.of(TaskStatus.TODO));
        ALLOWED_TRANSITIONS = Collections.unmodifiableMap(transitions);
    }

    private static final Set<TaskStatus> DONE_COMMENT_SOURCES = EnumSet.of(
            TaskStatus.IN_PROGRESS, TaskStatus.IN_REVIEW, TaskStatus.BLOCKED);

    private final MembershipService membershipService;

    public TaskWorkflowService(MembershipService membershipService) {
        this.membershipService = membershipService;
    }

    public boolean isTransitionAllowed(TaskStatus from, TaskStatus to) {
        if (from == null || to == null) {
            return false;
        }
        if (from == to) {
            return true;
        }
        Set<TaskStatus> allowed = ALLOWED_TRANSITIONS.get(from);
        return allowed != null && allowed.contains(to);
    }

    public void validateTransition(Task task, TaskStatus from, TaskStatus to, String resolutionComment) {
        if (task == null) {
            throw new IllegalArgumentException("Task must not be null");
        }
        if (to == null) {
            throw new IllegalArgumentException("Target status must not be null");
        }
        TaskStatus source = from == null ? TaskStatus.TODO : from;
        if (source == to) {
            return;
        }
        Set<TaskStatus> allowed = ALLOWED_TRANSITIONS.get(source);
        if (allowed == null || !allowed.contains(to)) {
            throw new IllegalArgumentException(
                    "Invalid status transition from " + source + " to " + to);
        }
        boolean needsComment = (to == TaskStatus.BLOCKED)
                || (to == TaskStatus.DONE && DONE_COMMENT_SOURCES.contains(source));
        if (needsComment && (resolutionComment == null || resolutionComment.trim().isEmpty())) {
            throw new IllegalArgumentException(
                    "A resolution comment is required when transitioning from " + source + " to " + to);
        }
        if (to == TaskStatus.ARCHIVED || source == TaskStatus.ARCHIVED) {
            if (!canManageArchive(task)) {
                throw new ForbiddenOperationException(
                        "Only project owners, maintainers, or administrators may archive or restore tasks");
            }
        }
    }

    private boolean canManageArchive(Task task) {
        if (isAdmin()) {
            return true;
        }
        if (task == null || task.getProject() == null || task.getProject().getId() == null) {
            return false;
        }
        String user = currentUser();
        if (user == null) {
            return false;
        }
        ProjectMembership membership =
                membershipService.findByProjectAndEmail(task.getProject().getId(), user);
        if (membership == null) {
            return false;
        }
        ProjectRole role = membership.getRole();
        return role == ProjectRole.OWNER || role == ProjectRole.MAINTAINER;
    }

    private String currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        String name = authentication.getName();
        if (name == null || name.trim().isEmpty() || "anonymousUser".equals(name)) {
            return null;
        }
        return name;
    }

    private boolean isAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return false;
        }
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            if ("ROLE_ADMIN".equals(authority.getAuthority())) {
                return true;
            }
        }
        return false;
    }
}
