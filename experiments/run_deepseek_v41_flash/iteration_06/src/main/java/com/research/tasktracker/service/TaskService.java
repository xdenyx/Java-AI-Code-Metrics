package com.research.tasktracker.service;

import com.research.tasktracker.dto.AssigneeRequest;
import com.research.tasktracker.dto.PageResponse;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.dto.TaskSearchCriteria;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.mapper.DtoMapper;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.event.TaskAssignedEvent;
import com.research.tasktracker.model.event.TaskOverdueEvent;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.specification.TaskSpecifications;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
@Transactional
public class TaskService {

    public static final String AUDIT_ENTITY_TYPE = "TASK";

    private static final Set<String> ALLOWED_SORT_FIELDS =
            new HashSet<>(Arrays.asList("id", "title", "status", "dueDate", "assigneeEmail", "priority"));
    private static final int MAX_PAGE_SIZE = 100;

    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;

    private AuditLogService auditLogService;

    private ApplicationEventPublisher eventPublisher;

    public TaskService(TaskRepository taskRepository, ProjectRepository projectRepository) {
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
    }

    @Autowired(required = false)
    public void setAuditLogService(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @Autowired(required = false)
    public void setEventPublisher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> findAll() {
        return DtoMapper.toTaskResponses(taskRepository.findAll());
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> findByProjectId(Long projectId) {
        return DtoMapper.toTaskResponses(taskRepository.findByProjectId(projectId));
    }

    @Transactional(readOnly = true)
    public TaskResponse findById(Long id) {
        Task task = getTaskOrThrow(id);
        return DtoMapper.toTaskResponse(task);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> findOverdueTasks() {
        List<Task> tasks = taskRepository.findByDueDateBeforeAndStatusNot(LocalDate.now(), TaskStatus.DONE);
        return DtoMapper.toTaskResponses(tasks);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> findByPriority(TaskPriority priority) {
        if (priority == null) {
            throw new IllegalArgumentException("Priority must not be null");
        }
        return DtoMapper.toTaskResponses(taskRepository.findByPriority(priority));
    }

    public TaskResponse create(Long projectId, TaskRequest request) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
        Task task = new Task();
        task.setProject(project);
        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        task.setStatus(request.getStatus() == null ? TaskStatus.TODO : request.getStatus());
        task.setPriority(request.getPriority() == null ? TaskPriority.MEDIUM : request.getPriority());
        task.setDueDate(request.getDueDate());
        Task saved = taskRepository.save(task);
        recordAudit(saved.getId(), AuditAction.CREATE, "Task created: " + saved.getTitle());
        return DtoMapper.toTaskResponse(saved);
    }

    public TaskResponse update(Long id, TaskRequest request) {
        Task task = getTaskOrThrow(id);
        validateDeadlineShift(task, request.getDueDate());
        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        if (request.getStatus() != null) {
            task.setStatus(request.getStatus());
        }
        if (request.getPriority() != null) {
            task.setPriority(request.getPriority());
        }
        task.setDueDate(request.getDueDate());
        Task saved = taskRepository.save(task);
        recordAudit(saved.getId(), AuditAction.UPDATE, "Task updated: " + saved.getTitle());
        return DtoMapper.toTaskResponse(saved);
    }

    public void delete(Long id) {
        Task task = getTaskOrThrow(id);
        taskRepository.delete(task);
        recordAudit(id, AuditAction.DELETE, "Task deleted: " + task.getTitle());
    }

    public TaskResponse assignTask(Long id, AssigneeRequest request) {
        Task task = getTaskOrThrow(id);
        task.setAssigneeEmail(request.getEmail());
        Task saved = taskRepository.save(task);
        recordAudit(saved.getId(), AuditAction.ASSIGN, "Task assigned to " + request.getEmail());
        publishTaskAssigned(saved, request.getEmail());
        return DtoMapper.toTaskResponse(saved);
    }

    public TaskResponse assignTask(Long id, String email) {
        AssigneeRequest request = new AssigneeRequest(email);
        return assignTask(id, request);
    }

    public int publishOverdueTaskEvents() {
        List<Task> overdueTasks = taskRepository.findByDueDateBeforeAndStatusNot(LocalDate.now(), TaskStatus.DONE);
        int publishedCount = 0;
        for (Task task : overdueTasks) {
            publishTaskOverdue(task);
            publishedCount++;
        }
        return publishedCount;
    }

    @Transactional(readOnly = true)
    public PageResponse<TaskResponse> search(TaskSearchCriteria criteria) {
        TaskSearchCriteria effective = criteria == null ? new TaskSearchCriteria() : criteria;

        if (effective.getPage() < 0) {
            throw new IllegalArgumentException("Page must not be negative");
        }
        if (effective.getSize() < 1 || effective.getSize() > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("Size must be between 1 and " + MAX_PAGE_SIZE);
        }
        if (effective.getDueDateFrom() != null && effective.getDueDateTo() != null
                && effective.getDueDateFrom().isAfter(effective.getDueDateTo())) {
            throw new IllegalArgumentException("dueDateFrom must not be after dueDateTo");
        }

        String sortBy = effective.getSortBy() == null || effective.getSortBy().trim().isEmpty()
                ? "id"
                : effective.getSortBy().trim();
        if (!ALLOWED_SORT_FIELDS.contains(sortBy)) {
            throw new IllegalArgumentException("Invalid sortBy field: " + sortBy);
        }

        String sortDirInput = effective.getSortDir() == null || effective.getSortDir().trim().isEmpty()
                ? "asc"
                : effective.getSortDir().trim();
        Sort.Direction direction;
        try {
            direction = Sort.Direction.fromString(sortDirInput);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid sortDir: " + sortDirInput);
        }

        Pageable pageable = PageRequest.of(effective.getPage(), effective.getSize(), Sort.by(direction, sortBy));

        List<Specification<Task>> specifications = new ArrayList<>();
        if (effective.getStatus() != null) {
            specifications.add(TaskSpecifications.hasStatus(effective.getStatus()));
        }
        if (effective.getDueDateFrom() != null) {
            specifications.add(TaskSpecifications.dueDateFrom(effective.getDueDateFrom()));
        }
        if (effective.getDueDateTo() != null) {
            specifications.add(TaskSpecifications.dueDateTo(effective.getDueDateTo()));
        }
        if (effective.getKeyword() != null && !effective.getKeyword().trim().isEmpty()) {
            specifications.add(TaskSpecifications.keywordMatches(effective.getKeyword()));
        }

        Specification<Task> combined = null;
        for (Specification<Task> specification : specifications) {
            combined = (combined == null) ? specification : combined.and(specification);
        }

        Page<Task> page = combined == null
                ? taskRepository.findAll(pageable)
                : taskRepository.findAll(combined, pageable);

        List<TaskResponse> content = DtoMapper.toTaskResponses(page.getContent());
        return PageResponse.of(content, page);
    }

    private void validateDeadlineShift(Task task, LocalDate newDueDate) {
        LocalDate currentDueDate = task.getDueDate();
        boolean changed = !Objects.equals(currentDueDate, newDueDate);
        if (!changed) {
            return;
        }
        if (task.getStatus() == TaskStatus.DONE) {
            throw new IllegalArgumentException("Cannot change the deadline of a completed task");
        }
        if (newDueDate != null && newDueDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Cannot shift deadline to a past date: " + newDueDate);
        }
    }

    private Task getTaskOrThrow(Long id) {
        return taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + id));
    }

    private void recordAudit(Long entityId, AuditAction action, String details) {
        if (auditLogService != null) {
            auditLogService.record(AUDIT_ENTITY_TYPE, entityId, action, details);
        }
    }

    private void publishTaskAssigned(Task task, String assigneeEmail) {
        if (eventPublisher == null) {
            return;
        }
        eventPublisher.publishEvent(new TaskAssignedEvent(task.getId(), task.getTitle(), assigneeEmail));
    }

    private void publishTaskOverdue(Task task) {
        if (eventPublisher == null) {
            return;
        }
        eventPublisher.publishEvent(new TaskOverdueEvent(
                task.getId(), task.getTitle(), task.getDueDate(), task.getAssigneeEmail()));
    }
}
