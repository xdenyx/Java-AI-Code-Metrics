package com.research.tasktracker.service;

import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.dto.TaskTemplateRequest;
import com.research.tasktracker.dto.TaskTemplateResponse;
import com.research.tasktracker.dto.TemplateRunResponse;
import com.research.tasktracker.dto.TemplateTriggerResponse;
import com.research.tasktracker.model.RecurrenceFrequency;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskTemplate;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskTemplateRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class TaskTemplateService {

    public static final int MAX_CHECKLIST_ITEMS = 20;

    private final TaskTemplateRepository templates;
    private final ProjectRepository projects;
    private final TaskService taskService;
    private final MembershipService membership;
    private final AuditService auditService;

    public TaskTemplateService(TaskTemplateRepository templates, ProjectRepository projects,
                               TaskService taskService, MembershipService membership,
                               AuditService auditService) {
        this.templates = templates;
        this.projects = projects;
        this.taskService = taskService;
        this.membership = membership;
        this.auditService = auditService;
    }

    public static LocalDate advance(RecurrenceFrequency frequency, LocalDate date) {
        switch (frequency) {
            case DAILY:
                return date.plusDays(1);
            case WEEKLY:
                return date.plusWeeks(1);
            default:
                return date.plusMonths(1);
        }
    }

    @Transactional
    public TaskTemplateResponse create(Long projectId, TaskTemplateRequest request) {
        requireProject(projectId);
        membership.requireOwnerOrAdmin(projectId);
        TaskTemplate t = new TaskTemplate();
        t.setProjectId(projectId);
        t.setCreatedBy(auditService.currentPrincipal());
        apply(t, request);
        t.setNextRunDate(request.getStartDate() == null ? LocalDate.now() : request.getStartDate());
        t.setActive(request.getActive() == null || request.getActive());
        TaskTemplate saved = templates.save(t);
        auditService.record("TaskTemplate", saved.getId(), "CREATE",
                "projectId=" + projectId + ", name=" + saved.getName());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<TaskTemplateResponse> list(Long projectId) {
        requireProject(projectId);
        List<TaskTemplateResponse> result = new ArrayList<>();
        for (TaskTemplate t : templates.findByProjectIdOrderByIdAsc(projectId)) {
            result.add(toResponse(t));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public TaskTemplateResponse get(Long projectId, Long id) {
        return toResponse(getTemplate(projectId, id));
    }

    @Transactional
    public TaskTemplateResponse update(Long projectId, Long id, TaskTemplateRequest request) {
        TaskTemplate t = getTemplate(projectId, id);
        membership.requireOwnerOrAdmin(projectId);
        apply(t, request);
        if (request.getStartDate() != null) {
            t.setNextRunDate(request.getStartDate());
        }
        if (request.getActive() != null) {
            t.setActive(request.getActive());
        }
        TaskTemplate saved = templates.save(t);
        auditService.record("TaskTemplate", saved.getId(), "UPDATE", "name=" + saved.getName());
        return toResponse(saved);
    }

    @Transactional
    public void delete(Long projectId, Long id) {
        TaskTemplate t = getTemplate(projectId, id);
        membership.requireOwnerOrAdmin(projectId);
        templates.delete(t);
        auditService.record("TaskTemplate", id, "DELETE", "name=" + t.getName());
    }

    /**
     * Manually instantiates a task from the template without changing its schedule.
     */
    @Transactional
    public TemplateTriggerResponse trigger(Long projectId, Long id) {
        return trigger(projectId, id, LocalDate.now());
    }

    @Transactional
    public TemplateTriggerResponse trigger(Long projectId, Long id, LocalDate today) {
        TaskTemplate t = getTemplate(projectId, id);
        membership.requireOwnerOrAdmin(projectId);
        if (!t.isActive()) {
            throw new InvalidRequestException("Template is inactive");
        }
        return generate(t, today);
    }

    /**
     * Instantiates tasks for all active templates that are due and advances their schedule.
     */
    @Transactional
    public TemplateRunResponse runDue(Long projectId) {
        return runDue(projectId, LocalDate.now());
    }

    @Transactional
    public TemplateRunResponse runDue(Long projectId, LocalDate today) {
        requireProject(projectId);
        membership.requireOwnerOrAdmin(projectId);
        TemplateRunResponse response = new TemplateRunResponse();
        response.setProjectId(projectId);
        List<TaskTemplate> due = templates
                .findByProjectIdAndActiveTrueAndNextRunDateLessThanEqualOrderByIdAsc(projectId, today);
        for (TaskTemplate t : due) {
            TemplateTriggerResponse r = generate(t, today);
            LocalDate next = t.getNextRunDate();
            int guard = 0;
            while (!next.isAfter(today) && guard++ < 100000) {
                next = advance(t.getFrequency(), next);
            }
            t.setNextRunDate(next);
            templates.save(t);
            r.setNextRunDate(next);
            response.getTaskIds().add(r.getTaskId());
        }
        response.setGenerated(response.getTaskIds().size());
        return response;
    }

    private TemplateTriggerResponse generate(TaskTemplate t, LocalDate today) {
        TaskRequest tr = new TaskRequest();
        tr.setTitle(t.getTitle());
        tr.setDescription(t.getDescription());
        tr.setPriority(t.getPriority());
        if (t.getDueOffsetDays() != null) {
            tr.setDueDate(today.plusDays(t.getDueOffsetDays()));
        }
        TaskResponse created = taskService.create(t.getProjectId(), tr);
        String email = t.getAssigneeEmail();
        if (email != null && !email.trim().isEmpty()) {
            taskService.assign(created.getId(), email);
        }
        TemplateTriggerResponse response = new TemplateTriggerResponse();
        response.setTemplateId(t.getId());
        response.setTaskId(created.getId());
        for (String item : t.getChecklist()) {
            TaskRequest sub = new TaskRequest();
            sub.setTitle(item);
            sub.setPriority(t.getPriority());
            TaskResponse subCreated = taskService.createSubtask(created.getId(), sub);
            response.getChecklistTaskIds().add(subCreated.getId());
        }
        t.setLastRunAt(LocalDateTime.now());
        templates.save(t);
        response.setNextRunDate(t.getNextRunDate());
        auditService.record("TaskTemplate", t.getId(), "TRIGGER", "taskId=" + created.getId());
        return response;
    }

    private void apply(TaskTemplate t, TaskTemplateRequest r) {
        String name = r.getName() == null ? "" : r.getName().trim();
        String title = r.getTitle() == null ? "" : r.getTitle().trim();
        if (name.isEmpty() || name.length() > 255) {
            throw new InvalidRequestException("name must be 1-255 characters");
        }
        if (title.isEmpty() || title.length() > 255) {
            throw new InvalidRequestException("title must be 1-255 characters");
        }
        if (r.getFrequency() == null) {
            throw new InvalidRequestException("frequency is required");
        }
        if (r.getDescription() != null && r.getDescription().length() > 1000) {
            throw new InvalidRequestException("description must be at most 1000 characters");
        }
        Integer offset = r.getDueOffsetDays();
        if (offset != null && (offset < 0 || offset > 365)) {
            throw new InvalidRequestException("dueOffsetDays must be between 0 and 365");
        }
        String email = r.getAssigneeEmail() == null ? null : r.getAssigneeEmail().trim();
        if (email != null && email.isEmpty()) {
            email = null;
        }
        if (email != null && !email.matches("^[^@\\s]+@[^@\\s]+$")) {
            throw new InvalidRequestException("assigneeEmail must be valid");
        }
        List<String> items = new ArrayList<>();
        if (r.getChecklist() != null) {
            if (r.getChecklist().size() > MAX_CHECKLIST_ITEMS) {
                throw new InvalidRequestException("checklist must contain at most "
                        + MAX_CHECKLIST_ITEMS + " items");
            }
            for (String item : r.getChecklist()) {
                String s = item == null ? "" : item.trim();
                if (s.isEmpty() || s.length() > 255) {
                    throw new InvalidRequestException("checklist items must be 1-255 characters");
                }
                items.add(s);
            }
        }
        t.setName(name);
        t.setTitle(title);
        t.setDescription(r.getDescription());
        t.setPriority(r.getPriority() == null ? TaskPriority.MEDIUM : r.getPriority());
        t.setFrequency(r.getFrequency());
        t.setAssigneeEmail(email);
        t.setDueOffsetDays(offset);
        t.getChecklist().clear();
        t.getChecklist().addAll(items);
    }

    private TaskTemplate getTemplate(Long projectId, Long id) {
        requireProject(projectId);
        TaskTemplate t = templates.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task template not found with id " + id));
        if (!projectId.equals(t.getProjectId())) {
            throw new ResourceNotFoundException("Task template not found with id " + id);
        }
        return t;
    }

    private void requireProject(Long projectId) {
        if (!projects.existsById(projectId)) {
            throw new ResourceNotFoundException("Project not found with id " + projectId);
        }
    }

    private TaskTemplateResponse toResponse(TaskTemplate t) {
        TaskTemplateResponse r = new TaskTemplateResponse();
        r.setId(t.getId());
        r.setProjectId(t.getProjectId());
        r.setName(t.getName());
        r.setTitle(t.getTitle());
        r.setDescription(t.getDescription());
        r.setPriority(t.getPriority());
        r.setFrequency(t.getFrequency());
        r.setAssigneeEmail(t.getAssigneeEmail());
        r.setDueOffsetDays(t.getDueOffsetDays());
        r.setNextRunDate(t.getNextRunDate());
        r.setActive(t.isActive());
        r.setLastRunAt(t.getLastRunAt());
        r.setChecklist(new ArrayList<>(t.getChecklist()));
        return r;
    }
}
