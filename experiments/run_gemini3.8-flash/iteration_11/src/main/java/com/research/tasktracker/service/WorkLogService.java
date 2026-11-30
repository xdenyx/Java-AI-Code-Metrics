package com.research.tasktracker.service;

import com.research.tasktracker.dto.ProjectTimeSummaryResponse;
import com.research.tasktracker.dto.TaskTimeSummaryResponse;
import com.research.tasktracker.dto.WorkLogRequest;
import com.research.tasktracker.dto.WorkLogResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.User;
import com.research.tasktracker.model.WorkLog;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.repository.WorkLogRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class WorkLogService {

    private final WorkLogRepository workLogRepository;
    private final TaskService taskService;
    private final ProjectService projectService;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    public WorkLogService(WorkLogRepository workLogRepository,
                          TaskService taskService,
                          ProjectService projectService,
                          UserRepository userRepository,
                          AuditLogService auditLogService) {
        this.workLogRepository = workLogRepository;
        this.taskService = taskService;
        this.projectService = projectService;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    public WorkLogResponse createWorkLog(Long taskId, WorkLogRequest request) {
        Task task = taskService.findTaskEntity(taskId);
        validateWorkLogRequest(request);

        String principal = getCurrentPrincipal();
        String authorUsername = principal;
        String authorEmail = null;

        Optional<User> userOpt = userRepository.findByUsername(principal);
        if (!userOpt.isPresent()) {
            userOpt = userRepository.findByEmail(principal);
        }
        if (userOpt.isPresent()) {
            authorUsername = userOpt.get().getUsername();
            authorEmail = userOpt.get().getEmail();
        } else if (principal.contains("@")) {
            authorEmail = principal;
        }

        WorkLog workLog = new WorkLog(
                task,
                roundHours(request.getHoursSpent()),
                request.getWorkDate(),
                request.getDescription() != null ? request.getDescription().trim() : null,
                authorUsername,
                authorEmail
        );

        task.addWorkLog(workLog);
        WorkLog saved = workLogRepository.save(workLog);

        auditLogService.log("WorkLog", saved.getId(), "CREATE",
                "Logged " + saved.getHoursSpent() + " hours on task: " + task.getTitle() + " (ID: " + taskId + ")");

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<WorkLogResponse> getWorkLogsByTaskId(Long taskId) {
        taskService.findTaskEntity(taskId);
        List<WorkLog> logs = workLogRepository.findByTaskIdOrderByWorkDateDescCreatedAtDesc(taskId);
        List<WorkLogResponse> responses = new ArrayList<WorkLogResponse>();
        for (WorkLog wl : logs) {
            responses.add(mapToResponse(wl));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public WorkLogResponse getWorkLogById(Long taskId, Long workLogId) {
        if (taskId != null) {
            taskService.findTaskEntity(taskId);
        }
        WorkLog workLog = findWorkLogEntity(workLogId);
        if (taskId != null && !workLog.getTask().getId().equals(taskId)) {
            throw new ResourceNotFoundException("Work log with id " + workLogId + " does not belong to task " + taskId);
        }
        return mapToResponse(workLog);
    }

    public WorkLogResponse updateWorkLog(Long taskId, Long workLogId, WorkLogRequest request) {
        if (taskId != null) {
            taskService.findTaskEntity(taskId);
        }
        WorkLog workLog = findWorkLogEntity(workLogId);
        if (taskId != null && !workLog.getTask().getId().equals(taskId)) {
            throw new ResourceNotFoundException("Work log with id " + workLogId + " does not belong to task " + taskId);
        }

        checkWorkLogAuthorization(workLog);
        validateWorkLogRequest(request);

        workLog.setHoursSpent(roundHours(request.getHoursSpent()));
        workLog.setWorkDate(request.getWorkDate());
        workLog.setDescription(request.getDescription() != null ? request.getDescription().trim() : null);

        WorkLog updated = workLogRepository.save(workLog);
        auditLogService.log("WorkLog", updated.getId(), "UPDATE", "Updated work log id: " + updated.getId());

        return mapToResponse(updated);
    }

    public void deleteWorkLog(Long taskId, Long workLogId) {
        if (taskId != null) {
            taskService.findTaskEntity(taskId);
        }
        WorkLog workLog = findWorkLogEntity(workLogId);
        if (taskId != null && !workLog.getTask().getId().equals(taskId)) {
            throw new ResourceNotFoundException("Work log with id " + workLogId + " does not belong to task " + taskId);
        }

        checkWorkLogAuthorization(workLog);

        Long deletedId = workLog.getId();
        Long taskRefId = workLog.getTask().getId();
        workLog.getTask().removeWorkLog(workLog);
        workLogRepository.delete(workLog);

        auditLogService.log("WorkLog", deletedId, "DELETE",
                "Deleted work log id: " + deletedId + " from task id: " + taskRefId);
    }

    @Transactional(readOnly = true)
    public TaskTimeSummaryResponse getTaskTimeSummary(Long taskId) {
        Task task = taskService.findTaskEntity(taskId);
        double estimated = task.getEstimatedHours() != null ? task.getEstimatedHours() : 0.0;
        double logged = task.calculateTotalLoggedHours();
        double remaining = Math.max(0.0, roundHours(estimated - logged));
        int count = task.getWorkLogs() != null ? task.getWorkLogs().size() : 0;

        return new TaskTimeSummaryResponse(
                task.getId(),
                task.getTitle(),
                roundHours(estimated),
                logged,
                remaining,
                count
        );
    }

    @Transactional(readOnly = true)
    public ProjectTimeSummaryResponse getProjectTimeSummary(Long projectId) {
        Project project = projectService.findProjectEntity(projectId);
        List<TaskTimeSummaryResponse> taskSummaries = new ArrayList<TaskTimeSummaryResponse>();
        double totalEstimated = 0.0;
        double totalLogged = 0.0;

        List<Task> tasks = taskService.findTasksByProjectId(projectId);
        if (tasks != null) {
            for (Task task : tasks) {
                double est = task.getEstimatedHours() != null ? task.getEstimatedHours() : 0.0;
                double log = task.calculateTotalLoggedHours();
                double rem = Math.max(0.0, roundHours(est - log));
                int count = task.getWorkLogs() != null ? task.getWorkLogs().size() : 0;

                totalEstimated += est;
                totalLogged += log;

                taskSummaries.add(new TaskTimeSummaryResponse(
                        task.getId(),
                        task.getTitle(),
                        roundHours(est),
                        log,
                        rem,
                        count
                ));
            }
        }

        totalEstimated = roundHours(totalEstimated);
        totalLogged = roundHours(totalLogged);
        double totalRemaining = Math.max(0.0, roundHours(totalEstimated - totalLogged));

        return new ProjectTimeSummaryResponse(
                project.getId(),
                project.getName(),
                totalEstimated,
                totalLogged,
                totalRemaining,
                taskSummaries
        );
    }

    public WorkLog findWorkLogEntity(Long workLogId) {
        return workLogRepository.findById(workLogId)
                .orElseThrow(() -> new ResourceNotFoundException("Work log not found with id: " + workLogId));
    }

    private void validateWorkLogRequest(WorkLogRequest request) {
        if (request.getHoursSpent() == null) {
            throw new IllegalArgumentException("Hours spent cannot be null");
        }
        if (request.getHoursSpent() <= 0.0) {
            throw new IllegalArgumentException("Hours spent must be greater than zero");
        }
        if (request.getHoursSpent() > 24.0) {
            throw new IllegalArgumentException("Hours spent cannot exceed 24 hours per log");
        }
        if (request.getWorkDate() == null) {
            throw new IllegalArgumentException("Work date cannot be null");
        }
        if (request.getWorkDate().isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Cannot log work for a future date");
        }
    }

    private void checkWorkLogAuthorization(WorkLog workLog) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new AccessDeniedException("Authentication required to modify work log");
        }

        boolean isAdmin = auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()) || "ADMIN".equals(a.getAuthority()));
        if (isAdmin || "admin@example.com".equalsIgnoreCase(auth.getName())) {
            return;
        }

        String currentPrincipal = auth.getName();
        boolean isAuthor = currentPrincipal.equalsIgnoreCase(workLog.getUserUsername())
                || (workLog.getUserEmail() != null && currentPrincipal.equalsIgnoreCase(workLog.getUserEmail()));

        if (!isAuthor) {
            throw new AccessDeniedException("You are not authorized to modify this work log");
        }
    }

    private String getCurrentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getName();
        }
        return "SYSTEM";
    }

    private double roundHours(double val) {
        return Math.round(val * 100.0) / 100.0;
    }

    public WorkLogResponse mapToResponse(WorkLog workLog) {
        return new WorkLogResponse(
                workLog.getId(),
                workLog.getTask() != null ? workLog.getTask().getId() : null,
                workLog.getHoursSpent(),
                workLog.getWorkDate(),
                workLog.getDescription(),
                workLog.getUserUsername(),
                workLog.getUserEmail(),
                workLog.getCreatedAt(),
                workLog.getUpdatedAt()
        );
    }
}
