package com.research.tasktracker.controller;

import com.research.tasktracker.dto.AssignRequest;
import com.research.tasktracker.dto.PageResponse;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.service.TaskService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @PostMapping("/projects/{projectId}/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    public TaskResponse create(@PathVariable Long projectId, @Valid @RequestBody TaskRequest request) {
        return taskService.create(projectId, request);
    }

    @GetMapping("/projects/{projectId}/tasks")
    public List<TaskResponse> listByProject(@PathVariable Long projectId,
                                            @RequestParam(defaultValue = "false") boolean includeDeleted) {
        return taskService.findByProject(projectId, includeDeleted);
    }

    @GetMapping("/projects/{projectId}/tasks/overdue")
    public List<TaskResponse> overdue(@PathVariable Long projectId,
                                      @RequestParam(defaultValue = "false") boolean includeDeleted) {
        return taskService.findOverdue(projectId, includeDeleted);
    }

    @GetMapping("/projects/{projectId}/tasks/search")
    public PageResponse<TaskResponse> search(
            @PathVariable Long projectId,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueTo,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String direction,
            @RequestParam(required = false) List<Long> labels,
            @RequestParam(required = false) String labelMode,
            @RequestParam(defaultValue = "false") boolean includeDeleted) {
        return taskService.search(projectId, status, dueFrom, dueTo, keyword, page, size,
                sortBy, direction, labels, labelMode, includeDeleted);
    }

    @GetMapping("/tasks/{id}")
    public TaskResponse get(@PathVariable Long id,
                            @RequestParam(defaultValue = "false") boolean includeDeleted) {
        return taskService.findById(id, includeDeleted);
    }

    @PutMapping("/tasks/{id}")
    public TaskResponse update(@PathVariable Long id, @Valid @RequestBody TaskRequest request) {
        return taskService.update(id, request);
    }

    @PutMapping("/tasks/{id}/assignee")
    public TaskResponse assign(@PathVariable Long id, @Valid @RequestBody AssignRequest request) {
        return taskService.assign(id, request.getEmail());
    }

    @PostMapping("/tasks/{id}/archive")
    public TaskResponse archive(@PathVariable Long id) {
        return taskService.archive(id);
    }

    @PostMapping("/tasks/{id}/restore")
    public TaskResponse restore(@PathVariable Long id) {
        return taskService.restore(id);
    }

    @DeleteMapping("/tasks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        taskService.delete(id);
    }
}
