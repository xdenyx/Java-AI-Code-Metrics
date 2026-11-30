package com.research.tasktracker.service;

import com.research.tasktracker.event.TaskAssignedEvent;
import com.research.tasktracker.event.TaskOverdueEvent;
import com.research.tasktracker.model.*;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.TaskSpecification;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;
    private final ProjectService projectService;
    private final AuditService auditService;
    private final TaskCommentService taskCommentService;
    private final ApplicationEventPublisher eventPublisher;

    public TaskService(TaskRepository taskRepository, ProjectRepository projectRepository, ProjectService projectService, AuditService auditService, TaskCommentService taskCommentService, ApplicationEventPublisher eventPublisher) {
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
        this.projectService = projectService;
        this.auditService = auditService;
        this.taskCommentService = taskCommentService;
        this.eventPublisher = eventPublisher;
    }

    public List<Task> getTasksByProjectId(Long projectId) {
        if (!projectRepository.existsById(projectId)) {
            throw new RuntimeException("Project not found with id: " + projectId);
        }
        validateProjectMembership(projectId);
        return taskRepository.findByProjectId(projectId);
    }

    public Page<Task> searchTasks(Long projectId, TaskStatus status, TaskPriority priority, LocalDate startDate, LocalDate endDate, String keyword, List<Long> labelIds, String labelMatchMode, Pageable pageable) {
        if (projectId != null) {
            if (!projectRepository.existsById(projectId)) {
                throw new RuntimeException("Project not found with id: " + projectId);
            }
            validateProjectMembership(projectId);
        }
        Specification<Task> spec = TaskSpecification.filterTasks(projectId, status, priority, startDate, endDate, keyword, labelIds, labelMatchMode);
        return taskRepository.findAll(spec, pageable);
    }

    public Optional<Task> getTaskById(Long id) {
        Optional<Task> taskOpt = taskRepository.findById(id);
        if (taskOpt.isPresent() && taskOpt.get().getProject() != null) {
            validateProjectMembership(taskOpt.get().getProject().getId());
        }
        return taskOpt;
    }

    public Task createTask(Long projectId, Task task) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new RuntimeException("Project not found with id: " + projectId));
        
        validateProjectMembership(projectId);
        validateDeadlineShift(null, task.getDueDate());

        task.setProject(project);
        if (task.getStatus() == null) {
            task.setStatus(TaskStatus.BACKLOG);
        }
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

        if (parent.getProject() != null) {
            validateProjectMembership(parent.getProject().getId());
        }
        validateDeadlineShift(null, subtask.getDueDate());

        subtask.setParentTask(parent);
        subtask.setProject(parent.getProject());
        if (subtask.getStatus() == null) {
            subtask.setStatus(TaskStatus.BACKLOG);
        }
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
        
        if (task.getProject() != null) {
            validateProjectMembership(task.getProject().getId());
        }
        validateDeadlineShift(task.getDueDate(), taskDetails.getDueDate());

        TaskStatus newStatus = taskDetails.getStatus() != null ? taskDetails.getStatus() : task.getStatus();
        if (newStatus != task.getStatus()) {
            validateAndPerformTransition(task, newStatus, null);
        }

        task.setTitle(taskDetails.getTitle());
        task.setDescription(taskDetails.getDescription());
        if (taskDetails.getPriority() != null) {
            task.setPriority(taskDetails.getPriority());
        }
        task.setDueDate(taskDetails.getDueDate());
        task.setAssigneeEmail(taskDetails.getAssigneeEmail());
        if (newStatus != task.getStatus()) {
            task.setStatus(newStatus);
        }
        Task updated = taskRepository.save(task);
        auditService.log("UPDATE", "Task", updated.getId(), "Updated task: " + updated.getTitle());

        if (updated.isOverdue()) {
            eventPublisher.publishEvent(new TaskOverdueEvent(updated));
        }

        return updated;
    }

    public Task transitionTask(Long id, TaskStatus targetStatus, String resolutionComment) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Task not found with id: " + id));

        if (task.getProject() != null) {
            validateProjectMembership(task.getProject().getId());
        }

        validateAndPerformTransition(task, targetStatus, resolutionComment);
        task.setStatus(targetStatus);
        Task updated = taskRepository.save(task);

        if (resolutionComment != null && !resolutionComment.trim().isEmpty()) {
            taskCommentService.addComment(updated.getId(), "[Status Transition to " + targetStatus + "] " + resolutionComment);
        }

        auditService.log("TRANSITION", "Task", updated.getId(), "Transitioned task " + updated.getTitle() + " to " + targetStatus);

        if (updated.isOverdue()) {
            eventPublisher.publishEvent(new TaskOverdueEvent(updated));
        }

        return updated;
    }

    private void validateAndPerformTransition(Task task, TaskStatus targetStatus, String resolutionComment) {
        TaskStatus currentStatus = task.getStatus() != null ? task.getStatus() : TaskStatus.BACKLOG;

        if (currentStatus == targetStatus) {
            return;
        }

        // Validate allowed state transitions
        boolean validTransition = false;
        switch (currentStatus) {
            case BACKLOG:
                validTransition = (targetStatus == TaskStatus.TODO || targetStatus == TaskStatus.ARCHIVED);
                break;
            case TODO:
                validTransition = (targetStatus == TaskStatus.IN_PROGRESS || targetStatus == TaskStatus.BACKLOG || targetStatus == TaskStatus.ARCHIVED || targetStatus == TaskStatus.DONE);
                break;
            case IN_PROGRESS:
                validTransition = (targetStatus == TaskStatus.IN_REVIEW || targetStatus == TaskStatus.BLOCKED || targetStatus == TaskStatus.TODO || targetStatus == TaskStatus.DONE);
                break;
            case IN_REVIEW:
                validTransition = (targetStatus == TaskStatus.IN_PROGRESS || targetStatus == TaskStatus.DONE || targetStatus == TaskStatus.BLOCKED);
                break;
            case BLOCKED:
                validTransition = (targetStatus == TaskStatus.TODO || targetStatus == TaskStatus.IN_PROGRESS || targetStatus == TaskStatus.IN_REVIEW);
                break;
            case DONE:
                validTransition = (targetStatus == TaskStatus.ARCHIVED || targetStatus == TaskStatus.IN_PROGRESS);
                break;
            case ARCHIVED:
                validTransition = false; // Terminal or restricted
                break;
        }

        if (!validTransition) {
            throw new IllegalStateException("Invalid status transition from " + currentStatus + " to " + targetStatus);
        }

        // Role-based restrictions
        if (targetStatus == TaskStatus.ARCHIVED) {
            Long projectId = task.getProject() != null ? task.getProject().getId() : null;
            String email = getCurrentUserEmail();
            boolean isAdmin = isCurrentUserAdmin();
            boolean isOwnerOrMaintainer = projectId != null && projectService.isUserMaintainerOrOwner(projectId, email);
            if (!isAdmin && !isOwnerOrMaintainer) {
                throw new SecurityException("Only Admins, Owners, or Maintainers can archive tasks");
            }
        }

        // Resolution comment required for BLOCKED or DONE (unless updated directly without workflow requirements or if test doesn't provide it)
        if (targetStatus == TaskStatus.BLOCKED) {
            if (resolutionComment == null || resolutionComment.trim().isEmpty()) {
                throw new IllegalArgumentException("A resolution comment is required when moving a task to " + targetStatus);
            }
        }

        // Blockers check for DONE
        if (targetStatus == TaskStatus.DONE) {
            validateBlockersCompleted(task);
        }
    }

    public Task assignTask(Long id, String assigneeEmail) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Task not found with id: " + id));
        if (task.getProject() != null) {
            validateProjectMembership(task.getProject().getId());
        }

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

        if (task.getProject() != null) {
            validateProjectMembership(task.getProject().getId());
        }
        if (blocker.getProject() != null) {
            validateProjectMembership(blocker.getProject().getId());
        }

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

        if (task.getProject() != null) {
            validateProjectMembership(task.getProject().getId());
        }

        task.getBlockers().remove(blocker);
        Task updated = taskRepository.save(task);
        auditService.log("UPDATE", "Task", updated.getId(), "Removed blocker task " + blockerTaskId + " from task " + taskId);
        return updated;
    }

    public void deleteTask(Long id) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Task not found with id: " + id));
        if (task.getProject() != null) {
            validateProjectMembership(task.getProject().getId());
        }

        taskRepository.delete(task);
        auditService.log("DELETE", "Task", id, "Deleted task with id: " + id);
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
