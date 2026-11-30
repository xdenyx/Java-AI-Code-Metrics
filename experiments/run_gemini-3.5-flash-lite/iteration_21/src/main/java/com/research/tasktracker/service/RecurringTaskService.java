package com.research.tasktracker.service;

import com.research.tasktracker.model.*;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.RecurringTaskTemplateRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
public class RecurringTaskService {

    private final RecurringTaskTemplateRepository templateRepository;
    private final ProjectRepository projectRepository;
    private final TaskService taskService;
    private final ProjectService projectService;
    private final AuditService auditService;

    public RecurringTaskService(RecurringTaskTemplateRepository templateRepository,
                                ProjectRepository projectRepository,
                                TaskService taskService,
                                ProjectService projectService,
                                AuditService auditService) {
        this.templateRepository = templateRepository;
        this.projectRepository = projectRepository;
        this.taskService = taskService;
        this.projectService = projectService;
        this.auditService = auditService;
    }

    public List<RecurringTaskTemplate> getTemplatesByProjectId(Long projectId) {
        if (!projectRepository.existsById(projectId)) {
            throw new RuntimeException("Project not found with id: " + projectId);
        }
        validateProjectMembership(projectId);
        return templateRepository.findByProjectId(projectId);
    }

    public Optional<RecurringTaskTemplate> getTemplateById(Long templateId) {
        Optional<RecurringTaskTemplate> templateOpt = templateRepository.findById(templateId);
        if (templateOpt.isPresent() && templateOpt.get().getProject() != null) {
            validateProjectMembership(templateOpt.get().getProject().getId());
        }
        return templateOpt;
    }

    public RecurringTaskTemplate createTemplate(Long projectId, RecurringTaskTemplate template) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new RuntimeException("Project not found with id: " + projectId));

        validateProjectMembership(projectId);
        if (!isCurrentUserAdmin() && !projectService.isUserMaintainerOrOwner(projectId, getCurrentUserEmail())) {
            throw new SecurityException("Unauthorized to create recurring task templates in this project");
        }

        template.setProject(project);
        RecurringTaskTemplate saved = templateRepository.save(template);
        auditService.log("CREATE", "RecurringTaskTemplate", saved.getId(), "Created recurring task template: " + saved.getTitle());
        return saved;
    }

    public RecurringTaskTemplate updateTemplate(Long templateId, RecurringTaskTemplate templateDetails) {
        RecurringTaskTemplate template = templateRepository.findById(templateId)
                .orElseThrow(() -> new RuntimeException("Template not found with id: " + templateId));

        Long projectId = template.getProject().getId();
        validateProjectMembership(projectId);
        if (!isCurrentUserAdmin() && !projectService.isUserMaintainerOrOwner(projectId, getCurrentUserEmail())) {
            throw new SecurityException("Unauthorized to update recurring task templates in this project");
        }

        template.setTitle(templateDetails.getTitle());
        template.setDescription(templateDetails.getDescription());
        template.setPriority(templateDetails.getPriority());
        template.setAssigneeEmail(templateDetails.getAssigneeEmail());
        template.setEstimatedHours(templateDetails.getEstimatedHours());
        template.setFrequency(templateDetails.getFrequency());
        template.setNextTriggerDate(templateDetails.getNextTriggerDate());
        template.setEndDate(templateDetails.getEndDate());
        template.setActive(templateDetails.isActive());

        RecurringTaskTemplate updated = templateRepository.save(template);
        auditService.log("UPDATE", "RecurringTaskTemplate", updated.getId(), "Updated recurring task template: " + updated.getTitle());
        return updated;
    }

    public void deleteTemplate(Long templateId) {
        RecurringTaskTemplate template = templateRepository.findById(templateId)
                .orElseThrow(() -> new RuntimeException("Template not found with id: " + templateId));

        Long projectId = template.getProject().getId();
        validateProjectMembership(projectId);
        if (!isCurrentUserAdmin() && !projectService.isUserMaintainerOrOwner(projectId, getCurrentUserEmail())) {
            throw new SecurityException("Unauthorized to delete recurring task templates in this project");
        }

        templateRepository.delete(template);
        auditService.log("DELETE", "RecurringTaskTemplate", templateId, "Deleted recurring task template with id: " + templateId);
    }

    @Transactional
    public int processDueRecurringTasks(LocalDate currentDate) {
        List<RecurringTaskTemplate> dueTemplates = templateRepository.findByActiveTrueAndNextTriggerDateLessThanEqual(currentDate);
        int instantiatedCount = 0;

        for (RecurringTaskTemplate template : dueTemplates) {
            if (template.getEndDate() != null && currentDate.isAfter(template.getEndDate())) {
                template.setActive(false);
                templateRepository.save(template);
                continue;
            }

            // Instantiate new task
            Task newTask = new Task();
            newTask.setTitle(template.getTitle());
            newTask.setDescription(template.getDescription());
            newTask.setStatus(TaskStatus.TODO);
            newTask.setPriority(template.getPriority() != null ? template.getPriority() : TaskPriority.MEDIUM);
            newTask.setAssigneeEmail(template.getAssigneeEmail());
            newTask.setEstimatedHours(template.getEstimatedHours());
            newTask.setDueDate(currentDate.plusDays(7)); // Default 7 day horizon

            taskService.createTask(template.getProject().getId(), newTask);
            instantiatedCount++;

            // Calculate next trigger date
            LocalDate nextTrigger = calculateNextTriggerDate(template.getNextTriggerDate(), template.getFrequency());
            if (template.getEndDate() != null && nextTrigger.isAfter(template.getEndDate())) {
                template.setActive(false);
            }
            template.setNextTriggerDate(nextTrigger);
            templateRepository.save(template);

            auditService.log("TRIGGER", "RecurringTaskTemplate", template.getId(), "Instantiated task from recurring template: " + template.getTitle());
        }

        return instantiatedCount;
    }

    private LocalDate calculateNextTriggerDate(LocalDate currentTrigger, RecurrenceFrequency frequency) {
        if (frequency == RecurrenceFrequency.DAILY) {
            return currentTrigger.plusDays(1);
        } else if (frequency == RecurrenceFrequency.WEEKLY) {
            return currentTrigger.plusWeeks(1);
        } else if (frequency == RecurrenceFrequency.MONTHLY) {
            return currentTrigger.plusMonths(1);
        }
        return currentTrigger.plusDays(1);
    }

    private void validateProjectMembership(Long projectId) {
        if (isCurrentUserAdmin()) {
            return;
        }
        String email = getCurrentUserEmail();
        if (!projectService.isUserMemberOfProject(projectId, email)) {
            throw new SecurityException("User is not an accepted member of this project");
        }
    }

    private boolean isCurrentUserAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getAuthorities() != null) {
            return auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ADMIN"));
        }
        return false;
    }

    private String getCurrentUserEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getName() != null && !auth.getName().equals("anonymousUser")) {
            return auth.getName();
        }
        return "system@research.com";
    }
}
