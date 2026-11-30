package com.research.tasktracker.controller;

import com.research.tasktracker.dto.AssignTaskRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.service.TaskService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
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
    public ResponseEntity<List<TaskResponse>> getTasksByProjectId(
            @PathVariable("projectId") Long projectId) {
        List<TaskResponse> tasks = taskService.getTasksByProjectId(projectId);
        return ResponseEntity.ok(tasks);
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
