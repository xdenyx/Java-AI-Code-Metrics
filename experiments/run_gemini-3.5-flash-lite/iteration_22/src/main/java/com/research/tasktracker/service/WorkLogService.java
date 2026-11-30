package com.research.tasktracker.service;

import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.WorkLog;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.WorkLogRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class WorkLogService {

    private final WorkLogRepository workLogRepository;
    private final TaskRepository taskRepository;
    private final ProjectService projectService;
    private final AuditService auditService;

    public WorkLogService(WorkLogRepository workLogRepository, TaskRepository taskRepository, ProjectService projectService, AuditService auditService) {
        this.workLogRepository = workLogRepository;
        this.taskRepository = taskRepository;
        this.projectService = projectService;
        this.auditService = auditService;
    }

    public List<WorkLog> getWorkLogsByTaskId(Long taskId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("Task not found with id: " + taskId));
        if (task.getProject() != null) {
            validateProjectMembership(task.getProject().getId());
        }
        return workLogRepository.findByTaskId(taskId);
    }

    public Optional<WorkLog> getWorkLogById(Long id) {
        return workLogRepository.findById(id);
    }

    public WorkLog addWorkLog(Long taskId, double hoursSpent, LocalDate workDate, String description) {
        if (hoursSpent < 0) {
            throw new IllegalArgumentException("Hours spent cannot be negative");
        }
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("Task not found with id: " + taskId));

        if (task.getProject() != null) {
            validateProjectMembership(task.getProject().getId());
        }

        String authorEmail = getCurrentUserEmail();
        WorkLog workLog = new WorkLog(task, authorEmail, hoursSpent, workDate, description);
        WorkLog saved = workLogRepository.save(workLog);

        auditService.log("CREATE", "WorkLog", saved.getId(), "Logged " + hoursSpent + " hours on task " + taskId);
        return saved;
    }

    public WorkLog updateWorkLog(Long workLogId, double hoursSpent, LocalDate workDate, String description) {
        if (hoursSpent < 0) {
            throw new IllegalArgumentException("Hours spent cannot be negative");
        }
        WorkLog workLog = workLogRepository.findById(workLogId)
                .orElseThrow(() -> new RuntimeException("Work log not found with id: " + workLogId));

        if (workLog.getTask() != null && workLog.getTask().getProject() != null) {
            validateProjectMembership(workLog.getTask().getProject().getId());
        }

        String currentUser = getCurrentUserEmail();
        boolean isAdmin = isCurrentUserAdmin();
        if (!workLog.getAuthorEmail().equals(currentUser) && !isAdmin) {
            throw new SecurityException("Unauthorized to edit this work log");
        }

        workLog.setHoursSpent(hoursSpent);
        if (workDate != null) {
            workLog.setWorkDate(workDate);
        }
        workLog.setDescription(description);
        WorkLog updated = workLogRepository.save(workLog);

        auditService.log("UPDATE", "WorkLog", updated.getId(), "Updated work log " + workLogId);
        return updated;
    }

    public void deleteWorkLog(Long workLogId) {
        WorkLog workLog = workLogRepository.findById(workLogId)
                .orElseThrow(() -> new RuntimeException("Work log not found with id: " + workLogId));

        if (workLog.getTask() != null && workLog.getTask().getProject() != null) {
            validateProjectMembership(workLog.getTask().getProject().getId());
        }

        String currentUser = getCurrentUserEmail();
        boolean isAdmin = isCurrentUserAdmin();
        if (!workLog.getAuthorEmail().equals(currentUser) && !isAdmin) {
            throw new SecurityException("Unauthorized to delete this work log");
        }

        workLogRepository.delete(workLog);
        auditService.log("DELETE", "WorkLog", workLogId, "Deleted work log " + workLogId);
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

    private String getCurrentUserEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getName() != null && !auth.getName().equals("anonymousUser")) {
            return auth.getName();
        }
        return "system@research.com";
    }

    private boolean isCurrentUserAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getAuthorities() != null) {
            return auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ADMIN"));
        }
        return false;
    }
}
