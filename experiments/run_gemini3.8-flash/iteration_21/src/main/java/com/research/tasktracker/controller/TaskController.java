package com.research.tasktracker.controller;

import com.research.tasktracker.dto.AssignTaskRequest;
import com.research.tasktracker.dto.ChecklistItemRequest;
import com.research.tasktracker.dto.ShiftDeadlineRequest;
import com.research.tasktracker.dto.TaskBlockerRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.dto.TaskStatusTransitionRequest;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.service.RateLimiterService;
import com.research.tasktracker.service.TaskService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@RestController
public class TaskController {

    private final TaskService taskService;
    private final RateLimiterService rateLimiterService;

    public TaskController(TaskService taskService, RateLimiterService rateLimiterService) {
        this.taskService = taskService;
        this.rateLimiterService = rateLimiterService;
    }

    @PostMapping({"/api/projects/{projectId}/tasks", "/api/projectsText/{projectId}/tasks"})
    public ResponseEntity<TaskResponse> createTask(
            @PathVariable("projectId") Long projectId,
            @Valid @RequestBody TaskRequest request) {
        rateLimiterService.checkTaskCreationLimit(getCurrentPrincipal());
        TaskResponse created = taskService.createTask(projectId, request);
        return new ResponseEntity<TaskResponse>(created, HttpStatus.CREATED);
    }

    @GetMapping("/api/projects/{projectId}/tasks")
    public ResponseEntity<?> getTasksByProjectId(
            @PathVariable("projectId") Long projectId,
            @RequestParam(value = "status", required = false) TaskStatus status,
            @RequestParam(value = "priority", required = false) TaskPriority priority,
            @RequestParam(value = "dueDateFrom", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateFrom,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "dueDateTo", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateTo,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "query", required = false) String query,
            @RequestParam(value = "assigneeEmail", required = false) String assigneeEmail,
            @RequestParam(value = "overdue", required = false) Boolean overdue,
            @RequestParam(value = "labelIds", required = false) List<Long> labelIds,
            @RequestParam(value = "labels", required = false) List<String> labels,
            @RequestParam(value = "labelNames", required = false) List<String> labelNames,
            @RequestParam(value = "labelMode", required = false, defaultValue = "OR") String labelMode,
            @RequestParam(value = "matchMode", required = false) String matchMode,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size,
            Pageable pageable) {

        LocalDate effectiveFrom = dueDateFrom != null ? dueDateFrom : startDate;
        LocalDate effectiveTo = dueDateTo != null ? dueDateTo : endDate;
        String effectiveKeyword = keyword != null ? keyword : (search != null ? search : query);
        String effectiveMode = matchMode != null && !matchMode.trim().isEmpty() ? matchMode : labelMode;

        List<String> effectiveNames = new ArrayList<String>();
        if (labels != null) {
            effectiveNames.addAll(labels);
        }
        if (labelNames != null) {
            effectiveNames.addAll(labelNames);
        }

        if (page != null || size != null) {
            Page<TaskResponse> taskPage = taskService.searchTasks(
                    projectId, status, priority, effectiveFrom, effectiveTo, effectiveKeyword, assigneeEmail, overdue, labelIds, effectiveNames, effectiveMode, pageable);
            return ResponseEntity.ok(taskPage);
        }

        boolean hasLabelFilter = (labelIds != null && !labelIds.isEmpty()) || !effectiveNames.isEmpty();
        if (status != null || priority != null || effectiveFrom != null || effectiveTo != null || effectiveKeyword != null || overdue != null || hasLabelFilter) {
            List<TaskResponse> tasks = taskService.getTasksByProjectId(
                    projectId, status, priority, effectiveFrom, effectiveTo, effectiveKeyword, overdue, labelIds, effectiveNames, effectiveMode);
            return ResponseEntity.ok(tasks);
        }

        List<TaskResponse> tasks = taskService.getTasksByProjectId(projectId);
        return ResponseEntity.ok(tasks);
    }

    @GetMapping({"/api/projects/{projectId}/tasks/search", "/api/projects/{projectId}/tasks/page"})
    public ResponseEntity<Page<TaskResponse>> searchTasksByProject(
            @PathVariable("projectId") Long projectId,
            @RequestParam(value = "status", required = false) TaskStatus status,
            @RequestParam(value = "priority", required = false) TaskPriority priority,
            @RequestParam(value = "dueDateFrom", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateFrom,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "dueDateTo", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateTo,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "query", required = false) String query,
            @RequestParam(value = "assigneeEmail", required = false) String assigneeEmail,
            @RequestParam(value = "overdue", required = false) Boolean overdue,
            @RequestParam(value = "labelIds", required = false) List<Long> labelIds,
            @RequestParam(value = "labels", required = false) List<String> labels,
            @RequestParam(value = "labelNames", required = false) List<String> labelNames,
            @RequestParam(value = "labelMode", required = false, defaultValue = "OR") String labelMode,
            @RequestParam(value = "matchMode", required = false) String matchMode,
            Pageable pageable) {

        LocalDate effectiveFrom = dueDateFrom != null ? dueDateFrom : startDate;
        LocalDate effectiveTo = dueDateTo != null ? dueDateTo : endDate;
        String effectiveKeyword = keyword != null ? keyword : (search != null ? search : query);
        String effectiveMode = matchMode != null && !matchMode.trim().isEmpty() ? matchMode : labelMode;

        List<String> effectiveNames = new ArrayList<String>();
        if (labels != null) {
            effectiveNames.addAll(labels);
        }
        if (labelNames != null) {
            effectiveNames.addAll(labelNames);
        }

        Page<TaskResponse> taskPage = taskService.searchTasks(
                projectId, status, priority, effectiveFrom, effectiveTo, effectiveKeyword, assigneeEmail, overdue, labelIds, effectiveNames, effectiveMode, pageable);
        return ResponseEntity.ok(taskPage);
    }

    @GetMapping({"/api/tasks", "/api/tasks/search"})
    public ResponseEntity<Page<TaskResponse>> searchTasks(
            @RequestParam(value = "projectId", required = false) Long projectId,
            @RequestParam(value = "status", required = false) TaskStatus status,
            @RequestParam(value = "priority", required = false) TaskPriority priority,
            @RequestParam(value = "dueDateFrom", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateFrom,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "dueDateTo", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateTo,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "query", required = false) String query,
            @RequestParam(value = "assigneeEmail", required = false) String assigneeEmail,
            @RequestParam(value = "overdue", required = false) Boolean overdue,
            @RequestParam(value = "labelIds", required = false) List<Long> labelIds,
            @RequestParam(value = "labels", required = false) List<String> labels,
            @RequestParam(value = "labelNames", required = false) List<String> labelNames,
            @RequestParam(value = "labelMode", required = false, defaultValue = "OR") String labelMode,
            @RequestParam(value = "matchMode", required = false) String matchMode,
            Pageable pageable) {

        LocalDate effectiveFrom = dueDateFrom != null ? dueDateFrom : startDate;
        LocalDate effectiveTo = dueDateTo != null ? dueDateTo : endDate;
        String effectiveKeyword = keyword != null ? keyword : (search != null ? search : query);
        String effectiveMode = matchMode != null && !matchMode.trim().isEmpty() ? matchMode : labelMode;

        List<String> effectiveNames = new ArrayList<String>();
        if (labels != null) {
            effectiveNames.addAll(labels);
        }
        if (labelNames != null) {
            effectiveNames.addAll(labelNames);
        }

        Page<TaskResponse> taskPage = taskService.searchTasks(
                projectId, status, priority, effectiveFrom, effectiveTo, effectiveKeyword, assigneeEmail, overdue, labelIds, effectiveNames, effectiveMode, pageable);
        return ResponseEntity.ok(taskPage);
    }

    @GetMapping("/api/tasks/overdue")
    public ResponseEntity<List<TaskResponse>> getOverdueTasks() {
        List<TaskResponse> overdueTasks = taskService.getOverdueTasks();
        return ResponseEntity.ok(overdueTasks);
    }

    @GetMapping("/api/projects/{projectId}/tasks/overdue")
    public ResponseEntity<List<TaskResponse>> getOverdueTasksByProject(@PathVariable("projectId") Long projectId) {
        List<TaskResponse> overdueTasks = taskService.getOverdueTasksByProjectId(projectId);
        return ResponseEntity.ok(overdueTasks);
    }

    @GetMapping("/api/tasks/{taskId}")
    public ResponseEntity<TaskResponse> getTaskById(@PathVariable("taskId") Long taskId) {
        TaskResponse task = taskService.getTaskById(taskId);
        return ResponseEntity.ok(task);
    }

    @PutMapping("/api/tasks/{taskId}")
    public ResponseEntity<TaskResponse> updateTask(
            @PathVariable("taskId") Long taskId,
            @Valid @RequestBody TaskRequest request) {
        TaskResponse updated = taskService.updateTask(taskId, request);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/api/tasks/{taskId}")
    public ResponseEntity<Void> deleteTask(@PathVariable("taskId") Long taskId) {
        taskService.deleteTask(taskId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/api/tasks/{taskId}/assign")
    public ResponseEntity<TaskResponse> assignTaskPatch(
            @PathVariable("taskId") Long taskId,
            @Valid @RequestBody AssignTaskRequest request) {
        TaskResponse updated = taskService.assignTask(taskId, request);
        return ResponseEntity.ok(updated);
    }

    @PutMapping("/api/tasks/{taskId}/assign")
    public ResponseEntity<TaskResponse> assignTaskPut(
            @PathVariable("taskId") Long taskId,
            @Valid @RequestBody AssignTaskRequest request) {
        TaskResponse updated = taskService.assignTask(taskId, request);
        return ResponseEntity.ok(updated);
    }

    @PatchMapping("/api/tasks/{taskId}/deadline")
    public ResponseEntity<TaskResponse> shiftDeadlinePatch(
            @PathVariable("taskId") Long taskId,
            @Valid @RequestBody ShiftDeadlineRequest request) {
        TaskResponse updated = taskService.shiftDeadline(taskId, request.getDueDate());
        return ResponseEntity.ok(updated);
    }

    @PutMapping("/api/tasks/{taskId}/deadline")
    public ResponseEntity<TaskResponse> shiftDeadlinePut(
            @PathVariable("taskId") Long taskId,
            @Valid @RequestBody ShiftDeadlineRequest request) {
        TaskResponse updated = taskService.shiftDeadline(taskId, request.getDueDate());
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/api/tasks/{taskId}/subtasks")
    public ResponseEntity<TaskResponse> createSubtask(
            @PathVariable("taskId") Long taskId,
            @Valid @RequestBody TaskRequest request) {
        rateLimiterService.checkTaskCreationLimit(getCurrentPrincipal());
        TaskResponse created = taskService.createSubtask(taskId, request);
        return new ResponseEntity<TaskResponse>(created, HttpStatus.CREATED);
    }

    @GetMapping("/api/tasks/{taskId}/subtasks")
    public ResponseEntity<List<TaskResponse>> getSubtasks(@PathVariable("taskId") Long taskId) {
        List<TaskResponse> subtasks = taskService.getSubtasks(taskId);
        return ResponseEntity.ok(subtasks);
    }

    @PostMapping({"/api/tasks/{taskId}/blockers/{blockerTaskId}", "/api/tasks/{taskId}/dependencies/{blockerTaskId}"})
    public ResponseEntity<TaskResponse> addBlocker(
            @PathVariable("taskId") Long taskId,
            @PathVariable("blockerTaskId") Long blockerTaskId) {
        TaskResponse updated = taskService.addBlocker(taskId, blockerTaskId);
        return ResponseEntity.ok(updated);
    }

    @PutMapping({"/api/tasks/{taskId}/blockers/{blockerTaskId}", "/api/tasks/{taskId}/dependencies/{blockerTaskId}"})
    public ResponseEntity<TaskResponse> addBlockerPut(
            @PathVariable("taskId") Long taskId,
            @PathVariable("blockerTaskId") Long blockerTaskId) {
        TaskResponse updated = taskService.addBlocker(taskId, blockerTaskId);
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/api/tasks/{taskId}/blockers")
    public ResponseEntity<TaskResponse> addBlockerWithBody(
            @PathVariable("taskId") Long taskId,
            @RequestBody TaskBlockerRequest request) {
        Long blockerId = request.getBlockerTaskId() != null ? request.getBlockerTaskId() : request.getDependencyTaskId();
        if (blockerId == null) {
            throw new IllegalArgumentException("Blocker task ID is required");
        }
        TaskResponse updated = taskService.addBlocker(taskId, blockerId);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping({"/api/tasks/{taskId}/blockers/{blockerTaskId}", "/api/tasks/{taskId}/dependencies/{blockerTaskId}"})
    public ResponseEntity<Void> removeBlocker(
            @PathVariable("taskId") Long taskId,
            @PathVariable("blockerTaskId") Long blockerTaskId) {
        taskService.removeBlocker(taskId, blockerTaskId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping({"/api/tasks/{taskId}/blockers", "/api/tasks/{taskId}/dependencies"})
    public ResponseEntity<List<TaskResponse>> getBlockers(@PathVariable("taskId") Long taskId) {
        List<TaskResponse> blockers = taskService.getBlockers(taskId);
        return ResponseEntity.ok(blockers);
    }

    @GetMapping({"/api/tasks/{taskId}/blocked", "/api/tasks/{taskId}/blocked-tasks", "/api/tasks/{taskId}/dependents"})
    public ResponseEntity<List<TaskResponse>> getBlockedTasks(@PathVariable("taskId") Long taskId) {
        List<TaskResponse> blocked = taskService.getBlockedTasks(taskId);
        return ResponseEntity.ok(blocked);
    }

    @PostMapping({"/api/tasks/{taskId}/transition", "/api/tasks/{taskId}/transitions", "/api/tasks/{taskId}/status"})
    public ResponseEntity<TaskResponse> transitionTaskStatusPost(
            @PathVariable("taskId") Long taskId,
            @RequestParam(value = "status", required = false) TaskStatus queryStatus,
            @RequestParam(value = "toStatus", required = false) TaskStatus queryToStatus,
            @RequestParam(value = "comment", required = false) String queryComment,
            @RequestParam(value = "resolutionComment", required = false) String queryResolutionComment,
            @RequestBody(required = false) TaskStatusTransitionRequest request) {
        TaskStatusTransitionRequest effectiveRequest = request != null ? request : new TaskStatusTransitionRequest();
        if (effectiveRequest.getStatus() == null) {
            effectiveRequest.setStatus(queryStatus != null ? queryStatus : queryToStatus);
        }
        if (effectiveRequest.getResolutionComment() == null) {
            effectiveRequest.setResolutionComment(queryResolutionComment != null ? queryResolutionComment : queryComment);
        }
        TaskResponse response = taskService.transitionTaskStatus(taskId, effectiveRequest);
        return ResponseEntity.ok(response);
    }

    @PutMapping({"/api/tasks/{taskId}/transition", "/api/tasks/{taskId}/transitions", "/api/tasks/{taskId}/status"})
    public ResponseEntity<TaskResponse> transitionTaskStatusPut(
            @PathVariable("taskId") Long taskId,
            @RequestParam(value = "status", required = false) TaskStatus queryStatus,
            @RequestParam(value = "toStatus", required = false) TaskStatus queryToStatus,
            @RequestParam(value = "comment", required = false) String queryComment,
            @RequestParam(value = "resolutionComment", required = false) String queryResolutionComment,
            @RequestBody(required = false) TaskStatusTransitionRequest request) {
        TaskStatusTransitionRequest effectiveRequest = request != null ? request : new TaskStatusTransitionRequest();
        if (effectiveRequest.getStatus() == null) {
            effectiveRequest.setStatus(queryStatus != null ? queryStatus : queryToStatus);
        }
        if (effectiveRequest.getResolutionComment() == null) {
            effectiveRequest.setResolutionComment(queryResolutionComment != null ? queryResolutionComment : queryComment);
        }
        TaskResponse response = taskService.transitionTaskStatus(taskId, effectiveRequest);
        return ResponseEntity.ok(response);
    }

    @PatchMapping({"/api/tasks/{taskId}/transition", "/api/tasks/{taskId}/transitions", "/api/tasks/{taskId}/status"})
    public ResponseEntity<TaskResponse> transitionTaskStatusPatch(
            @PathVariable("taskId") Long taskId,
            @RequestParam(value = "status", required = false) TaskStatus queryStatus,
            @RequestParam(value = "toStatus", required = false) TaskStatus queryToStatus,
            @RequestParam(value = "comment", required = false) String queryComment,
            @RequestParam(value = "resolutionComment", required = false) String queryResolutionComment,
            @RequestBody(required = false) TaskStatusTransitionRequest request) {
        TaskStatusTransitionRequest effectiveRequest = request != null ? request : new TaskStatusTransitionRequest();
        if (effectiveRequest.getStatus() == null) {
            effectiveRequest.setStatus(queryStatus != null ? queryStatus : queryToStatus);
        }
        if (effectiveRequest.getResolutionComment() == null) {
            effectiveRequest.setResolutionComment(queryResolutionComment != null ? queryResolutionComment : queryComment);
        }
        TaskResponse response = taskService.transitionTaskStatus(taskId, effectiveRequest);
        return ResponseEntity.ok(response);
    }

    @GetMapping({"/api/tasks/{taskId}/allowed-transitions", "/api/tasks/{taskId}/transitions"})
    public ResponseEntity<List<TaskStatus>> getAllowedTransitions(
            @PathVariable("taskId") Long taskId) {
        List<TaskStatus> transitions = taskService.getAllowedTransitions(taskId);
        return ResponseEntity.ok(transitions);
    }

    @PatchMapping({"/api/tasks/{taskId}/checklist/{itemId}/toggle", "/api/tasks/{taskId}/checklist/{itemId}"})
    public ResponseEntity<TaskResponse> toggleChecklistItem(
            @PathVariable("taskId") Long taskId,
            @PathVariable("itemId") Long itemId,
            @RequestParam(value = "completed", required = false) Boolean completed) {
        TaskResponse response = taskService.toggleChecklistItem(taskId, itemId, completed);
        return ResponseEntity.ok(response);
    }

    @PutMapping({"/api/tasks/{taskId}/checklist/{itemId}/toggle", "/api/tasks/{taskId}/checklist/{itemId}"})
    public ResponseEntity<TaskResponse> toggleChecklistItemPut(
            @PathVariable("taskId") Long taskId,
            @PathVariable("itemId") Long itemId,
            @RequestParam(value = "completed", required = false) Boolean completed) {
        TaskResponse response = taskService.toggleChecklistItem(taskId, itemId, completed);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/api/tasks/{taskId}/checklist")
    public ResponseEntity<TaskResponse> addChecklistItem(
            @PathVariable("taskId") Long taskId,
            @Valid @RequestBody ChecklistItemRequest request) {
        TaskResponse response = taskService.addChecklistItem(taskId, request.getItem());
        return ResponseEntity.ok(response);
    }

    private String getCurrentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getName();
        }
        return "anonymous";
    }
}
