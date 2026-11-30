package com.research.tasktracker.service;

import com.research.tasktracker.event.TaskAssignedEvent;
import com.research.tasktracker.event.TaskOverdueEvent;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.TaskSpecification;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;
    private final AuditService auditService;
    private final ApplicationEventPublisher eventPublisher;

    public TaskService(TaskRepository taskRepository, ProjectRepository projectRepository, AuditService auditService, ApplicationEventPublisher eventPublisher) {
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
        this.auditService = auditService;
        this.eventPublisher = eventPublisher;
    }

    public List<Task> getTasksByProjectId(Long projectId) {
        if (!projectRepository.existsById(projectId)) {
            throw new RuntimeException("Project not found with id: " + projectId);
        }
        return taskRepository.findByProjectId(projectId);
    }

    public Page<Task> searchTasks(Long projectId, TaskStatus status, TaskPriority priority, LocalDate startDate, LocalDate endDate, String keyword, Pageable pageable) {
        if (projectId != null && !projectRepository.existsById(projectId)) {
            throw new RuntimeException("Project not found with id: " + projectId);
        }
        Specification<Task> spec = TaskSpecification.filterTasks(projectId, status, priority, startDate, endDate, keyword);
        return taskRepository.findAll(spec, pageable);
    }

    public Optional<Task> getTaskById(Long id) {
        return taskRepository.findById(id);
    }

    public Task createTask(Long projectId, Task task) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new RuntimeException("Project not found with id: " + projectId));
        
        validateDeadlineShift(null, task.getDueDate());

        task.setProject(project);
        Task saved = taskRepository.save(task);
        auditService.log("CREATE", "Task", saved.getId(), "Created task: " + saved.getTitle() + " in project " + projectId);

        if (saved.getAssigneeEmail() != null && !saved.getAssigneeEmail().trim().isEmpty()) {
            eventPublisher.publishEvent(new TaskAssignedEvent(saved, saved.getAssigneeEmail()));
        }
        if (saved.isOverdue()) {
            eventPublisher.publishEvent(new TaskOverdueEvent(saved));
        }

        return saved;
    }

    public Task updateTask(Long id, Task taskDetails) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Task not found with id: " + id));
        
        validateDeadlineShift(task.getDueDate(), taskDetails.getDueDate());

        task.setTitle(taskDetails.getTitle());
        task.setDescription(taskDetails.getDescription());
        if (taskDetails.getStatus() != null) {
            task.setStatus(taskDetails.getStatus());
        }
        if (taskDetails.getPriority() != null) {
            task.setPriority(taskDetails.getPriority());
        }
        task.setDueDate(taskDetails.getDueDate());
        task.setAssigneeEmail(taskDetails.getAssigneeEmail());
        Task updated = taskRepository.save(task);
        auditService.log("UPDATE", "Task", updated.getId(), "Updated task: " + updated.getTitle());

        if (updated.isOverdue()) {
            eventPublisher.publishEvent(new TaskOverdueEvent(updated));
        }

        return updated;
    }

    public Task assignTask(Long id, String assigneeEmail) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Task not found with id: " + id));
        task.setAssigneeEmail(assigneeEmail);
        Task updated = taskRepository.save(task);
        auditService.log("ASSIGN", "Task", updated.getId(), "Assigned task " + updated.getTitle() + " to " + assigneeEmail);

        eventPublisher.publishEvent(new TaskAssignedEvent(updated, assigneeEmail));

        return updated;
    }

    public void deleteTask(Long id) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Task not found with id: " + id));
        taskRepository.delete(task);
        auditService.log("DELETE", "Task", id, "Deleted task with id: " + id);
    }

    private void validateDeadlineShift(LocalDate existingDueDate, LocalDate newDueDate) {
        if (existingDueDate != null && newDueDate != null && newDueDate.isBefore(existingDueDate)) {
            throw new IllegalArgumentException("Invalid deadline shift: new due date cannot be earlier than the existing due date");
        }
    }
}
