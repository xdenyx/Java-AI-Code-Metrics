package com.research.tasktracker.service;

import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.dto.TransitionRequest;
import com.research.tasktracker.dto.TransitionResponse;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskDependency;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.TaskStatusTransition;
import com.research.tasktracker.repository.TaskDependencyRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.TaskStatusTransitionRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class WorkflowService {

    private final TaskRepository tasks;
    private final TaskDependencyRepository dependencies;
    private final TaskStatusTransitionRepository transitions;
    private final AuditService auditService;
    private final TaskService taskService;

    public WorkflowService(TaskRepository tasks, TaskDependencyRepository dependencies,
                           TaskStatusTransitionRepository transitions, AuditService auditService,
                           TaskService taskService) {
        this.tasks = tasks;
        this.dependencies = dependencies;
        this.transitions = transitions;
        this.auditService = auditService;
        this.taskService = taskService;
    }

    /**
     * Checks, without changing anything, whether the transition is permitted for the current user.
     */
    public void validate(Task task, TransitionRequest request) {
        TaskStatus to = request == null ? null : request.getStatus();
        if (to == null) {
            throw new InvalidRequestException("status is required");
        }
        TaskStatus from = task.getStatus();
        if (from == to) {
            throw new InvalidRequestException("Task is already in status " + to);
        }
        if (!WorkflowRules.isAllowed(from, to)) {
            throw new InvalidRequestException("Transition " + from + " -> " + to + " is not allowed");
        }
        if (WorkflowRules.isAdminOnly(from, to) && !isAdmin()) {
            throw new ForbiddenOperationException("Only an admin can move a task from " + from
                    + " to " + to);
        }
        String comment = cleanComment(request);
        if (WorkflowRules.requiresComment(to) && comment == null) {
            throw new InvalidRequestException("A resolution comment is required when moving to " + to);
        }
        if (to == TaskStatus.DONE) {
            ensureBlockersDone(task);
        }
    }

    private String cleanComment(TransitionRequest request) {
        String comment = request.getComment() == null ? null : request.getComment().trim();
        if (comment != null && comment.isEmpty()) {
            comment = null;
        }
        return comment;
    }

    @Transactional
    public TaskResponse transition(Long taskId, TransitionRequest request) {
        Task task = getTask(taskId);
        validate(task, request);
        TaskStatus to = request.getStatus();
        TaskStatus from = task.getStatus();
        String comment = cleanComment(request);
        task.setStatus(to);
        tasks.save(task);
        TaskStatusTransition t = new TaskStatusTransition();
        t.setTask(task);
        t.setFromStatus(from);
        t.setToStatus(to);
        t.setActor(auditService.currentPrincipal());
        t.setComment(comment);
        t.setCreatedAt(LocalDateTime.now());
        transitions.save(t);
        auditService.record("Task", taskId, "TRANSITION", from + "->" + to);
        return taskService.findById(taskId);
    }

    @Transactional(readOnly = true)
    public List<TransitionResponse> history(Long taskId) {
        getTask(taskId);
        List<TransitionResponse> result = new ArrayList<>();
        for (TaskStatusTransition t : transitions.findByTaskIdOrderByIdAsc(taskId)) {
            TransitionResponse r = new TransitionResponse();
            r.setId(t.getId());
            r.setTaskId(taskId);
            r.setFromStatus(t.getFromStatus());
            r.setToStatus(t.getToStatus());
            r.setActor(t.getActor());
            r.setComment(t.getComment());
            r.setCreatedAt(t.getCreatedAt());
            result.add(r);
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<TaskStatus> allowed(Long taskId) {
        Task task = getTask(taskId);
        return WorkflowRules.allowedFor(task.getStatus(), isAdmin());
    }

    private void ensureBlockersDone(Task task) {
        List<Long> open = new ArrayList<>();
        List<TaskDependency> deps = dependencies.findByTaskId(task.getId());
        if (deps != null) {
            for (TaskDependency d : deps) {
                Task blocker = tasks.findById(d.getBlockerId()).orElse(null);
                if (blocker != null && blocker.getStatus() != TaskStatus.DONE
                        && blocker.getStatus() != TaskStatus.ARCHIVED) {
                    open.add(blocker.getId());
                }
            }
        }
        if (!open.isEmpty()) {
            throw new InvalidRequestException("Task is blocked by unfinished tasks: " + open);
        }
    }

    private boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return false;
        }
        for (GrantedAuthority a : auth.getAuthorities()) {
            if ("ROLE_ADMIN".equals(a.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    private Task getTask(Long id) {
        return tasks.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id " + id));
    }
}
