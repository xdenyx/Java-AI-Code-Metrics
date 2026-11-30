package com.research.tasktracker.service;

import com.research.tasktracker.dto.RecurringRunResponse;
import com.research.tasktracker.dto.RecurringTaskTemplateRequest;
import com.research.tasktracker.dto.RecurringTaskTemplateResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.RecurrenceType;
import com.research.tasktracker.model.RecurringTaskTemplate;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.RecurringTaskTemplateRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class RecurringTaskTemplateService {

    private final RecurringTaskTemplateRepository templateRepository;
    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final MembershipService membershipService;

    public RecurringTaskTemplateService(RecurringTaskTemplateRepository templateRepository,
                                        ProjectRepository projectRepository,
                                        TaskRepository taskRepository,
                                        MembershipService membershipService) {
        this.templateRepository = templateRepository;
        this.projectRepository = projectRepository;
        this.taskRepository = taskRepository;
        this.membershipService = membershipService;
    }

    public RecurringTaskTemplateResponse create(Long projectId, RecurringTaskTemplateRequest request) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
        membershipService.requireAccess(projectId);
        validateRequest(request, true);

        RecurringTaskTemplate template = new RecurringTaskTemplate();
        template.setProject(project);
        applyBaseFields(template, request);
        LocalDate start = request.getStartDate() == null ? LocalDate.now() : request.getStartDate();
        template.setStartDate(start);
        template.setNextRunDate(start);
        template.setActive(request.getActive() == null ? true : request.getActive().booleanValue());
        RecurringTaskTemplate saved = templateRepository.save(template);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<RecurringTaskTemplateResponse> findByProject(Long projectId) {
        projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
        membershipService.requireAccess(projectId);
        List<RecurringTaskTemplate> templates = templateRepository.findByProjectIdOrderByIdAsc(projectId);
        List<RecurringTaskTemplateResponse> responses = new ArrayList<>();
        for (RecurringTaskTemplate template : templates) {
            responses.add(toResponse(template));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public RecurringTaskTemplateResponse findById(Long id) {
        RecurringTaskTemplate template = getOrThrow(id);
        membershipService.requireAccess(projectIdOf(template));
        return toResponse(template);
    }

    public RecurringTaskTemplateResponse update(Long id, RecurringTaskTemplateRequest request) {
        RecurringTaskTemplate template = getOrThrow(id);
        membershipService.requireAccess(projectIdOf(template));
        validateRequest(request, false);

        applyBaseFields(template, request);
        if (request.getRecurrenceType() != null) {
            template.setRecurrenceType(request.getRecurrenceType());
        }
        if (request.getStartDate() != null) {
            template.setStartDate(request.getStartDate());
            template.setNextRunDate(request.getStartDate());
        }
        if (request.getActive() != null) {
            template.setActive(request.getActive().booleanValue());
        }
        RecurringTaskTemplate saved = templateRepository.save(template);
        return toResponse(saved);
    }

    public void delete(Long id) {
        RecurringTaskTemplate template = getOrThrow(id);
        membershipService.requireAccess(projectIdOf(template));
        templateRepository.delete(template);
    }

    public RecurringRunResponse trigger(Long id) {
        RecurringTaskTemplate template = getOrThrow(id);
        Long projectId = projectIdOf(template);
        membershipService.requireAccess(projectId);

        Task created = instantiate(template);
        RecurringRunResponse response = new RecurringRunResponse();
        response.setProjectId(projectId);
        response.setTriggeredCount(1);
        List<Long> ids = new ArrayList<>();
        ids.add(created.getId());
        response.setCreatedTaskIds(ids);
        return response;
    }

    public RecurringRunResponse runDueForProject(Long projectId) {
        projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
        membershipService.requireAccess(projectId);

        List<RecurringTaskTemplate> due = templateRepository
                .findByProjectIdAndActiveTrueAndNextRunDateLessThanEqualOrderByNextRunDateAsc(
                        projectId, LocalDate.now());
        List<Long> ids = new ArrayList<>();
        for (RecurringTaskTemplate template : due) {
            Task created = instantiate(template);
            ids.add(created.getId());
        }
        RecurringRunResponse response = new RecurringRunResponse();
        response.setProjectId(projectId);
        response.setTriggeredCount(ids.size());
        response.setCreatedTaskIds(ids);
        return response;
    }

    private void applyBaseFields(RecurringTaskTemplate template, RecurringTaskTemplateRequest request) {
        template.setTitle(request.getTitle().trim());
        template.setDescription(request.getDescription());
        template.setPriority(request.getPriority() == null ? TaskPriority.MEDIUM : request.getPriority());
        template.setEstimatedHours(request.getEstimatedHours());
        template.setAssigneeEmail(request.getAssigneeEmail());
        if (request.getRecurrenceType() != null) {
            template.setRecurrenceType(request.getRecurrenceType());
        }
        if (request.getChecklist() != null) {
            template.setChecklist(request.getChecklist());
        }
    }

    private void validateRequest(RecurringTaskTemplateRequest request, boolean requireRecurrence) {
        if (request == null) {
            throw new IllegalArgumentException("Recurring task template request must not be null");
        }
        if (request.getTitle() == null || request.getTitle().trim().isEmpty()) {
            throw new IllegalArgumentException("Title must not be blank");
        }
        if (requireRecurrence && request.getRecurrenceType() == null) {
            throw new IllegalArgumentException("Recurrence type is required");
        }
    }

    private Task instantiate(RecurringTaskTemplate template) {
        Task task = new Task();
        task.setProject(template.getProject());
        task.setTitle(template.getTitle());
        task.setDescription(template.getDescription());
        task.setStatus(TaskStatus.TODO);
        task.setPriority(template.getPriority() == null ? TaskPriority.MEDIUM : template.getPriority());
        task.setEstimatedHours(template.getEstimatedHours());
        task.setAssigneeEmail(template.getAssigneeEmail());
        task.setDueDate(template.getNextRunDate());
        Task saved = taskRepository.save(task);

        template.setNextRunDate(advance(template.getNextRunDate(), template.getRecurrenceType()));
        template.setLastTriggeredAt(LocalDateTime.now());
        templateRepository.save(template);
        return saved;
    }

    private LocalDate advance(LocalDate current, RecurrenceType type) {
        LocalDate base = current == null ? LocalDate.now() : current;
        if (type == RecurrenceType.DAILY) {
            return base.plusDays(1);
        }
        if (type == RecurrenceType.WEEKLY) {
            return base.plusWeeks(1);
        }
        if (type == RecurrenceType.MONTHLY) {
            return base.plusMonths(1);
        }
        return base.plusDays(1);
    }

    private Long projectIdOf(RecurringTaskTemplate template) {
        return template.getProject() == null ? null : template.getProject().getId();
    }

    private RecurringTaskTemplate getOrThrow(Long id) {
        return templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recurring task template not found with id: " + id));
    }

    private RecurringTaskTemplateResponse toResponse(RecurringTaskTemplate template) {
        RecurringTaskTemplateResponse response = new RecurringTaskTemplateResponse();
        response.setId(template.getId());
        response.setProjectId(projectIdOf(template));
        response.setTitle(template.getTitle());
        response.setDescription(template.getDescription());
        response.setPriority(template.getPriority());
        response.setEstimatedHours(template.getEstimatedHours());
        response.setAssigneeEmail(template.getAssigneeEmail());
        response.setChecklist(template.getChecklist());
        response.setRecurrenceType(template.getRecurrenceType());
        response.setStartDate(template.getStartDate());
        response.setNextRunDate(template.getNextRunDate());
        response.setActive(template.isActive());
        response.setLastTriggeredAt(template.getLastTriggeredAt());
        response.setCreatedAt(template.getCreatedAt());
        return response;
    }
}
