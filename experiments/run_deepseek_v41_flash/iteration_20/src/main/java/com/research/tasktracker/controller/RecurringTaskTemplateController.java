package com.research.tasktracker.controller;

import com.research.tasktracker.dto.RecurringRunResponse;
import com.research.tasktracker.dto.RecurringTaskTemplateRequest;
import com.research.tasktracker.dto.RecurringTaskTemplateResponse;
import com.research.tasktracker.service.RecurringTaskTemplateService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class RecurringTaskTemplateController {

    private final RecurringTaskTemplateService templateService;

    public RecurringTaskTemplateController(RecurringTaskTemplateService templateService) {
        this.templateService = templateService;
    }

    @PostMapping("/api/projects/{projectId}/recurring-templates")
    public ResponseEntity<RecurringTaskTemplateResponse> create(@PathVariable Long projectId,
                                                                @Valid @RequestBody RecurringTaskTemplateRequest request) {
        RecurringTaskTemplateResponse created = templateService.create(projectId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/api/projects/{projectId}/recurring-templates")
    public List<RecurringTaskTemplateResponse> listByProject(@PathVariable Long projectId) {
        return templateService.findByProject(projectId);
    }

    @GetMapping("/api/recurring-templates/{id}")
    public RecurringTaskTemplateResponse getById(@PathVariable Long id) {
        return templateService.findById(id);
    }

    @PutMapping("/api/recurring-templates/{id}")
    public RecurringTaskTemplateResponse update(@PathVariable Long id,
                                                @Valid @RequestBody RecurringTaskTemplateRequest request) {
        return templateService.update(id, request);
    }

    @DeleteMapping("/api/recurring-templates/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        templateService.delete(id);
    }

    @PostMapping("/api/recurring-templates/{id}/trigger")
    public RecurringRunResponse trigger(@PathVariable Long id) {
        return templateService.trigger(id);
    }

    @PostMapping("/api/projects/{projectId}/recurring-templates/run-due")
    public RecurringRunResponse runDue(@PathVariable Long projectId) {
        return templateService.runDueForProject(projectId);
    }
}
