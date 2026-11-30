package com.research.tasktracker.controller;

import com.research.tasktracker.dto.AssigneeRequest;
import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.dto.PageResponse;
import com.research.tasktracker.dto.StatusTransitionRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.dto.TaskSearchCriteria;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.service.LabelService;
import com.research.tasktracker.service.TaskService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
public class TaskController {

    private final TaskService taskService;
    private final LabelService labelService;

    public TaskController(TaskService taskService, LabelService labelService) {
        this.taskService = taskService;
        this.labelService = labelService;
    }

    @GetMapping("/api/tasks")
    public List<TaskResponse> getAllTasks(
            @RequestParam(required = false, defaultValue = "false") boolean includeDeleted) {
        return taskService.findAll(includeDeleted);
    }

    @GetMapping("/api/tasks/overdue")
    public List<TaskResponse> getOverdueTasks() {
        return taskService.findOverdueTasks();
    }

    @GetMapping("/api/tasks/search")
    public PageResponse<TaskResponse> searchTasks(
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDateTo,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) List<Long> labelIds,
            @RequestParam(defaultValue = "OR") String labelMode,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir) {
        TaskSearchCriteria criteria = new TaskSearchCriteria();
        criteria.setStatus(status);
        criteria.setDueDateFrom(dueDateFrom);
        criteria.setDueDateTo(dueDateTo);
        criteria.setKeyword(keyword);
        criteria.setLabelIds(labelIds);
        criteria.setLabelMode(labelMode);
        criteria.setPage(page);
        criteria.setSize(size);
        criteria.setSortBy(sortBy);
        criteria.setSortDir(sortDir);
        return taskService.search(criteria);
    }

    @GetMapping("/api/tasks/{id}")
    public TaskResponse getTaskById(@PathVariable Long id) {
        return taskService.findById(id);
    }

    @PostMapping("/api/projects/{projectId}/tasks")
    public ResponseEntity<TaskResponse> createTask(@PathVariable Long projectId,
                                                   @Valid @RequestBody TaskRequest request) {
        TaskResponse created = taskService.create(projectId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/api/tasks/{id}/subtasks")
    public List<TaskResponse> listSubtasks(@PathVariable Long id) {
        return taskService.findSubtasks(id);
    }

    @PostMapping("/api/tasks/{id}/subtasks")
    public ResponseEntity<TaskResponse> createSubtask(@PathVariable Long id,
                                                      @Valid @RequestBody TaskRequest request) {
        TaskResponse created = taskService.createSubtask(id, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/api/tasks/{id}/blockers")
    public List<TaskResponse> listBlockers(@PathVariable Long id) {
        return taskService.findBlockers(id);
    }

    @PostMapping("/api/tasks/{id}/blockers/{blockerId}")
    public TaskResponse addBlocker(@PathVariable Long id, @PathVariable Long blockerId) {
        return taskService.addBlocker(id, blockerId);
    }

    @DeleteMapping("/api/tasks/{id}/blockers/{blockerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeBlocker(@PathVariable Long id, @PathVariable Long blockerId) {
        taskService.removeBlocker(id, blockerId);
    }

    @PostMapping("/api/tasks/{id}/status")
    public TaskResponse transitionStatus(@PathVariable Long id,
                                         @Valid @RequestBody StatusTransitionRequest request) {
        return taskService.transitionStatus(id, request);
    }

    @GetMapping("/api/tasks/{taskId}/labels")
    public List<LabelResponse> listTaskLabels(@PathVariable Long taskId) {
        return labelService.findLabelsForTask(taskId);
    }

    @PostMapping("/api/tasks/{taskId}/labels/{labelId}")
    public TaskResponse addTaskLabel(@PathVariable Long taskId, @PathVariable Long labelId) {
        return labelService.addLabelToTask(taskId, labelId);
    }

    @DeleteMapping("/api/tasks/{taskId}/labels/{labelId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeTaskLabel(@PathVariable Long taskId, @PathVariable Long labelId) {
        labelService.removeLabelFromTask(taskId, labelId);
    }

    @PutMapping("/api/tasks/{id}")
    public TaskResponse updateTask(@PathVariable Long id, @Valid @RequestBody TaskRequest request) {
        return taskService.update(id, request);
    }

    @DeleteMapping("/api/tasks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTask(@PathVariable Long id) {
        taskService.delete(id);
    }

    @PostMapping("/api/tasks/{id}/restore")
    public TaskResponse restoreTask(@PathVariable Long id) {
        return taskService.restore(id);
    }

    @PutMapping("/api/tasks/{id}/assignee")
    public TaskResponse assignTask(@PathVariable Long id, @Valid @RequestBody AssigneeRequest request) {
        return taskService.assignTask(id, request);
    }
}
