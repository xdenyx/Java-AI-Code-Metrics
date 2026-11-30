package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.AddBlockerRequest;
import com.research.tasktracker.dto.AssignTaskRequest;
import com.research.tasktracker.dto.TaskDto;
import com.research.tasktracker.model.IdempotentRequest;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.service.IdempotencyService;
import com.research.tasktracker.service.RateLimitService;
import com.research.tasktracker.service.TaskService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
public class TaskController {

    private final TaskService taskService;
    private final RateLimitService rateLimitService;
    private final IdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;

    public TaskController(TaskService taskService, RateLimitService rateLimitService, IdempotencyService idempotencyService, ObjectMapper objectMapper) {
        this.taskService = taskService;
        this.rateLimitService = rateLimitService;
        this.idempotencyService = idempotencyService;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/projects/{projectId}/tasks")
    public ResponseEntity<List<TaskDto>> getTasksByProjectId(@PathVariable Long projectId) {
        try {
            List<TaskDto> tasks = taskService.getTasksByProjectId(projectId).stream()
                    .map(TaskDto::fromEntity)
                    .collect(Collectors.toList());
            return ResponseEntity.ok(tasks);
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @GetMapping("/tasks/search")
    public ResponseEntity<Page<TaskDto>> searchTasks(
            @RequestParam(required = false) Long projectId,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) List<Long> labelIds,
            @RequestParam(required = false, defaultValue = "OR") String labelMatchMode,
            Pageable pageable) {
        try {
            Page<TaskDto> taskPage = taskService.searchTasks(projectId, status, priority, startDate, endDate, keyword, labelIds, labelMatchMode, pageable)
                    .map(TaskDto::fromEntity);
            return ResponseEntity.ok(taskPage);
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @PostMapping("/projects/{projectId}/tasks")
    public ResponseEntity<?> createTask(
            @PathVariable Long projectId,
            @Valid @RequestBody TaskDto taskDto,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        try {
            Optional<IdempotentRequest> cached = idempotencyService.getCachedResponse(idempotencyKey);
            if (cached.isPresent()) {
                TaskDto cachedDto = objectMapper.readValue(cached.get().getResponseJson(), TaskDto.class);
                return ResponseEntity.status(cached.get().getResponseStatus()).body(cachedDto);
            }

            rateLimitService.checkRateLimit();

            Task task = new Task(taskDto.getTitle(), taskDto.getDescription(), taskDto.getStatus(), taskDto.getPriority(), taskDto.getDueDate(), taskDto.getAssigneeEmail());
            Task created = taskService.createTask(projectId, task);
            TaskDto responseDto = TaskDto.fromEntity(created);

            idempotencyService.saveResponse(idempotencyKey, objectMapper.writeValueAsString(responseDto), HttpStatus.CREATED.value());

            return ResponseEntity.status(HttpStatus.CREATED).body(responseDto);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(e.getMessage());
        }
    }

    @PostMapping("/tasks/{parentTaskId}/subtasks")
    public ResponseEntity<?> createSubtask(
            @PathVariable Long parentTaskId,
            @Valid @RequestBody TaskDto taskDto,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        try {
            Optional<IdempotentRequest> cached = idempotencyService.getCachedResponse(idempotencyKey);
            if (cached.isPresent()) {
                TaskDto cachedDto = objectMapper.readValue(cached.get().getResponseJson(), TaskDto.class);
                return ResponseEntity.status(cached.get().getResponseStatus()).body(cachedDto);
            }

            rateLimitService.checkRateLimit();

            Task subtask = new Task(taskDto.getTitle(), taskDto.getDescription(), taskDto.getStatus(), taskDto.getPriority(), taskDto.getDueDate(), taskDto.getAssigneeEmail());
            Task created = taskService.createSubtask(parentTaskId, subtask);
            TaskDto responseDto = TaskDto.fromEntity(created);

            idempotencyService.saveResponse(idempotencyKey, objectMapper.writeValueAsString(responseDto), HttpStatus.CREATED.value());

            return ResponseEntity.status(HttpStatus.CREATED).body(responseDto);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(e.getMessage());
        }
    }

    @GetMapping("/tasks/{id}")
    public ResponseEntity<TaskDto> getTaskById(@PathVariable Long id) {
        return taskService.getTaskById(id)
                .map(t -> ResponseEntity.ok(TaskDto.fromEntity(t)))
                .orElse(ResponseEntity.status(HttpStatus.NOT_FOUND).build());
    }

    @PutMapping("/tasks/{id}")
    public ResponseEntity<?> updateTask(@PathVariable Long id, @Valid @RequestBody TaskDto taskDto) {
        try {
            Task taskDetails = new Task(taskDto.getTitle(), taskDto.getDescription(), taskDto.getStatus(), taskDto.getPriority(), taskDto.getDueDate(), taskDto.getAssigneeEmail());
            Task updated = taskService.updateTask(id, taskDetails);
            return ResponseEntity.ok(TaskDto.fromEntity(updated));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @PatchMapping("/tasks/{id}/assign")
    public ResponseEntity<TaskDto> assignTask(@PathVariable Long id, @Valid @RequestBody AssignTaskRequest request) {
        try {
            Task assigned = taskService.assignTask(id, request.getAssigneeEmail());
            return ResponseEntity.ok(TaskDto.fromEntity(assigned));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @PostMapping("/tasks/{id}/blockers")
    public ResponseEntity<?> addBlocker(@PathVariable Long id, @Valid @RequestBody AddBlockerRequest request) {
        try {
            Task task = taskService.addBlocker(id, request.getBlockerTaskId());
            return ResponseEntity.ok(TaskDto.fromEntity(task));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @DeleteMapping("/tasks/{id}/blockers/{blockerTaskId}")
    public ResponseEntity<?> removeBlocker(@PathVariable Long id, @PathVariable Long blockerTaskId) {
        try {
            Task task = taskService.removeBlocker(id, blockerTaskId);
            return ResponseEntity.ok(TaskDto.fromEntity(task));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @DeleteMapping("/tasks/{id}")
    public ResponseEntity<Void> deleteTask(@PathVariable Long id) {
        try {
            taskService.deleteTask(id);
            return ResponseEntity.noContent().build();
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }
}
