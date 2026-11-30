package com.research.tasktracker.service;

import com.research.tasktracker.dto.TimeSummaryResponse;
import com.research.tasktracker.dto.WorkLogRequest;
import com.research.tasktracker.dto.WorkLogResponse;
import com.research.tasktracker.exception.ForbiddenOperationException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.WorkLog;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.WorkLogRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class WorkLogService {

    public static final double MAX_HOURS_PER_LOG = 24.0;

    private final WorkLogRepository workLogRepository;
    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;

    public WorkLogService(WorkLogRepository workLogRepository,
                          TaskRepository taskRepository,
                          ProjectRepository projectRepository) {
        this.workLogRepository = workLogRepository;
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
    }

    public WorkLogResponse create(Long taskId, WorkLogRequest request) {
        String author = requireAuthenticatedUser();
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));
        validate(request);
        WorkLog workLog = new WorkLog();
        workLog.setTask(task);
        workLog.setAuthorEmail(author);
        workLog.setLoggedDate(request.getLoggedDate());
        workLog.setHours(request.getHours().doubleValue());
        workLog.setDescription(request.getDescription());
        workLog.setCreatedAt(LocalDateTime.now());
        WorkLog saved = workLogRepository.save(workLog);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<WorkLogResponse> findByTask(Long taskId) {
        taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));
        List<WorkLog> workLogs = workLogRepository.findByTaskIdOrderByLoggedDateDescIdDesc(taskId);
        List<WorkLogResponse> responses = new ArrayList<>();
        for (WorkLog workLog : workLogs) {
            responses.add(toResponse(workLog));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public WorkLogResponse findById(Long id) {
        return toResponse(getOrThrow(id));
    }

    public WorkLogResponse update(Long id, WorkLogRequest request) {
        WorkLog workLog = getOrThrow(id);
        requireAuthorOrAdmin(workLog);
        validate(request);
        workLog.setLoggedDate(request.getLoggedDate());
        workLog.setHours(request.getHours().doubleValue());
        workLog.setDescription(request.getDescription());
        WorkLog saved = workLogRepository.save(workLog);
        return toResponse(saved);
    }

    public void delete(Long id) {
        WorkLog workLog = getOrThrow(id);
        requireAuthorOrAdmin(workLog);
        workLogRepository.delete(workLog);
    }

    @Transactional(readOnly = true)
    public TimeSummaryResponse taskSummary(Long taskId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));
        double estimated = task.getEstimatedHours() == null ? 0.0 : task.getEstimatedHours().doubleValue();
        double total = safeSum(workLogRepository.sumHoursByTaskId(taskId));
        return buildSummary(taskId, null, estimated, total);
    }

    @Transactional(readOnly = true)
    public TimeSummaryResponse projectSummary(Long projectId) {
        projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
        List<Task> tasks = taskRepository.findByProjectId(projectId);
        double estimated = 0.0;
        if (tasks != null) {
            for (Task task : tasks) {
                if (task.getEstimatedHours() != null) {
                    estimated += task.getEstimatedHours().doubleValue();
                }
            }
        }
        double total = safeSum(workLogRepository.sumHoursByProjectId(projectId));
        return buildSummary(null, projectId, estimated, total);
    }

    private void validate(WorkLogRequest request) {
        if (request.getLoggedDate() == null) {
            throw new IllegalArgumentException("Logged date is required");
        }
        if (request.getHours() == null || request.getHours().doubleValue() <= 0) {
            throw new IllegalArgumentException("Hours must be greater than zero");
        }
        if (request.getHours().doubleValue() > MAX_HOURS_PER_LOG) {
            throw new IllegalArgumentException("Hours must not exceed " + MAX_HOURS_PER_LOG + " per log entry");
        }
        if (request.getLoggedDate().isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Logged date must not be in the future");
        }
    }

    private TimeSummaryResponse buildSummary(Long taskId, Long projectId, double estimated, double total) {
        TimeSummaryResponse response = new TimeSummaryResponse();
        response.setTaskId(taskId);
        response.setProjectId(projectId);
        response.setEstimatedHours(round(estimated));
        response.setTotalLoggedHours(round(total));
        response.setRemainingHours(round(estimated - total));
        response.setOverEstimate(estimated > 0 && total > estimated);
        return response;
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private double safeSum(Double value) {
        return value == null ? 0.0 : value.doubleValue();
    }

    private WorkLog getOrThrow(Long id) {
        return workLogRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Work log not found with id: " + id));
    }

    private String requireAuthenticatedUser() {
        String user = currentUser();
        if (user == null) {
            throw new ForbiddenOperationException("Authentication is required to log time");
        }
        return user;
    }

    private void requireAuthorOrAdmin(WorkLog workLog) {
        String currentUser = currentUser();
        if (currentUser != null && currentUser.equals(workLog.getAuthorEmail())) {
            return;
        }
        if (isAdmin()) {
            return;
        }
        throw new ForbiddenOperationException("Only the work log author or an admin may modify this work log");
    }

    private String currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        String name = authentication.getName();
        if (name == null || name.trim().isEmpty() || "anonymousUser".equals(name)) {
            return null;
        }
        return name;
    }

    private boolean isAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return false;
        }
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            if ("ROLE_ADMIN".equals(authority.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    private WorkLogResponse toResponse(WorkLog workLog) {
        WorkLogResponse response = new WorkLogResponse();
        response.setId(workLog.getId());
        if (workLog.getTask() != null) {
            response.setTaskId(workLog.getTask().getId());
        }
        response.setAuthorEmail(workLog.getAuthorEmail());
        response.setLoggedDate(workLog.getLoggedDate());
        response.setHours(workLog.getHours());
        response.setDescription(workLog.getDescription());
        response.setCreatedAt(workLog.getCreatedAt());
        return response;
    }
}
