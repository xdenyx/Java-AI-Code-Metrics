package com.research.tasktracker.controller;

import com.research.tasktracker.dto.AssignTaskRequest;
import com.research.tasktracker.dto.PagedResponse;
import com.research.tasktracker.dto.ShiftDeadlineRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.dto.UpdateTaskPriorityRequest;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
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

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @PostMapping("/projects/{projectId}/tasks")
    public ResponseEntity<TaskResponse> createTask(@PathVariable Long projectId, @Valid @RequestBody TaskRequest request) {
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
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateTo,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String assigneeEmail,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return ResponseEntity.ok(
                taskService.searchTasks(projectId, status, priority, overdue, dueDateFrom, dueDateTo, keyword, assigneeEmail, pageable)
        );
    }

    @GetMapping("/tasks")
    public ResponseEntity<PagedResponse<TaskResponse>> searchTasks(
            @RequestParam(required = false) Long projectId,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(required = false) Boolean overdue,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateTo,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String assigneeEmail,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return ResponseEntity.ok(
                taskService.searchTasks(projectId, status, priority, overdue, dueDateFrom, dueDateTo, keyword, assigneeEmail, pageable)
        );
    }

    @GetMapping("/tasks/overdue")
    public ResponseEntity<List<TaskResponse>> getOverdueTasks(@RequestParam(required = false) Long projectId) {
        return ResponseEntity.ok(taskService.getOverdueTasks(projectId));
    }

    @GetMapping("/tasks/{taskId}")
    public ResponseEntity<TaskResponse> getTaskById(@PathVariable Long taskId) {
        return ResponseEntity.ok(taskService.getTaskById(taskId));
    }

    @PutMapping("/tasks/{taskId}")
    public ResponseEntity<TaskResponse> updateTask(@PathVariable Long taskId, @Valid @RequestBody TaskRequest request) {
        return ResponseEntity.ok(taskService.updateTask(taskId, request));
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
    public ResponseEntity<TaskResponse> assignTask(@PathVariable Long taskId, @Valid @RequestBody AssignTaskRequest request) {
        return ResponseEntity.ok(taskService.assignTask(taskId, request.getAssigneeEmail()));
    }

    @DeleteMapping("/tasks/{taskId}")
    public ResponseEntity<Void> deleteTask(@PathVariable Long taskId) {
        taskService.deleteTask(taskId);
        return ResponseEntity.noContent().build();
    }
}
