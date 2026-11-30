package com.research.tasktracker.controller;

import com.research.tasktracker.dto.BlockerRequest;
import com.research.tasktracker.dto.ParentRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.service.TaskDependencyService;
import com.research.tasktracker.service.TaskService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/tasks/{id}")
public class TaskRelationController {

    private final TaskService taskService;
    private final TaskDependencyService dependencyService;

    public TaskRelationController(TaskService taskService, TaskDependencyService dependencyService) {
        this.taskService = taskService;
        this.dependencyService = dependencyService;
    }

    @PostMapping("/subtasks")
    @ResponseStatus(HttpStatus.CREATED)
    public TaskResponse createSubtask(@PathVariable Long id, @Valid @RequestBody TaskRequest request) {
        return taskService.createSubtask(id, request);
    }

    @GetMapping("/subtasks")
    public List<TaskResponse> subtasks(@PathVariable Long id) {
        return taskService.findSubtasks(id);
    }

    @PutMapping("/parent")
    public TaskResponse setParent(@PathVariable Long id, @RequestBody ParentRequest request) {
        return taskService.setParent(id, request.getParentId());
    }

    @PostMapping("/blockers")
    public TaskResponse addBlocker(@PathVariable Long id, @Valid @RequestBody BlockerRequest request) {
        return dependencyService.addBlocker(id, request.getBlockerId());
    }

    @GetMapping("/blockers")
    public List<TaskResponse> blockers(@PathVariable Long id) {
        return dependencyService.listBlockers(id);
    }

    @DeleteMapping("/blockers/{blockerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeBlocker(@PathVariable Long id, @PathVariable Long blockerId) {
        dependencyService.removeBlocker(id, blockerId);
    }
}
