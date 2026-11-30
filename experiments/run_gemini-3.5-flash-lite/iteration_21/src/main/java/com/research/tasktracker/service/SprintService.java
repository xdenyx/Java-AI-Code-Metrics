package com.research.tasktracker.service;

import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class SprintService {

    private final SprintRepository sprintRepository;
    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final ProjectService projectService;
    private final AuditService auditService;

    public SprintService(SprintRepository sprintRepository, ProjectRepository projectRepository,
                         TaskRepository taskRepository, ProjectService projectService, AuditService auditService) {
        this.sprintRepository = sprintRepository;
        this.projectRepository = projectRepository;
        this.taskRepository = taskRepository;
        this.projectService = projectService;
        this.auditService = auditService;
    }

    public List<Sprint> getSprintsByProjectId(Long projectId) {
        if (!projectRepository.existsById(projectId)) {
            throw new RuntimeException("Project not found with id: " + projectId);
        }
        validateProjectMembership(projectId);
        return sprintRepository.findByProjectId(projectId);
    }

    public Optional<Sprint> getSprintById(Long id) {
        Optional<Sprint> sprintOpt = sprintRepository.findById(id);
        if (sprintOpt.isPresent() && sprintOpt.get().getProject() != null) {
            validateProjectMembership(sprintOpt.get().getProject().getId());
        }
        return sprintOpt;
    }

    public Sprint createSprint(Long projectId, Sprint sprint) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new RuntimeException("Project not found with id: " + projectId));

        validateProjectMembership(projectId);
        validateSprintDates(sprint);

        SprintStatus targetStatus = sprint.getStatus() != null ? sprint.getStatus() : SprintStatus.PLANNED;
        if (targetStatus == SprintStatus.ACTIVE) {
            checkForActiveSprintConflict(projectId, null);
        }

        sprint.setProject(project);
        sprint.setStatus(targetStatus);
        Sprint saved = sprintRepository.save(sprint);
        auditService.log("CREATE", "Sprint", saved.getId(), "Created sprint: " + saved.getName() + " in project " + projectId);
        return saved;
    }

    public Sprint updateSprint(Long id, Sprint sprintDetails) {
        Sprint sprint = sprintRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Sprint not found with id: " + id));

        if (sprint.getProject() != null) {
            validateProjectMembership(sprint.getProject().getId());
        }

        SprintStatus newStatus = sprintDetails.getStatus() != null ? sprintDetails.getStatus() : sprint.getStatus();
        if (newStatus == SprintStatus.ACTIVE && sprint.getStatus() != SprintStatus.ACTIVE) {
            checkForActiveSprintConflict(sprint.getProject().getId(), id);
        }

        sprint.setName(sprintDetails.getName());
        sprint.setDescription(sprintDetails.getDescription());
        sprint.setStartDate(sprintDetails.getStartDate());
        sprint.setEndDate(sprintDetails.getEndDate());

        if (sprintDetails.getStatus() != null) {
            if (sprint.getStatus() != SprintStatus.COMPLETED && sprintDetails.getStatus() == SprintStatus.COMPLETED) {
                // Complete sprint and move unfinished tasks to backlog
                completeSprint(sprint);
            } else {
                sprint.setStatus(sprintDetails.getStatus());
            }
        }

        Sprint updated = sprintRepository.save(sprint);
        auditService.log("UPDATE", "Sprint", updated.getId(), "Updated sprint: " + updated.getName());
        return updated;
    }

    public void deleteSprint(Long id) {
        Sprint sprint = sprintRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Sprint not found with id: " + id));

        if (sprint.getProject() != null) {
            validateProjectMembership(sprint.getProject().getId());
        }

        // Unassign tasks from sprint before deletion
        List<Task> sprintTasks = taskRepository.findByProjectId(sprint.getProject().getId());
        for (Task task : sprintTasks) {
            if (task.getSprint() != null && task.getSprint().getId().equals(id)) {
                task.setSprint(null);
                taskRepository.save(task);
            }
        }

        sprintRepository.delete(sprint);
        auditService.log("DELETE", "Sprint", id, "Deleted sprint with id: " + id);
    }

    public Task assignTaskToSprint(Long sprintId, Long taskId) {
        Sprint sprint = sprintRepository.findById(sprintId)
                .orElseThrow(() -> new RuntimeException("Sprint not found with id: " + sprintId));
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("Task not found with id: " + taskId));

        if (sprint.getProject() != null) {
            validateProjectMembership(sprint.getProject().getId());
        }
        if (task.getProject() != null && !task.getProject().getId().equals(sprint.getProject().getId())) {
            throw new IllegalArgumentException("Task and sprint must belong to the same project");
        }

        task.setSprint(sprint);
        Task updated = taskRepository.save(task);
        auditService.log("UPDATE", "Task", updated.getId(), "Assigned task " + taskId + " to sprint " + sprintId);
        return updated;
    }

    public Task removeTaskFromSprint(Long taskId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("Task not found with id: " + taskId));

        if (task.getProject() != null) {
            validateProjectMembership(task.getProject().getId());
        }

        task.setSprint(null);
        Task updated = taskRepository.save(task);
        auditService.log("UPDATE", "Task", updated.getId(), "Removed task " + taskId + " from sprint");
        return updated;
    }

    private void completeSprint(Sprint sprint) {
        sprint.setStatus(SprintStatus.COMPLETED);
        List<Task> tasks = taskRepository.findByProjectId(sprint.getProject().getId());
        for (Task task : tasks) {
            if (task.getSprint() != null && task.getSprint().getId().equals(sprint.getId())) {
                if (task.getStatus() != TaskStatus.DONE) {
                    task.setSprint(null); // Move unfinished task to backlog
                    taskRepository.save(task);
                }
            }
        }
    }

    private void checkForActiveSprintConflict(Long projectId, Long excludeSprintId) {
        List<Sprint> activeSprints = sprintRepository.findByProjectIdAndStatus(projectId, SprintStatus.ACTIVE);
        for (Sprint active : activeSprints) {
            if (excludeSprintId == null || !active.getId().equals(excludeSprintId)) {
                throw new IllegalStateException("Another sprint is already active in this project");
            }
        }
    }

    private void validateSprintDates(Sprint sprint) {
        if (sprint.getStartDate() != null && sprint.getEndDate() != null && sprint.getEndDate().isBefore(sprint.getStartDate())) {
            throw new IllegalArgumentException("Sprint end date cannot be earlier than start date");
        }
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
