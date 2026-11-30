package com.research.tasktracker.controller;

import com.research.tasktracker.dto.RecurringDueTriggerResponse;
import com.research.tasktracker.dto.RecurringTaskTemplateRequest;
import com.research.tasktracker.dto.RecurringTaskTemplateResponse;
import com.research.tasktracker.dto.RecurringTemplateTriggerResponse;
import com.research.tasktracker.dto.UpdateRecurringTemplateActiveRequest;
import com.research.tasktracker.service.RecurringTaskService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class RecurringTaskTemplateController {

    private final RecurringTaskService recurringTaskService;

    public RecurringTaskTemplateController(RecurringTaskService recurringTaskService) {
        this.recurringTaskService = recurringTaskService;
    }

    @PostMapping("/projects/{projectId}/recurring-templates")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<RecurringTaskTemplateResponse> createTemplate(
            @PathVariable Long projectId,
            @Valid @RequestBody RecurringTaskTemplateRequest request) {
        RecurringTaskTemplateResponse created = recurringTaskService.createTemplate(projectId, request);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    @GetMapping("/projects/{projectId}/recurring-templates")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<List<RecurringTaskTemplateResponse>> getTemplatesByProject(
            @PathVariable Long projectId,
            @RequestParam(required = false) Boolean activeOnly) {
        return ResponseEntity.ok(recurringTaskService.getTemplatesByProjectId(projectId, activeOnly));
    }

    @GetMapping("/projects/{projectId}/recurring-templates/{templateId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<RecurringTaskTemplateResponse> getTemplateById(
            @PathVariable Long projectId,
            @PathVariable Long templateId) {
        return ResponseEntity.ok(recurringTaskService.getTemplateById(projectId, templateId));
    }

    @PutMapping("/projects/{projectId}/recurring-templates/{templateId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<RecurringTaskTemplateResponse> updateTemplate(
            @PathVariable Long projectId,
            @PathVariable Long templateId,
            @Valid @RequestBody RecurringTaskTemplateRequest request) {
        return ResponseEntity.ok(recurringTaskService.updateTemplate(projectId, templateId, request));
    }

    @PatchMapping("/projects/{projectId}/recurring-templates/{templateId}/active")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<RecurringTaskTemplateResponse> setTemplateActive(
            @PathVariable Long projectId,
            @PathVariable Long templateId,
            @Valid @RequestBody UpdateRecurringTemplateActiveRequest request) {
        return ResponseEntity.ok(recurringTaskService.setTemplateActive(projectId, templateId, request.getActive()));
    }

    @DeleteMapping("/projects/{projectId}/recurring-templates/{templateId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<Void> deleteTemplate(
            @PathVariable Long projectId,
            @PathVariable Long templateId) {
        recurringTaskService.deleteTemplate(projectId, templateId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/projects/{projectId}/recurring-templates/{templateId}/trigger")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<RecurringTemplateTriggerResponse> triggerTemplate(
            @PathVariable Long projectId,
            @PathVariable Long templateId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate referenceDate) {
        return ResponseEntity.ok(recurringTaskService.triggerTemplate(projectId, templateId, referenceDate));
    }

    @PostMapping("/projects/{projectId}/recurring-templates/trigger-due")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<RecurringDueTriggerResponse> triggerProjectDueTemplates(
            @PathVariable Long projectId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate referenceDate) {
        return ResponseEntity.ok(recurringTaskService.triggerDueTemplates(projectId, referenceDate));
    }

    @PostMapping("/recurring-templates/trigger-due")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RecurringDueTriggerResponse> triggerAllDueTemplates(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate referenceDate) {
        return ResponseEntity.ok(recurringTaskService.triggerDueTemplates(null, referenceDate));
    }
}