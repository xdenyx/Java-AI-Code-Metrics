package com.research.tasktracker.service;

import com.research.tasktracker.dto.PagedResponse;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.TaskSpecification;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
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
            "id", "title", "description", "status", "dueDate", "assigneeEmail"
    ));

    private final TaskRepository taskRepository;
    private final ProjectService projectService;
    private final AuditLogService auditLogService;

    @Autowired
    public TaskService(TaskRepository taskRepository, ProjectService projectService, AuditLogService auditLogService) {
        this.taskRepository = taskRepository;
        this.projectService = projectService;
        this.auditLogService = auditLogService;
    }

    public TaskResponse createTask(Long projectId, TaskRequest request) {
        Project project = projectService.findProjectEntityById(projectId);
        TaskStatus status = request.getStatus() != null ? request.getStatus() : TaskStatus.TODO;
        Task task = new Task(
                project,
                request.getTitle(),
                request.getDescription(),
                status,
                request.getDueDate(),
                request.getAssigneeEmail()
        );
        Task saved = taskRepository.save(task);
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    saved.getId(),
                    AuditAction.CREATE,
                    "Created task title='" + saved.getTitle() + "', status=" + saved.getStatus() + ", projectId=" + project.getId()
            );
        }
        return mapToResponse(saved);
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
    public PagedResponse<TaskResponse> searchTasks(
            Long projectId,
            TaskStatus status,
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

        Specification<Task> spec = Specification.where(TaskSpecification.hasProjectId(projectId))
                .and(TaskSpecification.hasStatus(status))
                .and(TaskSpecification.dueDateFrom(dueDateFrom))
                .and(TaskSpecification.dueDateTo(dueDateTo))
                .and(TaskSpecification.keywordContains(keyword))
                .and(TaskSpecification.hasAssigneeEmail(assigneeEmail));

        Page<Task> taskPage = taskRepository.findAll(spec, effectivePageable);
        List<TaskResponse> content = new ArrayList<>();
        for (Task task : taskPage.getContent()) {
            content.add(mapToResponse(task));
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
        Task task = findTaskEntityById(taskId);
        String oldTitle = task.getTitle();
        TaskStatus oldStatus = task.getStatus();
        String oldAssignee = task.getAssigneeEmail();
        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        if (request.getStatus() != null) {
            task.setStatus(request.getStatus());
        }
        task.setDueDate(request.getDueDate());
        task.setAssigneeEmail(request.getAssigneeEmail());
        Task updated = taskRepository.save(task);
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Updated task title from '" + oldTitle + "' to '" + updated.getTitle()
                            + "', status from " + oldStatus + " to " + updated.getStatus()
                            + ", assignee from '" + oldAssignee + "' to '" + updated.getAssigneeEmail() + "'"
            );
        }
        return mapToResponse(updated);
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

    private Task findTaskEntityById(Long taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));
    }

    private TaskResponse mapToResponse(Task task) {
        return new TaskResponse(
                task.getId(),
                task.getProject().getId(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getDueDate(),
                task.getAssigneeEmail()
        );
    }
}
