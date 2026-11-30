package com.research.tasktracker.controller;

import com.research.tasktracker.dto.RecurringTaskTemplateDto;
import com.research.tasktracker.model.RecurringTaskTemplate;
import com.research.tasktracker.service.RecurringTaskService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
public class RecurringTaskController {

    private final RecurringTaskService recurringTaskService;

    public RecurringTaskController(RecurringTaskService recurringTaskService) {
        this.recurringTaskService = recurringTaskService;
    }

    @GetMapping("/projects/{projectId}/recurring-templates")
    public ResponseEntity<List<RecurringTaskTemplateDto>> getTemplatesByProjectId(@PathVariable Long projectId) {
        try {
            List<RecurringTaskTemplateDto> templates = recurringTaskService.getTemplatesByProjectId(projectId).stream()
                    .map(RecurringTaskTemplateDto::fromEntity)
                    .collect(Collectors.toList());
            return ResponseEntity.ok(templates);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @PostMapping("/projects/{projectId}/recurring-templates")
    public ResponseEntity<?> createTemplate(@PathVariable Long projectId, @Valid @RequestBody RecurringTaskTemplateDto dto) {
        try {
            RecurringTaskTemplate template = new RecurringTaskTemplate(
                    null,
                    dto.getTitle(),
                    dto.getDescription(),
                    dto.getPriority(),
                    dto.getAssigneeEmail(),
                    dto.getEstimatedHours(),
                    dto.getFrequency(),
                    dto.getNextTriggerDate(),
                    dto.getEndDate(),
                    dto.isActive()
            );
            RecurringTaskTemplate created = recurringTaskService.createTemplate(projectId, template);
            return ResponseEntity.status(HttpStatus.CREATED).body(RecurringTaskTemplateDto.fromEntity(created));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @PutMapping("/recurring-templates/{templateId}")
    public ResponseEntity<?> updateTemplate(@PathVariable Long templateId, @Valid @RequestBody RecurringTaskTemplateDto dto) {
        try {
            RecurringTaskTemplate templateDetails = new RecurringTaskTemplate(
                    null,
                    dto.getTitle(),
                    dto.getDescription(),
                    dto.getPriority(),
                    dto.getAssigneeEmail(),
                    dto.getEstimatedHours(),
                    dto.getFrequency(),
                    dto.getNextTriggerDate(),
                    dto.getEndDate(),
                    dto.isActive()
            );
            RecurringTaskTemplate updated = recurringTaskService.updateTemplate(templateId, templateDetails);
            return ResponseEntity.ok(RecurringTaskTemplateDto.fromEntity(updated));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @DeleteMapping("/recurring-templates/{templateId}")
    public ResponseEntity<?> deleteTemplate(@PathVariable Long templateId) {
        try {
            recurringTaskService.deleteTemplate(templateId);
            return ResponseEntity.noContent().build();
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @PostMapping("/recurring-templates/process")
    public ResponseEntity<?> processRecurringTasks(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        try {
            LocalDate targetDate = date != null ? date : LocalDate.now();
            int processedCount = recurringTaskService.processDueRecurringTasks(targetDate);
            return ResponseEntity.ok(Map.of("instantiatedTasksCount", processedCount));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        }
    }
}
