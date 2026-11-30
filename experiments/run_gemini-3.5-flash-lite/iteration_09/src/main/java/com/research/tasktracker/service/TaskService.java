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
import java.util.Set;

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

    public Task createSubtask(Long parentTaskId, Task subtask) {
        Task parent = taskRepository.findById(parentTaskId)
                .orElseThrow(() -> new RuntimeException("Parent task not found with id: " + parentTaskId));

        validateDeadlineShift(null, subtask.getDueDate());

        subtask.setParentTask(parent);
        subtask.setProject(parent.getProject());
        Task saved = taskRepository.save(subtask);
        auditService.log("CREATE", "Task", saved.getId(), "Created subtask: " + saved.getTitle() + " under parent task " + parentTaskId);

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

        TaskStatus newStatus = taskDetails.getStatus() != null ? taskDetails.getStatus() : task.getStatus();
        if (newStatus == TaskStatus.DONE && task.getStatus() != TaskStatus.DONE) {
            validateBlockersCompleted(task);
        }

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

    public Task addBlocker(Long taskId, Long blockerTaskId) {
        if (taskId.equals(blockerTaskId)) {
            throw new IllegalArgumentException("A task cannot block itself");
        }
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("Task not found with id: " + taskId));
        Task blocker = taskRepository.findById(blockerTaskId)
                .orElseThrow(() -> new RuntimeException("Blocker task not found with id: " + blockerTaskId));

        if (wouldCreateCircularDependency(task, blocker)) {
            throw new IllegalArgumentException("Circular task dependency detected");
        }

        task.getBlockers().add(blocker);
        Task updated = taskRepository.save(task);
        auditService.log("UPDATE", "Task", updated.getId(), "Added blocker task " + blockerTaskId + " to task " + taskId);
        return updated;
    }

    public Task removeBlocker(Long taskId, Long blockerTaskId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("Task not found with id: " + taskId));
        Task blocker = taskRepository.findById(blockerTaskId)
                .orElseThrow(() -> new RuntimeException("Blocker task not found with id: " + blockerTaskId));

        task.getBlockers().remove(blocker);
        Task updated = taskRepository.save(task);
        auditService.log("UPDATE", "Task", updated.getId(), "Removed blocker task " + blockerTaskId + " from task " + taskId);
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

    private void validateBlockersCompleted(Task task) {
        Set<Task> blockers = task.getBlockers();
        if (blockers != null) {
            for (Task blocker : blockers) {
                if (blocker.getStatus() != TaskStatus.DONE) {
                    throw new IllegalStateException("Task cannot be marked as DONE because blocker task '" + blocker.getTitle() + "' (ID: " + blocker.getId() + ") is not DONE");
                }
            }
        }
    }

    private boolean wouldCreateCircularDependency(Task task, Task potentialBlocker) {
        // If 'task' is already in the blocker/blocking graph of 'potentialBlocker', adding it causes a cycle.
        // Specifically, if 'task' depends on 'potentialBlocker', or if 'potentialBlocker' can reach 'task' through existing blockers.
        return canReach(potentialBlocker, task);
    }

    private boolean canReach(Task current, Task target) {
        if (current.equals(target)) {
            return true;
        }
        for (Task blocker : current.getBlockers()) {
            if (canReach(blocker, target)) {
                return true;
            }
        }
        return false;
    }
}
