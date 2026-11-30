package com.research.tasktracker.controller;

import com.research.tasktracker.dto.RecurringTaskTemplateRequest;
import com.research.tasktracker.dto.RecurringTaskTemplateResponse;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.service.RecurringTaskTemplateService;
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
import org.springframework.web.bind.annotation.RestController;
import java.time.LocalDate;
import java.util.List;

@RestController
public class RecurringTaskTemplateController {

    private final RecurringTaskTemplateService templateService;

    public RecurringTaskTemplateController(RecurringTaskTemplateService templateService) {
        this.templateService = templateService;
    }

    @PostMapping({"/api/projects/{projectId}/recurring-templates", "/api/projects/{projectId}/recurring-task-templates"})
    public ResponseEntity<RecurringTaskTemplateResponse> createTemplate(
            @PathVariable("projectId") Long projectId,
            @Valid @RequestBody RecurringTaskTemplateRequest request) {
        RecurringTaskTemplateResponse created = templateService.createTemplate(projectId, request);
        return new ResponseEntity<RecurringTaskTemplateResponse>(created, HttpStatus.CREATED);
    }

    @GetMapping({"/api/projects/{projectId}/recurring-templates", "/api/projects/{projectId}/recurring-task-templates"})
    public ResponseEntity<List<RecurringTaskTemplateResponse>> getTemplatesByProject(
            @PathVariable("projectId") Long projectId,
            @RequestParam(value = "active", required = false) Boolean active) {
        List<RecurringTaskTemplateResponse> templates = templateService.getTemplatesByProjectId(projectId, active);
        return ResponseEntity.ok(templates);
    }

    @GetMapping({"/api/recurring-templates/{templateId}", "/api/projects/{projectId}/recurring-templates/{templateId}"})
    public ResponseEntity<RecurringTaskTemplateResponse> getTemplateById(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("templateId") Long templateId) {
        RecurringTaskTemplateResponse response = templateService.getTemplateById(projectId, templateId);
        return ResponseEntity.ok(response);
    }

    @PutMapping({"/api/recurring-templates/{templateId}", "/api/projects/{projectId}/recurring-templates/{templateId}"})
    public ResponseEntity<RecurringTaskTemplateResponse> updateTemplate(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("templateId") Long templateId,
            @Valid @RequestBody RecurringTaskTemplateRequest request) {
        RecurringTaskTemplateResponse updated = templateService.updateTemplate(projectId, templateId, request);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping({"/api/recurring-templates/{templateId}", "/api/projects/{projectId}/recurring-templates/{templateId}"})
    public ResponseEntity<Void> deleteTemplate(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("templateId") Long templateId) {
        templateService.deleteTemplate(projectId, templateId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping({"/api/recurring-templates/{templateId}/trigger",
                  "/api/projects/{projectId}/recurring-templates/{templateId}/trigger",
                  "/api/recurring-templates/{templateId}/generate",
                  "/api/recurring-templates/{templateId}/instantiate"})
    public ResponseEntity<TaskResponse> triggerTemplate(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("templateId") Long templateId) {
        TaskResponse generatedTask = templateService.triggerTemplate(projectId, templateId);
        return ResponseEntity.ok(generatedTask);
    }

    @PostMapping({"/api/recurring-templates/trigger", "/api/projects/{projectId}/recurring-templates/trigger"})
    public ResponseEntity<List<TaskResponse>> triggerDueTemplates(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @RequestParam(value = "asOfDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate) {
        List<TaskResponse> tasks = templateService.triggerDueTemplates(projectId, asOfDate);
        return ResponseEntity.ok(tasks);
    }

    @GetMapping({"/api/recurring-templates/{templateId}/tasks", "/api/projects/{projectId}/recurring-templates/{templateId}/tasks"})
    public ResponseEntity<List<TaskResponse>> getTasksByTemplateId(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("templateId") Long templateId) {
        if (projectId != null) {
            templateService.getTemplateById(projectId, templateId);
        }
        List<TaskResponse> tasks = templateService.getTasksByTemplateId(templateId);
        return ResponseEntity.ok(tasks);
    }
}
