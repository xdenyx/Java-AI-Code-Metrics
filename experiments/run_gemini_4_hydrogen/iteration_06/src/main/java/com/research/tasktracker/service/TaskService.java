package com.research.tasktracker.service;

import com.research.tasktracker.dto.PagedResponse;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.event.TaskAssignedEvent;
import com.research.tasktracker.event.TaskOverdueEvent;
import com.research.tasktracker.exception.InvalidDeadlineShiftException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.TaskSpecification;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TaskService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> ALLOWED_SORT_FIELDS = new HashSet<>(Arrays.asList(
            "id", "title", "description", "status", "priority", "dueDate", "assigneeEmail"
    ));

    private final TaskRepository taskRepository;
    private final ProjectService projectService;
    private final AuditLogService auditLogService;
    private final ApplicationEventPublisher eventPublisher;

    public TaskService(TaskRepository taskRepository, ProjectService projectService, AuditLogService auditLogService) {
        this(taskRepository, projectService, auditLogService, null);
    }

    @Autowired
    public TaskService(
            TaskRepository taskRepository,
            ProjectService projectService,
            AuditLogService auditLogService,
            ApplicationEventPublisher eventPublisher) {
        this.taskRepository = taskRepository;
        this.projectService = projectService;
        this.auditLogService = auditLogService;
        this.eventPublisher = eventPublisher;
    }

    public TaskResponse createTask(Long projectId, TaskRequest request) {
        Project project = projectService.findProjectEntityById(projectId);
        TaskStatus status = request.getStatus() != null ? request.getStatus() : TaskStatus.TODO;
        TaskPriority priority = request.getPriority() != null ? request.getPriority() : TaskPriority.MEDIUM;
        Task task = new Task(
                project,
                request.getTitle(),
                request.getDescription(),
                status,
                priority,
                request.getDueDate(),
                request.getAssigneeEmail()
        );
        Task saved = taskRepository.save(task);
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    saved.getId(),
                    AuditAction.CREATE,
                    "Created task title='" + saved.getTitle() + "', status=" + saved.getStatus()
                            + ", priority=" + saved.getPriority() + ", projectId=" + project.getId()
            );
        }
        LocalDate today = LocalDate.now();
        if (eventPublisher != null) {
            if (hasText(saved.getAssigneeEmail())) {
                publishTaskAssignedEvent(saved);
            }
            if (isTaskOverdue(saved, today)) {
                publishTaskOverdueEvent(saved);
            }
        }
        return mapToResponse(saved, today);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getTasksByProjectId(Long projectId) {
        projectService.findProjectEntityById(projectId);
        List<Task> tasks = taskRepository.findByProjectId(projectId);
        List<TaskResponse> responses = new ArrayList<>();
        for (Task task : tasks) {
            responses.add(mapToResponse(task));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getOverdueTasks(Long projectId) {
        return getOverdueTasks(projectId, LocalDate.now());
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getOverdueTasks(Long projectId, LocalDate referenceDate) {
        if (projectId != null) {
            projectService.findProjectEntityById(projectId);
        }
        LocalDate effectiveDate = referenceDate != null ? referenceDate : LocalDate.now();
        Specification<Task> spec = Specification.where(TaskSpecification.hasProjectId(projectId))
                .and(TaskSpecification.isOverdue(true, effectiveDate));
        Sort sort = Sort.by("dueDate").ascending().and(Sort.by("id").ascending());
        List<Task> overdueTasks = taskRepository.findAll(spec, sort);
        List<TaskResponse> responses = new ArrayList<>();
        for (Task task : overdueTasks) {
            responses.add(mapToResponse(task, effectiveDate));
        }
        return responses;
    }

    public int checkAndNotifyOverdueTasks() {
        return checkAndNotifyOverdueTasks(LocalDate.now());
    }

    public int checkAndNotifyOverdueTasks(LocalDate referenceDate) {
        LocalDate effectiveDate = referenceDate != null ? referenceDate : LocalDate.now();
        Specification<Task> spec = Specification.where(TaskSpecification.isOverdue(true, effectiveDate));
        Sort sort = Sort.by("dueDate").ascending().and(Sort.by("id").ascending());
        List<Task> overdueTasks = taskRepository.findAll(spec, sort);
        if (eventPublisher != null) {
            for (Task task : overdueTasks) {
                publishTaskOverdueEvent(task);
            }
        }
        return overdueTasks.size();
    }

    @Transactional(readOnly = true)
    public PagedResponse<TaskResponse> searchTasks(
            Long projectId,
            TaskStatus status,
            LocalDate dueDateFrom,
            LocalDate dueDateTo,
            String keyword,
            String assigneeEmail,
            Pageable pageable) {
        return searchTasks(projectId, status, null, null, dueDateFrom, dueDateTo, keyword, assigneeEmail, pageable);
    }

    @Transactional(readOnly = true)
    public PagedResponse<TaskResponse> searchTasks(
            Long projectId,
            TaskStatus status,
            TaskPriority priority,
            Boolean overdue,
            LocalDate dueDateFrom,
            LocalDate dueDateTo,
            String keyword,
            String assigneeEmail,
            Pageable pageable) {

        if (projectId != null) {
            projectService.findProjectEntityById(projectId);
        }

        if (dueDateFrom != null && dueDateTo != null && dueDateFrom.isAfter(dueDateTo)) {
            throw new IllegalArgumentException("dueDateFrom must not be after dueDateTo");
        }

        Pageable effectivePageable = pageable != null
                ? pageable
                : PageRequest.of(0, 20, Sort.by("id").ascending());

        if (effectivePageable.isPaged() && effectivePageable.getPageSize() > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("Page size must not exceed " + MAX_PAGE_SIZE);
        }

        for (Sort.Order order : effectivePageable.getSort()) {
            if (!ALLOWED_SORT_FIELDS.contains(order.getProperty())) {
                throw new IllegalArgumentException("Invalid sort field: " + order.getProperty());
            }
        }

        LocalDate today = LocalDate.now();
        Specification<Task> spec = Specification.where(TaskSpecification.hasProjectId(projectId))
                .and(TaskSpecification.hasStatus(status))
                .and(TaskSpecification.hasPriority(priority))
                .and(TaskSpecification.isOverdue(overdue, today))
                .and(TaskSpecification.dueDateFrom(dueDateFrom))
                .and(TaskSpecification.dueDateTo(dueDateTo))
                .and(TaskSpecification.keywordContains(keyword))
                .and(TaskSpecification.hasAssigneeEmail(assigneeEmail));

        Page<Task> taskPage = taskRepository.findAll(spec, effectivePageable);
        List<TaskResponse> content = new ArrayList<>();
        for (Task task : taskPage.getContent()) {
            content.add(mapToResponse(task, today));
        }

        return new PagedResponse<>(
                content,
                taskPage.getNumber(),
                taskPage.getSize(),
                taskPage.getTotalElements(),
                taskPage.getTotalPages(),
                taskPage.isFirst(),
                taskPage.isLast()
        );
    }

    @Transactional(readOnly = true)
    public TaskResponse getTaskById(Long taskId) {
        Task task = findTaskEntityById(taskId);
        return mapToResponse(task);
    }

    public TaskResponse updateTask(Long taskId, TaskRequest request) {
        return updateTask(taskId, request, LocalDate.now());
    }

    public TaskResponse updateTask(Long taskId, TaskRequest request, LocalDate referenceDate) {
        Task task = findTaskEntityById(taskId);
        String oldTitle = task.getTitle();
        TaskStatus oldStatus = task.getStatus();
        TaskPriority oldPriority = task.getPriority() != null ? task.getPriority() : TaskPriority.MEDIUM;
        LocalDate oldDueDate = task.getDueDate();
        String oldAssignee = task.getAssigneeEmail();

        TaskStatus targetStatus = request.getStatus() != null ? request.getStatus() : oldStatus;
        LocalDate newDueDate = request.getDueDate();
        LocalDate effectiveDate = referenceDate != null ? referenceDate : LocalDate.now();
        boolean wasOverdue = isTaskOverdue(task, effectiveDate);

        validateDeadlineShiftOnUpdate(oldStatus, targetStatus, oldDueDate, newDueDate, effectiveDate);

        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        if (request.getStatus() != null) {
            task.setStatus(request.getStatus());
        }
        if (request.getPriority() != null) {
            task.setPriority(request.getPriority());
        } else if (task.getPriority() == null) {
            task.setPriority(TaskPriority.MEDIUM);
        }
        task.setDueDate(newDueDate);
        task.setAssigneeEmail(request.getAssigneeEmail());
        Task updated = taskRepository.save(task);
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Updated task title from '" + oldTitle + "' to '" + updated.getTitle()
                            + "', status from " + oldStatus + " to " + updated.getStatus()
                            + ", priority from " + oldPriority + " to " + updated.getPriority()
                            + ", dueDate from " + oldDueDate + " to " + updated.getDueDate()
                            + ", assignee from '" + oldAssignee + "' to '" + updated.getAssigneeEmail() + "'"
            );
        }
        if (eventPublisher != null) {
            String newAssignee = updated.getAssigneeEmail();
            if (hasText(newAssignee) && !equalsIgnoreCaseTrimmed(oldAssignee, newAssignee)) {
                publishTaskAssignedEvent(updated);
            }
            if (isTaskOverdue(updated, effectiveDate) && !wasOverdue) {
                publishTaskOverdueEvent(updated);
            }
        }
        return mapToResponse(updated, effectiveDate);
    }

    public TaskResponse updateTaskPriority(Long taskId, TaskPriority priority) {
        if (priority == null) {
            throw new IllegalArgumentException("Priority is required");
        }
        Task task = findTaskEntityById(taskId);
        TaskPriority oldPriority = task.getPriority() != null ? task.getPriority() : TaskPriority.MEDIUM;
        task.setPriority(priority);
        Task updated = taskRepository.save(task);
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Updated task priority from " + oldPriority + " to " + updated.getPriority()
            );
        }
        return mapToResponse(updated);
    }

    public TaskResponse shiftDeadline(Long taskId, LocalDate newDueDate) {
        return shiftDeadline(taskId, newDueDate, LocalDate.now());
    }

    public TaskResponse shiftDeadline(Long taskId, LocalDate newDueDate, LocalDate referenceDate) {
        if (newDueDate == null) {
            throw new InvalidDeadlineShiftException("Due date is required");
        }
        Task task = findTaskEntityById(taskId);
        if (task.getStatus() == TaskStatus.DONE) {
            throw new InvalidDeadlineShiftException("Cannot shift deadline of a completed task");
        }
        LocalDate effectiveDate = referenceDate != null ? referenceDate : LocalDate.now();
        if (newDueDate.isBefore(effectiveDate)) {
            throw new InvalidDeadlineShiftException("Cannot shift deadline to a past date");
        }
        LocalDate oldDueDate = task.getDueDate();
        if (oldDueDate != null && newDueDate.isBefore(oldDueDate)) {
            throw new InvalidDeadlineShiftException("Cannot shift deadline to an earlier date than the current due date");
        }
        task.setDueDate(newDueDate);
        Task updated = taskRepository.save(task);
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Shifted task deadline from " + oldDueDate + " to " + updated.getDueDate()
            );
        }
        return mapToResponse(updated, effectiveDate);
    }

    public TaskResponse assignTask(Long taskId, String assigneeEmail) {
        Task task = findTaskEntityById(taskId);
        String oldAssignee = task.getAssigneeEmail();
        task.setAssigneeEmail(assigneeEmail);
        Task updated = taskRepository.save(task);
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Assigned task from '" + oldAssignee + "' to '" + updated.getAssigneeEmail() + "'"
            );
        }
        if (eventPublisher != null && hasText(updated.getAssigneeEmail())) {
            publishTaskAssignedEvent(updated);
        }
        return mapToResponse(updated);
    }

    public void deleteTask(Long taskId) {
        Task task = findTaskEntityById(taskId);
        String title = task.getTitle();
        taskRepository.delete(task);
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    taskId,
                    AuditAction.DELETE,
                    "Deleted task title='" + title + "'"
            );
        }
    }

    @Transactional(readOnly = true)
    public boolean isTaskOverdue(Task task) {
        return isTaskOverdue(task, LocalDate.now());
    }

    @Transactional(readOnly = true)
    public boolean isTaskOverdue(Task task, LocalDate referenceDate) {
        if (task == null || task.getDueDate() == null || task.getStatus() == TaskStatus.DONE) {
            return false;
        }
        LocalDate effectiveDate = referenceDate != null ? referenceDate : LocalDate.now();
        return task.getDueDate().isBefore(effectiveDate);
    }

    private void publishTaskAssignedEvent(Task task) {
        TaskPriority priority = task.getPriority() != null ? task.getPriority() : TaskPriority.MEDIUM;
        eventPublisher.publishEvent((Object) new TaskAssignedEvent(
                this,
                task.getId(),
                task.getProject().getId(),
                task.getTitle(),
                task.getAssigneeEmail().trim(),
                task.getDueDate(),
                priority,
                LocalDateTime.now()
        ));
    }

    private void publishTaskOverdueEvent(Task task) {
        TaskPriority priority = task.getPriority() != null ? task.getPriority() : TaskPriority.MEDIUM;
        eventPublisher.publishEvent((Object) new TaskOverdueEvent(
                this,
                task.getId(),
                task.getProject().getId(),
                task.getTitle(),
                task.getDueDate(),
                task.getAssigneeEmail(),
                priority,
                task.getStatus(),
                LocalDateTime.now()
        ));
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private boolean equalsIgnoreCaseTrimmed(String a, String b) {
        if (a == null && b == null) {
            return true;
        }
        if (a == null || b == null) {
            return false;
        }
        return a.trim().equalsIgnoreCase(b.trim());
    }

    private void validateDeadlineShiftOnUpdate(
            TaskStatus oldStatus,
            TaskStatus targetStatus,
            LocalDate oldDueDate,
            LocalDate newDueDate,
            LocalDate referenceDate) {
        if (Objects.equals(oldDueDate, newDueDate)) {
            return;
        }
        if (oldStatus == TaskStatus.DONE) {
            throw new InvalidDeadlineShiftException("Cannot shift deadline of a completed task");
        }
        if (oldDueDate != null && newDueDate == null) {
            if (targetStatus != TaskStatus.DONE) {
                throw new InvalidDeadlineShiftException("Cannot remove due date from an active task");
            }
            return;
        }
        if (oldDueDate != null && newDueDate.isBefore(oldDueDate)) {
            throw new InvalidDeadlineShiftException("Cannot shift deadline to an earlier date than the current due date");
        }
        if (oldDueDate == null && newDueDate != null && newDueDate.isBefore(referenceDate)) {
            throw new InvalidDeadlineShiftException("Cannot set deadline to a past date");
        }
    }

    private Task findTaskEntityById(Long taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));
    }

    private TaskResponse mapToResponse(Task task) {
        return mapToResponse(task, LocalDate.now());
    }

    private TaskResponse mapToResponse(Task task, LocalDate referenceDate) {
        TaskPriority priority = task.getPriority() != null ? task.getPriority() : TaskPriority.MEDIUM;
        return new TaskResponse(
                task.getId(),
                task.getProject().getId(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                priority,
                task.getDueDate(),
                task.getAssigneeEmail(),
                isTaskOverdue(task, referenceDate)
        );
    }
}
