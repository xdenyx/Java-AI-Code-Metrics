package com.research.tasktracker.service;

import com.research.tasktracker.dto.ProjectTimeSummaryResponse;
import com.research.tasktracker.dto.TaskTimeSummaryResponse;
import com.research.tasktracker.dto.WorkLogRequest;
import com.research.tasktracker.dto.WorkLogResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.User;
import com.research.tasktracker.model.WorkLog;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.repository.WorkLogRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class WorkLogService {

    private final WorkLogRepository workLogRepository;
    private final TaskRepository taskRepository;
    private final ProjectService projectService;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    @Autowired
    public WorkLogService(
            WorkLogRepository workLogRepository,
            TaskRepository taskRepository,
            ProjectService projectService,
            UserRepository userRepository,
            AuditLogService auditLogService) {
        this.workLogRepository = workLogRepository;
        this.taskRepository = taskRepository;
        this.projectService = projectService;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    public WorkLogResponse addWorkLog(Long taskId, WorkLogRequest request, String authorEmail) {
        return addWorkLog(taskId, request, authorEmail, LocalDate.now());
    }

    public WorkLogResponse addWorkLog(Long taskId, WorkLogRequest request, String authorEmail, LocalDate referenceDate) {
        if (authorEmail == null || authorEmail.trim().isEmpty()) {
            throw new IllegalArgumentException("Author email is required");
        }
        validateWorkLogRequest(request, referenceDate);

        Task task = findTaskById(taskId);
        String normalizedAuthorEmail = authorEmail.trim();
        String authorName = resolveAuthorName(normalizedAuthorEmail);

        WorkLog workLog = new WorkLog(
                task,
                normalizedAuthorEmail,
                authorName,
                request.getSpentHours(),
                request.getWorkDate(),
                request.getDescription().trim()
        );
        WorkLog saved = workLogRepository.save(workLog);
        if (task.getWorkLogs() != null) {
            task.getWorkLogs().add(saved);
        }

        if (auditLogService != null) {
            auditLogService.record(
                    "WorkLog",
                    saved.getId(),
                    AuditAction.CREATE,
                    "Logged " + saved.getSpentHours() + "h on taskId=" + task.getId()
                            + " for date=" + saved.getWorkDate() + " by '" + saved.getAuthorEmail() + "'"
            );
        }

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<WorkLogResponse> getWorkLogsByTaskId(Long taskId) {
        return getWorkLogsByTaskId(taskId, null, null);
    }

    @Transactional(readOnly = true)
    public List<WorkLogResponse> getWorkLogsByTaskId(Long taskId, LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("from must not be after to");
        }
        findTaskById(taskId);
        List<WorkLog> workLogs = workLogRepository.findByTaskIdOrderByWorkDateDescIdDesc(taskId);
        List<WorkLogResponse> responses = new ArrayList<>();
        for (WorkLog workLog : workLogs) {
            LocalDate date = workLog.getWorkDate();
            if (from != null && (date == null || date.isBefore(from))) {
                continue;
            }
            if (to != null && (date == null || date.isAfter(to))) {
                continue;
            }
            responses.add(mapToResponse(workLog));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public List<WorkLogResponse> getWorkLogsByProjectId(Long projectId) {
        projectService.findProjectEntityById(projectId);
        List<WorkLog> workLogs = workLogRepository.findByTaskProjectIdOrderByWorkDateDescIdDesc(projectId);
        List<WorkLogResponse> responses = new ArrayList<>();
        for (WorkLog workLog : workLogs) {
            responses.add(mapToResponse(workLog));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public WorkLogResponse getWorkLogById(Long taskId, Long workLogId) {
        findTaskById(taskId);
        WorkLog workLog = findWorkLogByIdAndTaskId(workLogId, taskId);
        return mapToResponse(workLog);
    }

    public WorkLogResponse updateWorkLog(Long taskId, Long workLogId, WorkLogRequest request, String requesterEmail) {
        return updateWorkLog(taskId, workLogId, request, requesterEmail, LocalDate.now());
    }

    public WorkLogResponse updateWorkLog(
            Long taskId,
            Long workLogId,
            WorkLogRequest request,
            String requesterEmail,
            LocalDate referenceDate) {
        validateWorkLogRequest(request, referenceDate);
        Task task = findTaskById(taskId);
        WorkLog workLog = findWorkLogByIdAndTaskId(workLogId, taskId);

        if (requesterEmail == null || !workLog.getAuthorEmail().equalsIgnoreCase(requesterEmail.trim())) {
            throw new AccessDeniedException("Only the work log author can edit this work log");
        }

        Double oldSpentHours = workLog.getSpentHours();
        LocalDate oldWorkDate = workLog.getWorkDate();

        workLog.setSpentHours(request.getSpentHours());
        workLog.setWorkDate(request.getWorkDate());
        workLog.setDescription(request.getDescription().trim());
        workLog.setUpdatedAt(LocalDateTime.now());
        WorkLog saved = workLogRepository.save(workLog);

        if (auditLogService != null) {
            auditLogService.record(
                    "WorkLog",
                    saved.getId(),
                    AuditAction.UPDATE,
                    "Updated workLog id=" + saved.getId() + " on taskId=" + task.getId()
                            + " (hours: " + oldSpentHours + " -> " + saved.getSpentHours()
                            + ", date: " + oldWorkDate + " -> " + saved.getWorkDate() + ")"
            );
        }

        return mapToResponse(saved);
    }

    public void deleteWorkLog(Long taskId, Long workLogId, String requesterEmail, boolean isAdmin) {
        Task task = findTaskById(taskId);
        WorkLog workLog = findWorkLogByIdAndTaskId(workLogId, taskId);

        if (!isAdmin && (requesterEmail == null || !workLog.getAuthorEmail().equalsIgnoreCase(requesterEmail.trim()))) {
            throw new AccessDeniedException("Access denied");
        }

        if (task.getWorkLogs() != null) {
            task.getWorkLogs().removeIf(w -> Objects.equals(w.getId(), workLogId));
        }
        workLogRepository.delete(workLog);

        if (auditLogService != null) {
            auditLogService.record(
                    "WorkLog",
                    workLogId,
                    AuditAction.DELETE,
                    "Deleted workLog id=" + workLogId + " on taskId=" + task.getId()
            );
        }
    }

    @Transactional(readOnly = true)
    public TaskTimeSummaryResponse getTaskTimeSummary(Long taskId) {
        Task task = findTaskById(taskId);
        List<WorkLog> workLogs = workLogRepository.findByTaskIdOrderByWorkDateDescIdDesc(taskId);
        return buildTaskTimeSummary(task, workLogs);
    }

    @Transactional(readOnly = true)
    public ProjectTimeSummaryResponse getProjectTimeSummary(Long projectId) {
        Project project = projectService.findProjectEntityById(projectId);
        List<Task> tasks = new ArrayList<>(taskRepository.findByProjectId(projectId));
        tasks.sort(Comparator.comparing(Task::getId, Comparator.nullsLast(Comparator.naturalOrder())));

        List<WorkLog> projectWorkLogs = workLogRepository.findByTaskProjectIdOrderByWorkDateDescIdDesc(projectId);
        Map<Long, List<WorkLog>> logsByTaskId = new HashMap<>();
        for (WorkLog workLog : projectWorkLogs) {
            if (workLog.getTask() != null && workLog.getTask().getId() != null) {
                Long tid = workLog.getTask().getId();
                logsByTaskId.computeIfAbsent(tid, k -> new ArrayList<>()).add(workLog);
            }
        }

        List<TaskTimeSummaryResponse> taskSummaries = new ArrayList<>();
        BigDecimal totalEstimated = BigDecimal.ZERO;
        BigDecimal totalLogged = BigDecimal.ZERO;
        int tasksWithEstimate = 0;
        int totalWorkLogCount = 0;

        for (Task task : tasks) {
            List<WorkLog> taskLogs = logsByTaskId.getOrDefault(task.getId(), new ArrayList<>());
            TaskTimeSummaryResponse taskSummary = buildTaskTimeSummary(task, taskLogs);
            taskSummaries.add(taskSummary);

            if (task.getEstimatedHours() != null) {
                tasksWithEstimate++;
                totalEstimated = totalEstimated.add(BigDecimal.valueOf(task.getEstimatedHours()));
            }
            if (taskSummary.getTotalLoggedHours() != null) {
                totalLogged = totalLogged.add(BigDecimal.valueOf(taskSummary.getTotalLoggedHours()));
            }
            totalWorkLogCount += taskSummary.getWorkLogCount();
        }

        BigDecimal remaining = totalEstimated.subtract(totalLogged);
        if (remaining.compareTo(BigDecimal.ZERO) < 0) {
            remaining = BigDecimal.ZERO;
        }
        BigDecimal variance = totalLogged.subtract(totalEstimated);
        boolean overEstimate = tasksWithEstimate > 0 && totalLogged.compareTo(totalEstimated) > 0;

        return new ProjectTimeSummaryResponse(
                project.getId(),
                project.getName(),
                tasks.size(),
                tasksWithEstimate,
                totalEstimated.doubleValue(),
                totalLogged.doubleValue(),
                remaining.doubleValue(),
                variance.doubleValue(),
                overEstimate,
                totalWorkLogCount,
                taskSummaries
        );
    }

    private TaskTimeSummaryResponse buildTaskTimeSummary(Task task, List<WorkLog> workLogs) {
        BigDecimal logged = BigDecimal.ZERO;
        int count = 0;
        if (workLogs != null) {
            for (WorkLog workLog : workLogs) {
                if (workLog != null && workLog.getSpentHours() != null) {
                    logged = logged.add(BigDecimal.valueOf(workLog.getSpentHours()));
                    count++;
                }
            }
        }

        Double estimatedHours = task.getEstimatedHours();
        Double remainingHours = null;
        Double varianceHours = null;
        boolean overEstimate = false;
        if (estimatedHours != null) {
            BigDecimal est = BigDecimal.valueOf(estimatedHours);
            BigDecimal rem = est.subtract(logged);
            if (rem.compareTo(BigDecimal.ZERO) < 0) {
                rem = BigDecimal.ZERO;
            }
            remainingHours = rem.doubleValue();
            varianceHours = logged.subtract(est).doubleValue();
            overEstimate = logged.compareTo(est) > 0;
        }

        Long projectId = task.getProject() != null ? task.getProject().getId() : null;
        return new TaskTimeSummaryResponse(
                task.getId(),
                projectId,
                task.getTitle(),
                task.getStatus(),
                estimatedHours,
                logged.doubleValue(),
                remainingHours,
                varianceHours,
                overEstimate,
                count
        );
    }

    private void validateWorkLogRequest(WorkLogRequest request, LocalDate referenceDate) {
        if (request == null) {
            throw new IllegalArgumentException("Work log request is required");
        }
        if (request.getSpentHours() == null
                || !Double.isFinite(request.getSpentHours())
                || request.getSpentHours() <= 0.0) {
            throw new IllegalArgumentException("Spent hours must be greater than 0");
        }
        if (request.getWorkDate() == null) {
            throw new IllegalArgumentException("Work date is required");
        }
        LocalDate effectiveDate = referenceDate != null ? referenceDate : LocalDate.now();
        if (request.getWorkDate().isAfter(effectiveDate)) {
            throw new IllegalArgumentException("Work date cannot be in the future");
        }
        if (request.getDescription() == null || request.getDescription().trim().isEmpty()) {
            throw new IllegalArgumentException("Work log description is required");
        }
    }

    private String resolveAuthorName(String authorEmail) {
        return userRepository.findByEmailIgnoreCase(authorEmail)
                .map(User::getName)
                .filter(name -> name != null && !name.trim().isEmpty())
                .orElse(authorEmail);
    }

    private Task findTaskById(Long taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));
    }

    private WorkLog findWorkLogByIdAndTaskId(Long workLogId, Long taskId) {
        return workLogRepository.findByIdAndTaskId(workLogId, taskId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "WorkLog not found with id: " + workLogId + " for task id: " + taskId));
    }

    private WorkLogResponse mapToResponse(WorkLog workLog) {
        Long taskId = workLog.getTask() != null ? workLog.getTask().getId() : null;
        Long projectId = (workLog.getTask() != null && workLog.getTask().getProject() != null)
                ? workLog.getTask().getProject().getId()
                : null;
        return new WorkLogResponse(
                workLog.getId(),
                taskId,
                projectId,
                workLog.getAuthorEmail(),
                workLog.getAuthorName(),
                workLog.getSpentHours(),
                workLog.getWorkDate(),
                workLog.getDescription(),
                workLog.getCreatedAt(),
                workLog.getUpdatedAt()
        );
    }
}
