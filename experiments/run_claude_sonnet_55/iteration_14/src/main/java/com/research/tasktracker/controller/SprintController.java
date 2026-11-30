package com.research.tasktracker.controller;

import com.research.tasktracker.dto.SprintAssignRequest;
import com.research.tasktracker.dto.SprintRequest;
import com.research.tasktracker.dto.SprintResponse;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.service.SprintService;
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
@RequestMapping("/api")
public class SprintController {

    private final SprintService sprintService;

    public SprintController(SprintService sprintService) {
        this.sprintService = sprintService;
    }

    @PostMapping("/projects/{projectId}/sprints")
    @ResponseStatus(HttpStatus.CREATED)
    public SprintResponse create(@PathVariable Long projectId, @Valid @RequestBody SprintRequest request) {
        return sprintService.create(projectId, request);
    }

    @GetMapping("/projects/{projectId}/sprints")
    public List<SprintResponse> list(@PathVariable Long projectId) {
        return sprintService.list(projectId);
    }

    @GetMapping("/projects/{projectId}/sprints/{sprintId}")
    public SprintResponse get(@PathVariable Long projectId, @PathVariable Long sprintId) {
        return sprintService.get(projectId, sprintId);
    }

    @PutMapping("/projects/{projectId}/sprints/{sprintId}")
    public SprintResponse update(@PathVariable Long projectId, @PathVariable Long sprintId,
                                 @Valid @RequestBody SprintRequest request) {
        return sprintService.update(projectId, sprintId, request);
    }

    @DeleteMapping("/projects/{projectId}/sprints/{sprintId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long projectId, @PathVariable Long sprintId) {
        sprintService.delete(projectId, sprintId);
    }

    @PostMapping("/projects/{projectId}/sprints/{sprintId}/start")
    public SprintResponse start(@PathVariable Long projectId, @PathVariable Long sprintId) {
        return sprintService.start(projectId, sprintId);
    }

    @PostMapping("/projects/{projectId}/sprints/{sprintId}/complete")
    public SprintResponse complete(@PathVariable Long projectId, @PathVariable Long sprintId) {
        return sprintService.complete(projectId, sprintId);
    }

    @GetMapping("/projects/{projectId}/sprints/{sprintId}/tasks")
    public List<TaskResponse> tasks(@PathVariable Long projectId, @PathVariable Long sprintId) {
        return sprintService.sprintTasks(projectId, sprintId);
    }

    @GetMapping("/projects/{projectId}/backlog")
    public List<TaskResponse> backlog(@PathVariable Long projectId) {
        return sprintService.backlog(projectId);
    }

    @PutMapping("/tasks/{taskId}/sprint")
    public TaskResponse assign(@PathVariable Long taskId, @RequestBody SprintAssignRequest request) {
        return sprintService.assignTask(taskId, request.getSprintId());
    }
}
