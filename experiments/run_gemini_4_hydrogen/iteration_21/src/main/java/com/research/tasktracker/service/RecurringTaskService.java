package com.research.tasktracker.service;

import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.dto.RecurringDueTriggerResponse;
import com.research.tasktracker.dto.RecurringTaskTemplateRequest;
import com.research.tasktracker.dto.RecurringTaskTemplateResponse;
import com.research.tasktracker.dto.RecurringTemplateTriggerResponse;
import com.research.tasktracker.dto.TaskChecklistItemDto;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.RecurrenceFrequency;
import com.research.tasktracker.model.RecurringTaskTemplate;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.RecurringTaskTemplateRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class RecurringTaskService {

    private static final int MAX_TITLE_LENGTH = 200;
    private static final int MAX_DESCRIPTION_LENGTH = 1000;
    private static final int MAX_CHECKLIST_ITEM_LENGTH = 300;

    private final RecurringTaskTemplateRepository recurringTaskTemplateRepository;
    private final ProjectService projectService;
    private final LabelRepository labelRepository;
    private final TaskService taskService;
    private final AuditLogService auditLogService;

    @Autowired
    public RecurringTaskService(
            RecurringTaskTemplateRepository recurringTaskTemplateRepository,
            ProjectService projectService,
            LabelRepository labelRepository,
            TaskService taskService,
            AuditLogService auditLogService) {
        this.recurringTaskTemplateRepository = recurringTaskTemplateRepository;
        this.projectService = projectService;
        this.labelRepository = labelRepository;
        this.taskService = taskService;
        this.auditLogService = auditLogService;
    }

    public RecurringTaskTemplateResponse createTemplate(Long projectId, RecurringTaskTemplateRequest request) {
        Project project = projectService.findProjectEntityById(projectId);
        validateTemplateRequest(request);

        int interval = request.getIntervalValue() != null ? request.getIntervalValue() : 1;
        TaskPriority priority = request.getPriority() != null ? request.getPriority() : TaskPriority.MEDIUM;
        TaskStatus defaultStatus = request.getDefaultStatus() != null ? request.getDefaultStatus() : TaskStatus.TODO;
        boolean active = request.getActive() == null || request.getActive();
        String assigneeEmail = normalizeOptionalText(request.getAssigneeEmail());
        String description = normalizeOptionalText(request.getDescription());
        List<String> checklist = normalizeChecklistItems(request.getChecklistItems());
        Set<Label> labels = resolveLabels(projectId, request.getLabelIds());

        RecurringTaskTemplate template = new RecurringTaskTemplate(
                project,
                request.getTitle().trim(),
                description,
                request.getFrequency(),
                interval,
                priority,
                defaultStatus,
                assigneeEmail,
                request.getEstimatedHours(),
                request.getDueDaysOffset(),
                request.getStartDate(),
                request.getEndDate(),
                request.getStartDate(),
                active
        );
        template.setChecklistItems(checklist);
        template.setLabels(labels);

        RecurringTaskTemplate saved = recurringTaskTemplateRepository.save(template);
        if (project.getRecurringTaskTemplates() != null) {
            project.getRecurringTaskTemplates().add(saved);
        }

        if (auditLogService != null) {
            auditLogService.record(
                    "RecurringTaskTemplate",
                    saved.getId(),
                    AuditAction.CREATE,
                    "Created recurring task template title='" + saved.getTitle()
                            + "', frequency=" + saved.getFrequency()
                            + ", interval=" + saved.getIntervalValue()
                            + ", nextRunDate=" + saved.getNextRunDate()
                            + " in projectId=" + projectId
            );
        }

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<RecurringTaskTemplateResponse> getTemplatesByProjectId(Long projectId, Boolean activeOnly) {
        projectService.findProjectEntityById(projectId);
        List<RecurringTaskTemplate> templates;
        if (activeOnly != null) {
            templates = recurringTaskTemplateRepository.findByProjectIdAndActiveOrderByIdAsc(projectId, activeOnly);
        } else {
            templates = recurringTaskTemplateRepository.findByProjectIdOrderByIdAsc(projectId);
        }
        List<RecurringTaskTemplateResponse> responses = new ArrayList<>();
        for (RecurringTaskTemplate template : templates) {
            responses.add(mapToResponse(template));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public RecurringTaskTemplateResponse getTemplateById(Long projectId, Long templateId) {
        projectService.findProjectEntityById(projectId);
        RecurringTaskTemplate template = findTemplateByIdAndProjectId(templateId, projectId);
        return mapToResponse(template);
    }

    public RecurringTaskTemplateResponse updateTemplate(Long projectId, Long templateId, RecurringTaskTemplateRequest request) {
        projectService.findProjectEntityById(projectId);
        RecurringTaskTemplate template = findTemplateByIdAndProjectId(templateId, projectId);
        validateTemplateRequest(request);

        String oldTitle = template.getTitle();
        RecurrenceFrequency oldFreq = template.getFrequency();
        int interval = request.getIntervalValue() != null ? request.getIntervalValue() : 1;
        TaskPriority priority = request.getPriority() != null ? request.getPriority() : TaskPriority.MEDIUM;
        TaskStatus defaultStatus = request.getDefaultStatus() != null ? request.getDefaultStatus() : TaskStatus.TODO;
        List<String> checklist = normalizeChecklistItems(request.getChecklistItems());
        Set<Label> labels = resolveLabels(projectId, request.getLabelIds());

        template.setTitle(request.getTitle().trim());
        template.setDescription(normalizeOptionalText(request.getDescription()));
        template.setFrequency(request.getFrequency());
        template.setIntervalValue(interval);
        template.setPriority(priority);
        template.setDefaultStatus(defaultStatus);
        template.setAssigneeEmail(normalizeOptionalText(request.getAssigneeEmail()));
        template.setEstimatedHours(request.getEstimatedHours());
        template.setDueDaysOffset(request.getDueDaysOffset());
        template.setStartDate(request.getStartDate());
        template.setEndDate(request.getEndDate());
        if (request.getActive() != null) {
            template.setActive(request.getActive());
        }
        if (template.getLastTriggeredAt() == null || template.getNextRunDate() == null
                || template.getNextRunDate().isBefore(request.getStartDate())) {
            template.setNextRunDate(request.getStartDate());
        }
        template.getChecklistItems().clear();
        template.getChecklistItems().addAll(checklist);
        template.getLabels().clear();
        template.getLabels().addAll(labels);
        template.setUpdatedAt(LocalDateTime.now());

        RecurringTaskTemplate updated = recurringTaskTemplateRepository.save(template);
        if (auditLogService != null) {
            auditLogService.record(
                    "RecurringTaskTemplate",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Updated recurring task template title from '" + oldTitle + "' to '" + updated.getTitle()
                            + "', frequency from " + oldFreq + " to " + updated.getFrequency()
            );
        }
        return mapToResponse(updated);
    }

    public RecurringTaskTemplateResponse setTemplateActive(Long projectId, Long templateId, boolean active) {
        projectService.findProjectEntityById(projectId);
        RecurringTaskTemplate template = findTemplateByIdAndProjectId(templateId, projectId);
        boolean oldActive = template.isActive();
        template.setActive(active);
        template.setUpdatedAt(LocalDateTime.now());
        RecurringTaskTemplate updated = recurringTaskTemplateRepository.save(template);
        if (auditLogService != null) {
            auditLogService.record(
                    "RecurringTaskTemplate",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Updated recurring task template active from " + oldActive + " to " + active
            );
        }
        return mapToResponse(updated);
    }

    public void deleteTemplate(Long projectId, Long templateId) {
        Project project = projectService.findProjectEntityById(projectId);
        RecurringTaskTemplate template = findTemplateByIdAndProjectId(templateId, projectId);
        String title = template.getTitle();
        if (template.getLabels() != null) {
            template.getLabels().clear();
        }
        if (template.getChecklistItems() != null) {
            template.getChecklistItems().clear();
        }
        if (project.getRecurringTaskTemplates() != null) {
            project.getRecurringTaskTemplates().removeIf(t -> Objects.equals(t.getId(), templateId));
        }
        recurringTaskTemplateRepository.delete(template);
        if (auditLogService != null) {
            auditLogService.record(
                    "RecurringTaskTemplate",
                    templateId,
                    AuditAction.DELETE,
                    "Deleted recurring task template title='" + title + "' from projectId=" + projectId
            );
        }
    }

    public RecurringTemplateTriggerResponse triggerTemplate(Long projectId, Long templateId, LocalDate referenceDate) {
        projectService.findProjectEntityById(projectId);
        RecurringTaskTemplate template = findTemplateByIdAndProjectId(templateId, projectId);
        LocalDate effectiveDate = referenceDate != null ? referenceDate : LocalDate.now();

        if (!template.isActive()) {
            throw new IllegalArgumentException("Cannot trigger an inactive recurring task template");
        }
        if (template.getEndDate() != null && effectiveDate.isAfter(template.getEndDate())) {
            throw new IllegalArgumentException("Recurring task template has ended as of " + effectiveDate);
        }

        TaskResponse createdTask = instantiateTaskFromTemplate(template, effectiveDate);
        LocalDateTime now = LocalDateTime.now();
        template.setLastTriggeredAt(now);

        LocalDate baseNext = template.getNextRunDate() != null ? template.getNextRunDate() : effectiveDate;
        if (!baseNext.isAfter(effectiveDate)) {
            template.setNextRunDate(advanceNextRunDatePast(baseNext, effectiveDate, template.getFrequency(), template.getIntervalValue()));
        } else {
            template.setNextRunDate(advanceBySingleInterval(effectiveDate, template.getFrequency(), template.getIntervalValue()));
        }
        template.setUpdatedAt(now);
        RecurringTaskTemplate savedTemplate = recurringTaskTemplateRepository.save(template);

        if (auditLogService != null) {
            auditLogService.record(
                    "RecurringTaskTemplate",
                    savedTemplate.getId(),
                    AuditAction.UPDATE,
                    "Manually triggered recurring task template id=" + savedTemplate.getId()
                            + " on " + effectiveDate + ", created taskId=" + createdTask.getId()
                            + ", nextRunDate=" + savedTemplate.getNextRunDate()
            );
        }

        return new RecurringTemplateTriggerResponse(
                savedTemplate.getId(),
                projectId,
                effectiveDate,
                savedTemplate.getNextRunDate(),
                now,
                createdTask
        );
    }

    public RecurringDueTriggerResponse triggerDueTemplates(Long projectId) {
        return triggerDueTemplates(projectId, LocalDate.now());
    }

    public RecurringDueTriggerResponse triggerDueTemplates(Long projectId, LocalDate referenceDate) {
        if (projectId != null) {
            projectService.findProjectEntityById(projectId);
        }
        LocalDate effectiveDate = referenceDate != null ? referenceDate : LocalDate.now();

        List<RecurringTaskTemplate> candidates = projectId != null
                ? recurringTaskTemplateRepository.findByProjectIdAndActiveTrueAndNextRunDateLessThanEqualOrderByIdAsc(projectId, effectiveDate)
                : recurringTaskTemplateRepository.findByActiveTrueAndNextRunDateLessThanEqualOrderByIdAsc(effectiveDate);
        if (candidates == null) {
            candidates = Collections.emptyList();
        }

        List<Long> triggeredTemplateIds = new ArrayList<>();
        List<TaskResponse> createdTasks = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        for (RecurringTaskTemplate template : candidates) {
            if (template == null || !template.isActive() || template.getNextRunDate() == null) {
                continue;
            }
            if (template.getNextRunDate().isAfter(effectiveDate)) {
                continue;
            }
            if (template.getEndDate() != null && template.getNextRunDate().isAfter(template.getEndDate())) {
                continue;
            }

            TaskResponse createdTask = instantiateTaskFromTemplate(template, effectiveDate);
            LocalDate nextRunDate = advanceNextRunDatePast(
                    template.getNextRunDate(),
                    effectiveDate,
                    template.getFrequency(),
                    template.getIntervalValue()
            );
            template.setLastTriggeredAt(now);
            template.setNextRunDate(nextRunDate);
            template.setUpdatedAt(now);
            recurringTaskTemplateRepository.save(template);

            triggeredTemplateIds.add(template.getId());
            createdTasks.add(createdTask);

            if (auditLogService != null) {
                auditLogService.record(
                        "RecurringTaskTemplate",
                        template.getId(),
                        AuditAction.UPDATE,
                        "Triggered due recurring task template id=" + template.getId()
                                + " on " + effectiveDate + ", created taskId=" + createdTask.getId()
                                + ", nextRunDate=" + nextRunDate
                );
            }
        }

        return new RecurringDueTriggerResponse(
                projectId,
                effectiveDate,
                candidates.size(),
                createdTasks.size(),
                triggeredTemplateIds,
                createdTasks
        );
    }

    public LocalDate advanceNextRunDatePast(LocalDate currentNextRunDate, LocalDate referenceDate, RecurrenceFrequency frequency, Integer intervalValue) {
        int interval = (intervalValue != null && intervalValue > 0) ? intervalValue : 1;
        LocalDate next = currentNextRunDate != null ? currentNextRunDate : referenceDate;
        while (!next.isAfter(referenceDate)) {
            next = advanceBySingleInterval(next, frequency, interval);
        }
        return next;
    }

    public LocalDate advanceBySingleInterval(LocalDate baseDate, RecurrenceFrequency frequency, Integer intervalValue) {
        int interval = (intervalValue != null && intervalValue > 0) ? intervalValue : 1;
        if (frequency == null) {
            throw new IllegalArgumentException("Recurrence frequency is required");
        }
        switch (frequency) {
            case DAILY:
                return baseDate.plusDays(interval);
            case WEEKLY:
                return baseDate.plusWeeks(interval);
            case MONTHLY:
                return baseDate.plusMonths(interval);
            default:
                throw new IllegalArgumentException("Unsupported recurrence frequency: " + frequency);
        }
    }

    private TaskResponse instantiateTaskFromTemplate(RecurringTaskTemplate template, LocalDate triggerDate) {
        Long projectId = template.getProject() != null ? template.getProject().getId() : null;
        LocalDate dueDate = template.getDueDaysOffset() != null
                ? triggerDate.plusDays(template.getDueDaysOffset())
                : null;

        List<TaskChecklistItemDto> taskChecklist = new ArrayList<>();
        if (template.getChecklistItems() != null) {
            for (String itemTitle : template.getChecklistItems()) {
                if (itemTitle != null && !itemTitle.trim().isEmpty()) {
                    taskChecklist.add(new TaskChecklistItemDto(itemTitle.trim(), false));
                }
            }
        }

        List<Long> labelIds = new ArrayList<>();
        if (template.getLabels() != null) {
            for (Label label : template.getLabels()) {
                if (label != null && label.getId() != null) {
                    labelIds.add(label.getId());
                }
            }
        }

        TaskRequest taskRequest = new TaskRequest(
                template.getTitle(),
                template.getDescription(),
                template.getDefaultStatus() != null ? template.getDefaultStatus() : TaskStatus.TODO,
                template.getPriority() != null ? template.getPriority() : TaskPriority.MEDIUM,
                dueDate,
                template.getAssigneeEmail(),
                template.getEstimatedHours(),
                null,
                null,
                null,
                labelIds.isEmpty() ? null : labelIds,
                null,
                taskChecklist.isEmpty() ? null : taskChecklist
        );
        return taskService.createTaskFromRecurringTemplate(projectId, template.getId(), taskRequest);
    }

    private void validateTemplateRequest(RecurringTaskTemplateRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Recurring task template request is required");
        }
        if (request.getTitle() == null || request.getTitle().trim().isEmpty()) {
            throw new IllegalArgumentException("Template title is required");
        }
        if (request.getTitle().trim().length() > MAX_TITLE_LENGTH) {
            throw new IllegalArgumentException("Template title must not exceed " + MAX_TITLE_LENGTH + " characters");
        }
        if (request.getDescription() != null && request.getDescription().trim().length() > MAX_DESCRIPTION_LENGTH) {
            throw new IllegalArgumentException("Template description must not exceed " + MAX_DESCRIPTION_LENGTH + " characters");
        }
        if (request.getFrequency() == null) {
            throw new IllegalArgumentException("Recurrence frequency is required");
        }
        if (request.getIntervalValue() != null && request.getIntervalValue() <= 0) {
            throw new IllegalArgumentException("Interval value must be greater than 0");
        }
        if (request.getDefaultStatus() != null
                && (request.getDefaultStatus() == TaskStatus.DONE || request.getDefaultStatus() == TaskStatus.ARCHIVED)) {
            throw new IllegalArgumentException("Default status cannot be DONE or ARCHIVED");
        }
        if (request.getEstimatedHours() != null
                && (!Double.isFinite(request.getEstimatedHours()) || request.getEstimatedHours() <= 0.0)) {
            throw new IllegalArgumentException("Estimated hours must be greater than 0");
        }
        if (request.getDueDaysOffset() != null && request.getDueDaysOffset() < 0) {
            throw new IllegalArgumentException("Due days offset must be 0 or greater");
        }
        if (request.getStartDate() == null) {
            throw new IllegalArgumentException("Start date is required");
        }
        if (request.getEndDate() != null && request.getEndDate().isBefore(request.getStartDate())) {
            throw new IllegalArgumentException("End date must not be before start date");
        }
    }

    private List<String> normalizeChecklistItems(List<String> rawItems) {
        List<String> normalized = new ArrayList<>();
        if (rawItems == null || rawItems.isEmpty()) {
            return normalized;
        }
        for (String item : rawItems) {
            if (item == null || item.trim().isEmpty()) {
                throw new IllegalArgumentException("Checklist items must not contain blank entries");
            }
            String trimmed = item.trim();
            if (trimmed.length() > MAX_CHECKLIST_ITEM_LENGTH) {
                throw new IllegalArgumentException("Checklist item must not exceed " + MAX_CHECKLIST_ITEM_LENGTH + " characters");
            }
            normalized.add(trimmed);
        }
        return normalized;
    }

    private Set<Label> resolveLabels(Long projectId, List<Long> labelIds) {
        if (labelIds == null || labelIds.isEmpty()) {
            return new LinkedHashSet<>();
        }
        Map<Long, Label> resolvedById = new LinkedHashMap<>();
        for (Long labelId : labelIds) {
            if (labelId == null) {
                throw new IllegalArgumentException("Label ID must not be null");
            }
            if (!resolvedById.containsKey(labelId)) {
                Label label = labelRepository.findById(labelId)
                        .orElseThrow(() -> new ResourceNotFoundException("Label not found with id: " + labelId));
                Long labelProjectId = label.getProject() != null ? label.getProject().getId() : null;
                if (!Objects.equals(projectId, labelProjectId)) {
                    throw new IllegalArgumentException("Label must belong to the same project as the recurring template");
                }
                resolvedById.put(labelId, label);
            }
        }
        return new LinkedHashSet<>(resolvedById.values());
    }

    private RecurringTaskTemplate findTemplateByIdAndProjectId(Long templateId, Long projectId) {
        return recurringTaskTemplateRepository.findByIdAndProjectId(templateId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Recurring task template not found with id: " + templateId + " for project id: " + projectId));
    }

    private String normalizeOptionalText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private RecurringTaskTemplateResponse mapToResponse(RecurringTaskTemplate template) {
        Long projectId = template.getProject() != null ? template.getProject().getId() : null;
        List<LabelResponse> labelResponses = mapLabels(template.getLabels(), projectId);
        List<Long> labelIds = new ArrayList<>();
        for (LabelResponse lr : labelResponses) {
            if (lr.getId() != null) {
                labelIds.add(lr.getId());
            }
        }
        return new RecurringTaskTemplateResponse(
                template.getId(),
                projectId,
                template.getTitle(),
                template.getDescription(),
                template.getFrequency(),
                template.getIntervalValue(),
                template.getPriority(),
                template.getDefaultStatus(),
                template.getAssigneeEmail(),
                template.getEstimatedHours(),
                template.getDueDaysOffset(),
                template.getStartDate(),
                template.getEndDate(),
                template.getNextRunDate(),
                template.getLastTriggeredAt(),
                template.isActive(),
                template.getChecklistItems(),
                labelIds,
                labelResponses,
                template.getCreatedAt(),
                template.getUpdatedAt()
        );
    }

    private List<LabelResponse> mapLabels(Set<Label> labels, Long projectId) {
        if (labels == null || labels.isEmpty()) {
            return Collections.emptyList();
        }
        List<Label> sorted = new ArrayList<>();
        for (Label label : labels) {
            if (label != null) {
                sorted.add(label);
            }
        }
        sorted.sort(Comparator.comparing(Label::getName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                .thenComparing(Label::getId, Comparator.nullsLast(Comparator.naturalOrder())));
        List<LabelResponse> responses = new ArrayList<>();
        for (Label label : sorted) {
            int taskCount = label.getTasks() != null ? label.getTasks().size() : 0;
            Long labelProjectId = label.getProject() != null ? label.getProject().getId() : projectId;
            responses.add(new LabelResponse(label.getId(), labelProjectId, label.getName(), label.getColor(), label.getCreatedAt(), taskCount));
        }
        return responses;
    }
}