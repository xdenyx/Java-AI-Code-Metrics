package com.research.tasktracker.controller;

import com.research.tasktracker.dto.TaskDto;
import com.research.tasktracker.dto.TransitionTaskRequest;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.service.TaskService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tasks")
public class TaskWorkflowController {

    private final TaskService taskService;

    public TaskWorkflowController(TaskService taskService) {
        this.taskService = taskService;
    }

    @PatchMapping("/{id}/transition")
    public ResponseEntity<?> transitionTask(
            @PathVariable Long id,
            @Valid @RequestBody TransitionTaskRequest request) {
        try {
            Task task = taskService.transitionTask(id, request.getTargetStatus(), request.getResolutionComment());
            return ResponseEntity.ok(TaskDto.fromEntity(task));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.status(400).body(e.getMessage());
        } catch (SecurityException e) {
            return ResponseEntity.status(403).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(404).body(e.getMessage());
        }
    }
}
