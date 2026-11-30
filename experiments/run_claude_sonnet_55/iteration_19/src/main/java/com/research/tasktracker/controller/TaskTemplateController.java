package com.research.tasktracker.controller;

import com.research.tasktracker.dto.TaskTemplateRequest;
import com.research.tasktracker.dto.TaskTemplateResponse;
import com.research.tasktracker.dto.TemplateRunResponse;
import com.research.tasktracker.dto.TemplateTriggerResponse;
import com.research.tasktracker.service.TaskTemplateService;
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
@RequestMapping("/api/projects/{projectId}/task-templates")
public class TaskTemplateController {

    private final TaskTemplateService service;

    public TaskTemplateController(TaskTemplateService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TaskTemplateResponse create(@PathVariable Long projectId,
                                       @Valid @RequestBody TaskTemplateRequest request) {
        return service.create(projectId, request);
    }

    @GetMapping
    public List<TaskTemplateResponse> list(@PathVariable Long projectId) {
        return service.list(projectId);
    }

    @GetMapping("/{id}")
    public TaskTemplateResponse get(@PathVariable Long projectId, @PathVariable Long id) {
        return service.get(projectId, id);
    }

    @PutMapping("/{id}")
    public TaskTemplateResponse update(@PathVariable Long projectId, @PathVariable Long id,
                                       @Valid @RequestBody TaskTemplateRequest request) {
        return service.update(projectId, id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long projectId, @PathVariable Long id) {
        service.delete(projectId, id);
    }

    @PostMapping("/{id}/trigger")
    public TemplateTriggerResponse trigger(@PathVariable Long projectId, @PathVariable Long id) {
        return service.trigger(projectId, id);
    }

    @PostMapping("/run-due")
    public TemplateRunResponse runDue(@PathVariable Long projectId) {
        return service.runDue(projectId);
    }
}
