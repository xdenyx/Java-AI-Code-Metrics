package com.research.tasktracker.service;

import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.dto.RecurringTaskTemplateRequest;
import com.research.tasktracker.dto.RecurringTaskTemplateResponse;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.event.TaskAssignedEvent;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.RecurringTaskTemplate;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskChecklistItem;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.RecurringTaskTemplateRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional
public class RecurringTaskTemplateService {

    private final RecurringTaskTemplateRepository templateRepository;
    private final ProjectService projectService;
    private final TaskRepository taskRepository;
    private final TaskService taskService;
    private final LabelRepository labelRepository;
    private final AuditLogService auditLogService;
    private final ApplicationEventPublisher eventPublisher;

    public RecurringTaskTemplateService(RecurringTaskTemplateRepository templateRepository,
                                        ProjectService projectService,
                                        TaskRepository taskRepository,
                                        TaskService taskService,
                                        LabelRepository labelRepository,
                                        AuditLogService auditLogService,
                                        ApplicationEventPublisher eventPublisher) {
        this.templateRepository = templateRepository;
        this.projectService = projectService;
        this.taskRepository = taskRepository;
        this.taskService = taskService;
        this.labelRepository = labelRepository;
        this.auditLogService = auditLogService;
        this.eventPublisher = eventPublisher;
    }

    public RecurringTaskTemplateResponse createTemplate(Long projectId, RecurringTaskTemplateRequest request) {
        Project project = projectService.findProjectEntity(projectId);
        validateTemplateRequest(request);

        String name = request.getName();
        String taskTitle = request.getTaskTitle();
        if (name == null || name.trim().isEmpty()) {
            name = taskTitle;
        }
        if (taskTitle == null || taskTitle.trim().isEmpty()) {
            taskTitle = name;
        }

        int interval = request.getRecurrenceInterval() != null && request.getRecurrenceInterval() > 0
                ? request.getRecurrenceInterval() : 1;
        int dueInDays = request.getDueInDays() != null ? request.getDueInDays() : 0;
        boolean active = request.getActive() != null ? request.getActive() : true;
        LocalDate nextRunDate = request.getNextRunDate() != null ? request.getNextRunDate() : LocalDate.now();

        RecurringTaskTemplate template = new RecurringTaskTemplate(
                project,
                name.trim(),
                taskTitle.trim(),
                request.getTaskDescription(),
                request.getRecurrencePattern(),
                interval,
                request.getPriority(),
                request.getAssigneeEmail(),
                request.getEstimatedHours(),
                dueInDays,
                active,
                nextRunDate
        );

        if (request.getChecklist() != null && !request.getChecklist().isEmpty()) {
            List<String> items = new ArrayList<String>();
            for (String item : request.getChecklist()) {
                if (item != null && !item.trim().isEmpty()) {
                    items.add(item.trim());
                }
            }
            template.setChecklist(items);
        }

        if (request.getLabelIds() != null && !request.getLabelIds().isEmpty()) {
            Set<Label> labels = new LinkedHashSet<Label>();
            for (Long lid : request.getLabelIds()) {
                Label label = labelRepository.findById(lid)
                        .orElseThrow(() -> new ResourceNotFoundException("Label not found with id: " + lid));
                if (!label.getProject().getId().equals(projectId)) {
                    throw new IllegalArgumentException("Label with id " + lid + " belongs to a different project");
                }
                labels.add(label);
            }
            template.setLabels(labels);
        }

        project.addRecurringTaskTemplate(template);
        RecurringTaskTemplate saved = templateRepository.save(template);

        auditLogService.log("RecurringTaskTemplate", saved.getId(), "CREATE",
                "Created recurring task template: " + saved.getName() + " in project id: " + projectId);

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<RecurringTaskTemplateResponse> getTemplatesByProjectId(Long projectId, Boolean active) {
        projectService.findProjectEntity(projectId);
        List<RecurringTaskTemplate> templates;
        if (active != null) {
            templates = templateRepository.findByProjectIdAndActive(projectId, active);
        } else {
            templates = templateRepository.findByProjectId(projectId);
        }
        List<RecurringTaskTemplateResponse> responses = new ArrayList<RecurringTaskTemplateResponse>();
        for (RecurringTaskTemplate t : templates) {
            responses.add(mapToResponse(t));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public RecurringTaskTemplateResponse getTemplateById(Long projectId, Long templateId) {
        if (projectId != null) {
            projectService.findProjectEntity(projectId);
        }
        RecurringTaskTemplate template = findTemplateEntity(templateId);
        if (projectId != null && !template.getProject().getId().equals(projectId)) {
            throw new ResourceNotFoundException("Template with id " + templateId + " does not belong to project " + projectId);
        }
        return mapToResponse(template);
    }

    @Transactional(readOnly = true)
    public RecurringTaskTemplateResponse getTemplateById(Long templateId) {
        return getTemplateById(null, templateId);
    }

    public RecurringTaskTemplateResponse updateTemplate(Long projectId, Long templateId, RecurringTaskTemplateRequest request) {
        if (projectId != null) {
            projectService.findProjectEntity(projectId);
        }
        RecurringTaskTemplate template = findTemplateEntity(templateId);
        if (projectId != null && !template.getProject().getId().equals(projectId)) {
            throw new ResourceNotFoundException("Template with id " + templateId + " does not belong to project " + projectId);
        }

        validateTemplateRequest(request);

        String name = request.getName();
        String taskTitle = request.getTaskTitle();
        if (name == null || name.trim().isEmpty()) {
            name = taskTitle;
        }
        if (taskTitle == null || taskTitle.trim().isEmpty()) {
            taskTitle = name;
        }

        template.setName(name.trim());
        template.setTaskTitle(taskTitle.trim());
        template.setTaskDescription(request.getTaskDescription());
        template.setRecurrencePattern(request.getRecurrencePattern());
        if (request.getRecurrenceInterval() != null) {
            template.setRecurrenceInterval(request.getRecurrenceInterval());
        }
        if (request.getPriority() != null) {
            template.setPriority(request.getPriority());
        }
        template.setAssigneeEmail(request.getAssigneeEmail());
        if (request.getEstimatedHours() != null) {
            template.setEstimatedHours(request.getEstimatedHours());
        }
        if (request.getDueInDays() != null) {
            template.setDueInDays(request.getDueInDays());
        }
        if (request.getActive() != null) {
            template.setActive(request.getActive());
        }
        if (request.getNextRunDate() != null) {
            template.setNextRunDate(request.getNextRunDate());
        }

        if (request.getChecklist() != null) {
            List<String> items = new ArrayList<String>();
            for (String item : request.getChecklist()) {
                if (item != null && !item.trim().isEmpty()) {
                    items.add(item.trim());
                }
            }
            template.setChecklist(items);
        }

        if (request.getLabelIds() != null) {
            Set<Label> labels = new LinkedHashSet<Label>();
            for (Long lid : request.getLabelIds()) {
                Label label = labelRepository.findById(lid)
                        .orElseThrow(() -> new ResourceNotFoundException("Label not found with id: " + lid));
                if (!label.getProject().getId().equals(template.getProject().getId())) {
                    throw new IllegalArgumentException("Label with id " + lid + " belongs to a different project");
                }
                labels.add(label);
            }
            template.setLabels(labels);
        }

        RecurringTaskTemplate updated = templateRepository.save(template);
        auditLogService.log("RecurringTaskTemplate", updated.getId(), "UPDATE", "Updated recurring task template: " + updated.getName());
        return mapToResponse(updated);
    }

    public void deleteTemplate(Long projectId, Long templateId) {
        if (projectId != null) {
            projectService.findProjectEntity(projectId);
        }
        RecurringTaskTemplate template = findTemplateEntity(templateId);
        if (projectId != null && !template.getProject().getId().equals(projectId)) {
            throw new ResourceNotFoundException("Template with id " + templateId + " does not belong to project " + projectId);
        }

        List<Task> tasks = taskRepository.findByRecurringTemplateId(templateId);
        for (Task t : tasks) {
            t.setRecurringTemplate(null);
            taskRepository.save(t);
        }

        template.getLabels().clear();
        if (template.getProject() != null && template.getProject().getRecurringTaskTemplates() != null) {
            template.getProject().getRecurringTaskTemplates().remove(template);
        }

        templateRepository.delete(template);
        auditLogService.log("RecurringTaskTemplate", templateId, "DELETE", "Deleted recurring task template: " + template.getName());
    }

    public TaskResponse triggerTemplate(Long templateId) {
        return triggerTemplate(null, templateId);
    }

    public TaskResponse triggerTemplate(Long projectId, Long templateId) {
        if (projectId != null) {
            projectService.findProjectEntity(projectId);
        }
        RecurringTaskTemplate template = findTemplateEntity(templateId);
        if (projectId != null && !template.getProject().getId().equals(projectId)) {
            throw new ResourceNotFoundException("Template with id " + templateId + " does not belong to project " + projectId);
        }

        LocalDate runDate = template.getNextRunDate() != null ? template.getNextRunDate() : LocalDate.now();
        return instantiateTaskFromTemplate(template, runDate);
    }

    public List<TaskResponse> triggerDueTemplates(Long projectId, LocalDate asOfDate) {
        LocalDate effectiveDate = asOfDate != null ? asOfDate : LocalDate.now();
        List<RecurringTaskTemplate> dueTemplates;
        if (projectId != null) {
            projectService.findProjectEntity(projectId);
            dueTemplates = templateRepository.findByProjectIdAndActiveTrueAndNextRunDateLessThanEqual(projectId, effectiveDate);
        } else {
            dueTemplates = templateRepository.findByActiveTrueAndNextRunDateLessThanEqual(effectiveDate);
        }

        List<TaskResponse> createdTasks = new ArrayList<TaskResponse>();
        for (RecurringTaskTemplate template : dueTemplates) {
            LocalDate runDate = template.getNextRunDate() != null ? template.getNextRunDate() : effectiveDate;
            TaskResponse taskResponse = instantiateTaskFromTemplate(template, runDate);
            createdTasks.add(taskResponse);
        }
        return createdTasks;
    }

    public TaskResponse instantiateTaskFromTemplate(RecurringTaskTemplate template, LocalDate triggerDate) {
        LocalDate baseDate = triggerDate != null ? triggerDate : (template.getNextRunDate() != null ? template.getNextRunDate() : LocalDate.now());
        LocalDate dueDate = baseDate.plusDays(template.getDueInDays());

        Task task = new Task();
        task.setProject(template.getProject());
        task.setRecurringTemplate(template);
        task.setTitle(template.getTaskTitle());
        task.setDescription(template.getTaskDescription());
        task.setStatus(TaskStatus.TODO);
        task.setPriority(template.getPriority() != null ? template.getPriority() : TaskPriority.MEDIUM);
        task.setDueDate(dueDate);
        task.setAssigneeEmail(template.getAssigneeEmail());
        task.setEstimatedHours(template.getEstimatedHours() != null ? template.getEstimatedHours() : 0.0);

        if (template.getLabels() != null) {
            for (Label label : template.getLabels()) {
                task.addLabel(label);
            }
        }

        if (template.getChecklist() != null) {
            for (String itemText : template.getChecklist()) {
                if (itemText != null && !itemText.trim().isEmpty()) {
                    TaskChecklistItem item = new TaskChecklistItem(task, itemText.trim(), false);
                    task.addChecklistItem(item);
                }
            }
        }

        Task savedTask = taskRepository.save(task);

        int interval = template.getRecurrenceInterval() > 0 ? template.getRecurrenceInterval() : 1;
        switch (template.getRecurrencePattern()) {
            case DAILY:
                template.setNextRunDate(baseDate.plusDays(interval));
                break;
            case WEEKLY:
                template.setNextRunDate(baseDate.plusWeeks(interval));
                break;
            case MONTHLY:
                template.setNextRunDate(baseDate.plusMonths(interval));
                break;
        }
        template.setLastRunAt(LocalDateTime.now());
        templateRepository.save(template);

        auditLogService.log("Task", savedTask.getId(), "CREATE_RECURRING",
                "Generated recurring task from template: " + template.getName() + " (ID: " + template.getId() + ")");
        auditLogService.log("RecurringTaskTemplate", template.getId(), "TRIGGER",
                "Triggered template: " + template.getName() + ", created task ID: " + savedTask.getId());

        if (savedTask.getAssigneeEmail() != null && !savedTask.getAssigneeEmail().trim().isEmpty()) {
            eventPublisher.publishEvent(new TaskAssignedEvent(
                    savedTask.getId(),
                    savedTask.getTitle(),
                    template.getProject().getId(),
                    savedTask.getAssigneeEmail(),
                    getCurrentPrincipal(),
                    LocalDateTime.now()
            ));
        }

        return taskService.mapToResponse(savedTask);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getTasksByTemplateId(Long templateId) {
        findTemplateEntity(templateId);
        List<Task> tasks = taskRepository.findByRecurringTemplateId(templateId);
        List<TaskResponse> responses = new ArrayList<TaskResponse>();
        for (Task t : tasks) {
            responses.add(taskService.mapToResponse(t));
        }
        return responses;
    }

    public RecurringTaskTemplate findTemplateEntity(Long templateId) {
        return templateRepository.findById(templateId)
                .orElseThrow(() -> new ResourceNotFoundException("Recurring task template not found with id: " + templateId));
    }

    private void validateTemplateRequest(RecurringTaskTemplateRequest request) {
        String name = request.getName();
        String taskTitle = request.getTaskTitle();
        boolean hasName = name != null && !name.trim().isEmpty();
        boolean hasTitle = taskTitle != null && !taskTitle.trim().isEmpty();
        if (!hasName && !hasTitle) {
            throw new IllegalArgumentException("Template name or task title is required");
        }
        if (request.getRecurrencePattern() == null) {
            throw new IllegalArgumentException("Recurrence pattern is required (DAILY, WEEKLY, MONTHLY)");
        }
        if (request.getRecurrenceInterval() != null && request.getRecurrenceInterval() < 1) {
            throw new IllegalArgumentException("Recurrence interval must be at least 1");
        }
        if (request.getDueInDays() != null && request.getDueInDays() < 0) {
            throw new IllegalArgumentException("dueInDays cannot be negative");
        }
        if (request.getEstimatedHours() != null && request.getEstimatedHours() < 0) {
            throw new IllegalArgumentException("Estimated hours cannot be negative");
        }
    }

    private String getCurrentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getName();
        }
        return "SYSTEM";
    }

    public RecurringTaskTemplateResponse mapToResponse(RecurringTaskTemplate template) {
        int taskCount = 0;
        if (template.getId() != null) {
            taskCount = taskRepository.findByRecurringTemplateId(template.getId()).size();
        }

        List<Long> labelIds = new ArrayList<Long>();
        List<LabelResponse> labelResponses = new ArrayList<LabelResponse>();
        if (template.getLabels() != null) {
            for (Label l : template.getLabels()) {
                labelIds.add(l.getId());
                labelResponses.add(new LabelResponse(
                        l.getId(),
                        l.getProject() != null ? l.getProject().getId() : null,
                        l.getName(),
                        l.getColor(),
                        l.getCreatedAt(),
                        l.getTasks() != null ? l.getTasks().size() : 0
                ));
            }
        }

        return new RecurringTaskTemplateResponse(
                template.getId(),
                template.getProject() != null ? template.getProject().getId() : null,
                template.getProject() != null ? template.getProject().getName() : null,
                template.getName(),
                template.getTaskTitle(),
                template.getTaskDescription(),
                template.getRecurrencePattern(),
                template.getRecurrenceInterval(),
                template.getPriority(),
                template.getAssigneeEmail(),
                template.getEstimatedHours(),
                template.getDueInDays(),
                template.isActive(),
                template.getNextRunDate(),
                template.getLastRunAt(),
                template.getChecklist(),
                labelIds,
                labelResponses,
                template.getCreatedAt(),
                template.getUpdatedAt(),
                taskCount
        );
    }
}
