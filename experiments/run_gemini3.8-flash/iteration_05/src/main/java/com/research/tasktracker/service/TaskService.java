package com.research.tasktracker.service;

import com.research.tasktracker.dto.AssignTaskRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.specification.TaskSpecification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class TaskService {

    private final TaskRepository taskRepository;
    private final ProjectService projectService;
    private final AuditLogService auditLogService;

    public TaskService(TaskRepository taskRepository, ProjectService projectService, AuditLogService auditLogService) {
        this.taskRepository = taskRepository;
        this.projectService = projectService;
        this.auditLogService = auditLogService;
    }

    public TaskResponse createTask(Long projectId, TaskRequest request) {
        Project project = projectService.findProjectEntity(projectId);
        Task task = new Task();
        task.setProject(project);
        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        task.setStatus(request.getStatus() != null ? request.getStatus() : TaskStatus.TODO);
        task.setPriority(request.getPriority() != null ? request.getPriority() : TaskPriority.MEDIUM);
        task.setDueDate(request.getDueDate());
        task.setAssigneeEmail(request.getAssigneeEmail());
        Task saved = taskRepository.save(task);
        auditLogService.log("Task", saved.getId(), "CREATE", "Created task: " + saved.getTitle() + " in project id: " + projectId);
        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getTasksByProjectId(Long projectId) {
        projectService.findProjectEntity(projectId);
        List<Task> tasks = taskRepository.findByProjectId(projectId);
        List<TaskResponse> responses = new ArrayList<TaskResponse>();
        for (Task task : tasks) {
            responses.add(mapToResponse(task));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getTasksByProjectId(Long projectId, TaskStatus status, LocalDate dueDateFrom, LocalDate dueDateTo, String keyword) {
        return getTasksByProjectId(projectId, status, null, dueDateFrom, dueDateTo, keyword, null);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getTasksByProjectId(Long projectId, TaskStatus status, TaskPriority priority, LocalDate dueDateFrom, LocalDate dueDateTo, String keyword, Boolean overdue) {
        if (dueDateFrom != null && dueDateTo != null && dueDateFrom.isAfter(dueDateTo)) {
            throw new IllegalArgumentException("Due date from cannot be after due date to");
        }
        projectService.findProjectEntity(projectId);
        Specification<Task> spec = TaskSpecification.filterTasks(projectId, status, priority, dueDateFrom, dueDateTo, keyword, null, overdue);
        List<Task> tasks = taskRepository.findAll(spec);
        List<TaskResponse> responses = new ArrayList<TaskResponse>();
        for (Task task : tasks) {
            responses.add(mapToResponse(task));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public Page<TaskResponse> searchTasks(Long projectId, TaskStatus status, LocalDate dueDateFrom, LocalDate dueDateTo, String keyword, String assigneeEmail, Pageable pageable) {
        return searchTasks(projectId, status, null, dueDateFrom, dueDateTo, keyword, assigneeEmail, null, pageable);
    }

    @Transactional(readOnly = true)
    public Page<TaskResponse> searchTasks(Long projectId, TaskStatus status, TaskPriority priority, LocalDate dueDateFrom, LocalDate dueDateTo, String keyword, String assigneeEmail, Boolean overdue, Pageable pageable) {
        if (dueDateFrom != null && dueDateTo != null && dueDateFrom.isAfter(dueDateTo)) {
            throw new IllegalArgumentException("Due date from cannot be after due date to");
        }
        if (projectId != null) {
            projectService.findProjectEntity(projectId);
        }
        Specification<Task> spec = TaskSpecification.filterTasks(projectId, status, priority, dueDateFrom, dueDateTo, keyword, assigneeEmail, overdue);
        Page<Task> taskPage = taskRepository.findAll(spec, pageable);
        return taskPage.map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public TaskResponse getTaskById(Long taskId) {
        Task task = findTaskEntity(taskId);
        return mapToResponse(task);
    }

    public TaskResponse updateTask(Long taskId, TaskRequest request) {
        Task task = findTaskEntity(taskId);

        LocalDate oldDueDate = task.getDueDate();
        LocalDate newDueDate = request.getDueDate();
        boolean dueDateChanging = (oldDueDate != null && newDueDate != null && !oldDueDate.isEqual(newDueDate))
                || (oldDueDate != null && newDueDate == null && task.getStatus() == TaskStatus.DONE)
                || (oldDueDate == null && newDueDate != null && task.getStatus() == TaskStatus.DONE);

        if (dueDateChanging) {
            validateDeadlineShift(task, newDueDate);
        }

        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        if (request.getStatus() != null) {
            task.setStatus(request.getStatus());
        }
        if (request.getPriority() != null) {
            task.setPriority(request.getPriority());
        }
        task.setDueDate(request.getDueDate());
        if (request.getAssigneeEmail() != null) {
            task.setAssigneeEmail(request.getAssigneeEmail());
        }
        Task updated = taskRepository.save(task);
        auditLogService.log("Task", updated.getId(), "UPDATE", "Updated task: " + updated.getTitle() + " status: " + updated.getStatus());
        return mapToResponse(updated);
    }

    public TaskResponse shiftDeadline(Long taskId, LocalDate newDueDate) {
        Task task = findTaskEntity(taskId);
        validateDeadlineShift(task, newDueDate);
        task.setDueDate(newDueDate);
        Task updated = taskRepository.save(task);
        auditLogService.log("Task", updated.getId(), "SHIFT_DEADLINE", "Shifted deadline of task: " + updated.getTitle() + " to: " + newDueDate);
        return mapToResponse(updated);
    }

    public void validateDeadlineShift(Task task, LocalDate newDueDate) {
        if (newDueDate == null) {
            throw new IllegalArgumentException("New deadline cannot be null");
        }
        if (task.getStatus() == TaskStatus.DONE) {
            throw new IllegalArgumentException("Cannot shift deadline for a completed task");
        }
        if (newDueDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Cannot shift deadline to a date in the past");
        }
        if (task.getDueDate() != null && newDueDate.isEqual(task.getDueDate())) {
            throw new IllegalArgumentException("New deadline must be different from current deadline");
        }
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getOverdueTasks() {
        List<Task> allTasks = taskRepository.findAll();
        List<TaskResponse> overdueTasks = new ArrayList<TaskResponse>();
        for (Task task : allTasks) {
            if (task.isOverdue()) {
                overdueTasks.add(mapToResponse(task));
            }
        }
        return overdueTasks;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getOverdueTasksByProjectId(Long projectId) {
        projectService.findProjectEntity(projectId);
        List<Task> tasks = taskRepository.findByProjectId(projectId);
        List<TaskResponse> overdueTasks = new ArrayList<TaskResponse>();
        for (Task task : tasks) {
            if (task.isOverdue()) {
                overdueTasks.add(mapToResponse(task));
            }
        }
        return overdueTasks;
    }

    public void deleteTask(Long taskId) {
        Task task = findTaskEntity(taskId);
        Long id = task.getId();
        String title = task.getTitle();
        taskRepository.delete(task);
        auditLogService.log("Task", id, "DELETE", "Deleted task: " + title);
    }

    public TaskResponse assignTask(Long taskId, AssignTaskRequest request) {
        Task task = findTaskEntity(taskId);
        task.setAssigneeEmail(request.getEmail());
        Task updated = taskRepository.save(task);
        auditLogService.log("Task", updated.getId(), "ASSIGN", "Assigned task to: " + request.getEmail());
        return mapToResponse(updated);
    }

    public Task findTaskEntity(Long taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));
    }

    public TaskResponse mapToResponse(Task task) {
        Long projectId = task.getProject() != null ? task.getProject().getId() : null;
        return new TaskResponse(
                task.getId(),
                projectId,
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getPriority() != null ? task.getPriority() : TaskPriority.MEDIUM,
                task.getDueDate(),
                task.getAssigneeEmail(),
                task.isOverdue()
        );
    }
}
