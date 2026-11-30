package com.research.tasktracker.controller;

import com.research.tasktracker.dto.AssignSprintRequest;
import com.research.tasktracker.dto.AssignTaskRequest;
import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.dto.PagedResponse;
import com.research.tasktracker.dto.ShiftDeadlineRequest;
import com.research.tasktracker.dto.TaskDependencyRequest;
import com.research.tasktracker.dto.TaskLabelsRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.dto.UpdateChecklistItemRequest;
import com.research.tasktracker.dto.UpdateParentTaskRequest;
import com.research.tasktracker.dto.UpdateTaskEstimateRequest;
import com.research.tasktracker.dto.UpdateTaskPriorityRequest;
import com.research.tasktracker.dto.UpdateTaskStatusRequest;
import com.research.tasktracker.model.LabelMatchMode;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.service.RateLimiterService;
import com.research.tasktracker.service.TaskService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
public class TaskController {

    private final TaskService taskService;
    private final RateLimiterService rateLimiterService;

    public TaskController(TaskService taskService, RateLimiterService rateLimiterService) {
        this.taskService = taskService;
        this.rateLimiterService = rateLimiterService;
    }

    @PostMapping("/projects/{projectId}/tasks")
    public ResponseEntity<TaskResponse> createTask(
            @PathVariable Long projectId,
            @Valid @RequestBody TaskRequest request,
            Authentication authentication) {
        String principal = authentication != null ? authentication.getName() : null;
        rateLimiterService.checkTaskCreationLimit(principal);
        TaskResponse created = taskService.createTask(projectId, request);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    @GetMapping("/projects/{projectId}/tasks")
    public ResponseEntity<List<TaskResponse>> getTasksByProject(@PathVariable Long projectId) {
        return ResponseEntity.ok(taskService.getTasksByProjectId(projectId));
    }

    @GetMapping("/projects/{projectId}/tasks/overdue")
    public ResponseEntity<List<TaskResponse>> getOverdueTasksByProject(@PathVariable Long projectId) {
        return ResponseEntity.ok(taskService.getOverdueTasks(projectId));
    }

    @GetMapping("/projects/{projectId}/tasks/search")
    public ResponseEntity<PagedResponse<TaskResponse>> searchTasksByProject(
            @PathVariable Long projectId,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(required = false) Boolean overdue,
            @RequestParam(required = false) Long parentTaskId,
            @RequestParam(required = false) Long sprintId,
            @RequestParam(required = false) Boolean backlog,
            @RequestParam(required = false) List<Long> labelIds,
            @RequestParam(required = false) List<String> labelNames,
            @RequestParam(required = false) LabelMatchMode labelMode,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateTo,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String assigneeEmail,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return ResponseEntity.ok(
                taskService.searchTasks(projectId, status, priority, overdue, parentTaskId, sprintId, backlog, labelIds, labelNames, labelMode, dueDateFrom, dueDateTo, keyword, assigneeEmail, pageable)
        );
    }

    @GetMapping("/tasks")
    public ResponseEntity<PagedResponse<TaskResponse>> searchTasks(
            @RequestParam(required = false) Long projectId,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(required = false) Boolean overdue,
            @RequestParam(required = false) Long parentTaskId,
            @RequestParam(required = false) Long sprintId,
            @RequestParam(required = false) Boolean backlog,
            @RequestParam(required = false) List<Long> labelIds,
            @RequestParam(required = false) List<String> labelNames,
            @RequestParam(required = false) LabelMatchMode labelMode,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateTo,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String assigneeEmail,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return ResponseEntity.ok(
                taskService.searchTasks(projectId, status, priority, overdue, parentTaskId, sprintId, backlog, labelIds, labelNames, labelMode, dueDateFrom, dueDateTo, keyword, assigneeEmail, pageable)
        );
    }

    @GetMapping("/tasks/overdue")
    public ResponseEntity<List<TaskResponse>> getAllOverdueTasks() {
        return ResponseEntity.ok(taskService.getOverdueTasks(null));
    }

    @GetMapping("/tasks/{taskId}")
    public ResponseEntity<TaskResponse> getTaskById(@PathVariable Long taskId) {
        return ResponseEntity.ok(taskService.getTaskById(taskId));
    }

    @PutMapping("/tasks/{taskId}")
    public ResponseEntity<TaskResponse> updateTask(@PathVariable Long taskId, @Valid @RequestBody TaskRequest request) {
        return ResponseEntity.ok(taskService.updateTask(taskId, request));
    }

    @DeleteMapping("/tasks/{taskId}")
    public ResponseEntity<Void> deleteTask(@PathVariable Long taskId) {
        taskService.deleteTask(taskId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/tasks/{taskId}/subtasks")
    public ResponseEntity<TaskResponse> createSubtask(
            @PathVariable Long taskId,
            @Valid @RequestBody TaskRequest request,
            Authentication authentication) {
        String principal = authentication != null ? authentication.getName() : null;
        rateLimiterService.checkTaskCreationLimit(principal);
        TaskResponse created = taskService.createSubtask(taskId, request);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    @GetMapping("/tasks/{taskId}/subtasks")
    public ResponseEntity<List<TaskResponse>> getSubtasks(@PathVariable Long taskId) {
        return ResponseEntity.ok(taskService.getSubtasks(taskId));
    }

    @PatchMapping("/tasks/{taskId}/parent")
    public ResponseEntity<TaskResponse> updateParentTask(
            @PathVariable Long taskId,
            @RequestBody UpdateParentTaskRequest request) {
        Long parentTaskId = request != null ? request.getParentTaskId() : null;
        return ResponseEntity.ok(taskService.updateParentTask(taskId, parentTaskId));
    }

    @PostMapping("/tasks/{taskId}/blockers")
    public ResponseEntity<TaskResponse> addBlocker(
            @PathVariable Long taskId,
            @Valid @RequestBody TaskDependencyRequest request) {
        return ResponseEntity.ok(taskService.addBlocker(taskId, request.getBlockerTaskId()));
    }

    @GetMapping("/tasks/{taskId}/blockers")
    public ResponseEntity<List<TaskResponse>> getBlockers(@PathVariable Long taskId) {
        return ResponseEntity.ok(taskService.getBlockers(taskId));
    }

    @DeleteMapping("/tasks/{taskId}/blockers/{blockerTaskId}")
    public ResponseEntity<Void> removeBlocker(
            @PathVariable Long taskId,
            @PathVariable Long blockerTaskId) {
        taskService.removeBlocker(taskId, blockerTaskId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/tasks/{taskId}/labels")
    public ResponseEntity<List<LabelResponse>> getTaskLabels(@PathVariable Long taskId) {
        return ResponseEntity.ok(taskService.getTaskLabels(taskId));
    }

    @PutMapping("/tasks/{taskId}/labels")
    public ResponseEntity<TaskResponse> setTaskLabels(
            @PathVariable Long taskId,
            @Valid @RequestBody TaskLabelsRequest request) {
        return ResponseEntity.ok(taskService.setTaskLabels(taskId, request.getLabelIds()));
    }

    @PostMapping("/tasks/{taskId}/labels/{labelId}")
    public ResponseEntity<TaskResponse> addLabelToTask(
            @PathVariable Long taskId,
            @PathVariable Long labelId) {
        return ResponseEntity.ok(taskService.addLabelToTask(taskId, labelId));
    }

    @DeleteMapping("/tasks/{taskId}/labels/{labelId}")
    public ResponseEntity<Void> removeLabelFromTask(
            @PathVariable Long taskId,
            @PathVariable Long labelId) {
        taskService.removeLabelFromTask(taskId, labelId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/tasks/{taskId}/sprint")
    public ResponseEntity<TaskResponse> assignTaskToSprint(
            @PathVariable Long taskId,
            @RequestBody AssignSprintRequest request) {
        Long sprintId = request != null ? request.getSprintId() : null;
        return ResponseEntity.ok(taskService.assignTaskToSprint(taskId, sprintId));
    }

    @PatchMapping("/tasks/{taskId}/estimate")
    public ResponseEntity<TaskResponse> updateTaskEstimate(
            @PathVariable Long taskId,
            @Valid @RequestBody UpdateTaskEstimateRequest request) {
        return ResponseEntity.ok(taskService.updateTaskEstimate(taskId, request.getEstimatedHours()));
    }

    @PatchMapping("/tasks/{taskId}/status")
    public ResponseEntity<TaskResponse> updateTaskStatus(
            @PathVariable Long taskId,
            @Valid @RequestBody UpdateTaskStatusRequest request) {
        return ResponseEntity.ok(taskService.updateTaskStatus(taskId, request.getStatus(), request.getResolutionComment()));
    }

    @PatchMapping("/tasks/{taskId}/priority")
    public ResponseEntity<TaskResponse> updateTaskPriority(
            @PathVariable Long taskId,
            @Valid @RequestBody UpdateTaskPriorityRequest request) {
        return ResponseEntity.ok(taskService.updateTaskPriority(taskId, request.getPriority()));
    }

    @PatchMapping("/tasks/{taskId}/deadline")
    public ResponseEntity<TaskResponse> shiftDeadline(
            @PathVariable Long taskId,
            @Valid @RequestBody ShiftDeadlineRequest request) {
        return ResponseEntity.ok(taskService.shiftDeadline(taskId, request.getDueDate()));
    }

    @PatchMapping("/tasks/{taskId}/assign")
    public ResponseEntity<TaskResponse> assignTask(
            @PathVariable Long taskId,
            @Valid @RequestBody AssignTaskRequest request) {
        return ResponseEntity.ok(taskService.assignTask(taskId, request.getAssigneeEmail()));
    }

    @PatchMapping("/tasks/{taskId}/checklist/{itemIndex}")
    public ResponseEntity<TaskResponse> updateChecklistItem(
            @PathVariable Long taskId,
            @PathVariable int itemIndex,
            @RequestBody(required = false) UpdateChecklistItemRequest request) {
        Boolean completed = request != null ? request.getCompleted() : null;
        return ResponseEntity.ok(taskService.updateChecklistItem(taskId, itemIndex, completed));
    }
}