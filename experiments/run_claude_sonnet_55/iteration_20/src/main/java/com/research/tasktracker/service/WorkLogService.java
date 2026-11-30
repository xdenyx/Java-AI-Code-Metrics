package com.research.tasktracker.service;

import com.research.tasktracker.dto.TimeSummaryResponse;
import com.research.tasktracker.dto.WorkLogRequest;
import com.research.tasktracker.dto.WorkLogResponse;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.WorkLog;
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
public class WorkLogService {

    public static final double MAX_HOURS_PER_ENTRY = 24.0;

    private final WorkLogRepository workLogRepository;
    private final TaskRepository taskRepository;
    private final ProjectService projectService;
    private final AuditService auditService;

    public WorkLogService(WorkLogRepository workLogRepository, TaskRepository taskRepository,
                          ProjectService projectService, AuditService auditService) {
        this.workLogRepository = workLogRepository;
        this.taskRepository = taskRepository;
        this.projectService = projectService;
        this.auditService = auditService;
    }

    @Transactional
    public WorkLogResponse create(Long taskId, WorkLogRequest request) {
        Task task = getTask(taskId);
        validate(request);
        WorkLog log = new WorkLog();
        log.setTask(task);
        log.setAuthor(auditService.currentPrincipal());
        log.setCreatedAt(LocalDateTime.now());
        apply(log, request);
        WorkLog saved = workLogRepository.save(log);
        auditService.record("WorkLog", saved.getId(), "CREATE",
                "taskId=" + taskId + ", hours=" + saved.getHours());
        return toResponse(saved, taskId);
    }

    @Transactional(readOnly = true)
    public List<WorkLogResponse> list(Long taskId) {
        getTask(taskId);
        List<WorkLogResponse> result = new ArrayList<>();
        for (WorkLog w : workLogRepository.findByTaskIdOrderByWorkDateAscIdAsc(taskId)) {
            result.add(toResponse(w, taskId));
        }
        return result;
    }

    @Transactional
    public WorkLogResponse update(Long id, WorkLogRequest request) {
        WorkLog log = getLog(id);
        checkOwnerOrAdmin(log);
        validate(request);
        apply(log, request);
        WorkLog saved = workLogRepository.save(log);
        Long taskId = saved.getTask().getId();
        auditService.record("WorkLog", saved.getId(), "UPDATE",
                "taskId=" + taskId + ", hours=" + saved.getHours());
        return toResponse(saved, taskId);
    }

    @Transactional
    public void delete(Long id) {
        WorkLog log = getLog(id);
        checkOwnerOrAdmin(log);
        Long taskId = log.getTask().getId();
        workLogRepository.delete(log);
        auditService.record("WorkLog", id, "DELETE", "taskId=" + taskId);
    }

    @Transactional
    public TimeSummaryResponse setEstimate(Long taskId, Double hours) {
        Task task = getTask(taskId);
        if (hours == null || hours <= 0 || hours > 10000) {
            throw new InvalidRequestException("estimatedHours must be between 0.01 and 10000");
        }
        task.setEstimatedHours(round(hours));
        taskRepository.save(task);
        auditService.record("Task", taskId, "SET_ESTIMATE", "estimatedHours=" + hours);
        return taskSummary(taskId);
    }

    @Transactional(readOnly = true)
    public TimeSummaryResponse taskSummary(Long taskId) {
        Task task = getTask(taskId);
        Double sum = workLogRepository.sumHoursByTask(taskId);
        double logged = round(sum == null ? 0.0 : sum);
        TimeSummaryResponse r = new TimeSummaryResponse();
        r.setTaskId(taskId);
        r.setProjectId(task.getProject() == null ? null : task.getProject().getId());
        Double est = task.getEstimatedHours();
        r.setEstimatedHours(est);
        r.setLoggedHours(logged);
        if (est != null) {
            r.setRemainingHours(round(est - logged));
            r.setOverBudget(logged > est);
        }
        return r;
    }

    @Transactional(readOnly = true)
    public TimeSummaryResponse projectSummary(Long projectId) {
        projectService.getEntity(projectId);
        Double logSum = workLogRepository.sumHoursByProject(projectId);
        Double estSum = taskRepository.sumEstimatedHoursByProject(projectId);
        double logged = round(logSum == null ? 0.0 : logSum);
        double est = round(estSum == null ? 0.0 : estSum);
        TimeSummaryResponse r = new TimeSummaryResponse();
        r.setProjectId(projectId);
        r.setEstimatedHours(est);
        r.setLoggedHours(logged);
        r.setRemainingHours(round(est - logged));
        r.setOverBudget(est > 0 && logged > est);
        return r;
    }

    private void validate(WorkLogRequest request) {
        Double hours = request.getHours();
        if (hours == null || hours <= 0 || hours > MAX_HOURS_PER_ENTRY) {
            throw new InvalidRequestException("hours must be between 0.01 and 24");
        }
        if (request.getWorkDate() == null) {
            throw new InvalidRequestException("workDate is required");
        }
        if (request.getWorkDate().isAfter(LocalDate.now())) {
            throw new InvalidRequestException("workDate must not be in the future");
        }
    }

    private void apply(WorkLog log, WorkLogRequest request) {
        log.setHours(round(request.getHours()));
        log.setWorkDate(request.getWorkDate());
        String d = request.getDescription();
        log.setDescription(d == null || d.trim().isEmpty() ? null : d.trim());
    }

    private void checkOwnerOrAdmin(WorkLog log) {
        String principal = auditService.currentPrincipal();
        if (!log.getAuthor().equals(principal) && !isAdmin()) {
            throw new ForbiddenOperationException("Only the author or an admin can modify this work log");
        }
    }

    private boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return false;
        }
        for (GrantedAuthority a : auth.getAuthorities()) {
            if ("ROLE_ADMIN".equals(a.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    private double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private Task getTask(Long id) {
        return taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id " + id));
    }

    private WorkLog getLog(Long id) {
        return workLogRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Work log not found with id " + id));
    }

    private WorkLogResponse toResponse(WorkLog w, Long taskId) {
        WorkLogResponse r = new WorkLogResponse();
        r.setId(w.getId());
        r.setTaskId(taskId);
        r.setAuthor(w.getAuthor());
        r.setHours(w.getHours());
        r.setWorkDate(w.getWorkDate());
        r.setDescription(w.getDescription());
        r.setCreatedAt(w.getCreatedAt());
        return r;
    }
}
