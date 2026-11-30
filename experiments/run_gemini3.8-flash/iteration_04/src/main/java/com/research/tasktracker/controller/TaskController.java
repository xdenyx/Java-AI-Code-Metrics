package com.research.tasktracker.controller;

import com.research.tasktracker.dto.AssignTaskRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.service.TaskService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
import java.util.List;

@RestController
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @PostMapping("/api/projects/{projectId}/tasks")
    public ResponseEntity<TaskResponse> createTask(
            @PathVariable("projectId") Long projectId,
            @Valid @RequestBody TaskRequest request) {
        TaskResponse created = taskService.createTask(projectId, request);
        return new ResponseEntity<TaskResponse>(created, HttpStatus.CREATED);
    }

    @GetMapping("/api/projects/{projectId}/tasks")
    public ResponseEntity<?> getTasksByProjectId(
            @PathVariable("projectId") Long projectId,
            @RequestParam(value = "status", required = false) TaskStatus status,
            @RequestParam(value = "dueDateFrom", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateFrom,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "dueDateTo", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateTo,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "query", required = false) String query,
            @RequestParam(value = "assigneeEmail", required = false) String assigneeEmail,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size,
            Pageable pageable) {

        LocalDate effectiveFrom = dueDateFrom != null ? dueDateFrom : startDate;
        LocalDate effectiveTo = dueDateTo != null ? dueDateTo : endDate;
        String effectiveKeyword = keyword != null ? keyword : (search != null ? search : query);

        if (page != null || size != null) {
            Page<TaskResponse> taskPage = taskService.searchTasks(
                    projectId, status, effectiveFrom, effectiveTo, effectiveKeyword, assigneeEmail, pageable);
            return ResponseEntity.ok(taskPage);
        }

        if (status != null || effectiveFrom != null || effectiveTo != null || effectiveKeyword != null) {
            List<TaskResponse> tasks = taskService.getTasksByProjectId(
                    projectId, status, effectiveFrom, effectiveTo, effectiveKeyword);
            return ResponseEntity.ok(tasks);
        }

        List<TaskResponse> tasks = taskService.getTasksByProjectId(projectId);
        return ResponseEntity.ok(tasks);
    }

    @GetMapping({"/api/projects/{projectId}/tasks/search", "/api/projects/{projectId}/tasks/page"})
    public ResponseEntity<Page<TaskResponse>> searchTasksByProject(
            @PathVariable("projectId") Long projectId,
            @RequestParam(value = "status", required = false) TaskStatus status,
            @RequestParam(value = "dueDateFrom", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateFrom,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "dueDateTo", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateTo,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "query", required = false) String query,
            @RequestParam(value = "assigneeEmail", required = false) String assigneeEmail,
            Pageable pageable) {

        LocalDate effectiveFrom = dueDateFrom != null ? dueDateFrom : startDate;
        LocalDate effectiveTo = dueDateTo != null ? dueDateTo : endDate;
        String effectiveKeyword = keyword != null ? keyword : (search != null ? search : query);

        Page<TaskResponse> taskPage = taskService.searchTasks(
                projectId, status, effectiveFrom, effectiveTo, effectiveKeyword, assigneeEmail, pageable);
        return ResponseEntity.ok(taskPage);
    }

    @GetMapping({"/api/tasks", "/api/tasks/search"})
    public ResponseEntity<Page<TaskResponse>> searchTasks(
            @RequestParam(value = "projectId", required = false) Long projectId,
            @RequestParam(value = "status", required = false) TaskStatus status,
            @RequestParam(value = "dueDateFrom", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateFrom,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "dueDateTo", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateTo,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "query", required = false) String query,
            @RequestParam(value = "assigneeEmail", required = false) String assigneeEmail,
            Pageable pageable) {

        LocalDate effectiveFrom = dueDateFrom != null ? dueDateFrom : startDate;
        LocalDate effectiveTo = dueDateTo != null ? dueDateTo : endDate;
        String effectiveKeyword = keyword != null ? keyword : (search != null ? search : query);

        Page<TaskResponse> taskPage = taskService.searchTasks(
                projectId, status, effectiveFrom, effectiveTo, effectiveKeyword, assigneeEmail, pageable);
        return ResponseEntity.ok(taskPage);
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
}
