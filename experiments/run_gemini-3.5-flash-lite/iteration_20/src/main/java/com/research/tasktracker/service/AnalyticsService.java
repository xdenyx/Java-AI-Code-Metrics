package com.research.tasktracker.service;

import com.research.tasktracker.dto.AnalyticsBurndownPointDto;
import com.research.tasktracker.dto.AnalyticsWorkloadDto;
import com.research.tasktracker.dto.ProjectAnalyticsDto;
import com.research.tasktracker.model.*;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AnalyticsService {

    private final ProjectRepository projectRepository;
    private final SprintRepository sprintRepository;
    private final TaskRepository taskRepository;
    private final ProjectService projectService;

    public AnalyticsService(ProjectRepository projectRepository, SprintRepository sprintRepository,
                            TaskRepository taskRepository, ProjectService projectService) {
        this.projectRepository = projectRepository;
        this.sprintRepository = sprintRepository;
        this.taskRepository = taskRepository;
        this.projectService = projectService;
    }

    public ProjectAnalyticsDto getProjectAnalytics(Long projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new RuntimeException("Project not found with id: " + projectId));
        validateProjectMembership(projectId);

        List<Sprint> sprints = sprintRepository.findByProjectId(projectId);
        List<Task> tasks = taskRepository.findByProjectId(projectId);

        // Calculate average velocity (completed estimated hours per sprint, or completed tasks count if estimatedHours is null)
        double totalCompletedEstimatedHours = 0;
        int completedSprintsCount = 0;
        for (Sprint s : sprints) {
            if (s.getStatus() == SprintStatus.COMPLETED) {
                completedSprintsCount++;
                List<Task> sprintTasks = tasks.stream()
                        .filter(t -> t.getSprint() != null && t.getSprint().getId().equals(s.getId()))
                        .collect(Collectors.toList());
                double sprintCompletedHours = sprintTasks.stream()
                        .filter(t -> t.getStatus() == TaskStatus.DONE)
                        .mapToDouble(t -> t.getEstimatedHours() != null ? t.getEstimatedHours() : 1.0)
                        .sum();
                totalCompletedEstimatedHours += sprintCompletedHours;
            }
        }
        double averageVelocity = completedSprintsCount > 0 ? (totalCompletedEstimatedHours / completedSprintsCount) : 0.0;

        // Calculate average lead time (days from createdAt to updatedAt/completion for DONE tasks)
        double totalLeadTimeDays = 0;
        long completedTaskCount = 0;
        for (Task t : tasks) {
            if (t.getStatus() == TaskStatus.DONE && t.getCreatedAt() != null) {
                // Use last work log date or current date/time as completion reference if updatedAt isn't explicitly tracked, or fallback to creation + 1 day if very recent
                LocalDate completionDate = LocalDate.now();
                if (t.getWorkLogs() != null && !t.getWorkLogs().isEmpty()) {
                    LocalDate maxWorkDate = t.getWorkLogs().stream()
                            .map(WorkLog::getWorkDate)
                            .filter(Objects::nonNull)
                            .max(LocalDate::compareTo)
                            .orElse(LocalDate.now());
                    completionDate = maxWorkDate;
                }
                long days = Duration.between(t.getCreatedAt(), completionDate.atStartOfDay()).toDays();
                if (days < 0) {
                    days = 0;
                }
                totalLeadTimeDays += days;
                completedTaskCount++;
            }
        }
        double averageLeadTimeDays = completedTaskCount > 0 ? ((double) totalLeadTimeDays / completedTaskCount) : 0.0;

        // Workload distribution per assignee
        Map<String, List<Task>> tasksByAssignee = tasks.stream()
                .filter(t -> t.getAssigneeEmail() != null && !t.getAssigneeEmail().trim().isEmpty())
                .collect(Collectors.groupingBy(Task::getAssigneeEmail));

        List<AnalyticsWorkloadDto> workloadDistribution = new ArrayList<>();
        for (Map.Entry<String, List<Task>> entry : tasksByAssignee.entrySet()) {
            String assignee = entry.getKey();
            List<Task> assigneeTasks = entry.getValue();
            long count = assigneeTasks.size();
            double estHours = assigneeTasks.stream()
                    .mapToDouble(t -> t.getEstimatedHours() != null ? t.getEstimatedHours() : 0.0)
                    .sum();
            double logHours = assigneeTasks.stream()
                    .mapToDouble(Task::getTotalLoggedHours)
                    .sum();
            workloadDistribution.add(new AnalyticsWorkloadDto(assignee, count, estHours, logHours));
        }

        return new ProjectAnalyticsDto(projectId, averageVelocity, averageLeadTimeDays, workloadDistribution);
    }

    public List<AnalyticsBurndownPointDto> getSprintBurndown(Long sprintId) {
        Sprint sprint = sprintRepository.findById(sprintId)
                .orElseThrow(() -> new RuntimeException("Sprint not found with id: " + sprintId));
        if (sprint.getProject() != null) {
            validateProjectMembership(sprint.getProject().getId());
        }

        LocalDate start = sprint.getStartDate();
        LocalDate end = sprint.getEndDate();
        if (start == null || end == null) {
            throw new IllegalArgumentException("Sprint start and end dates are required for burndown calculation");
        }

        List<Task> sprintTasks = taskRepository.findByProjectId(sprint.getProject().getId()).stream()
                .filter(t -> t.getSprint() != null && t.getSprint().getId().equals(sprintId))
                .collect(Collectors.toList());

        double totalScopeHours = sprintTasks.stream()
                .mapToDouble(t -> t.getEstimatedHours() != null ? t.getEstimatedHours() : 8.0)
                .sum();

        long totalDays = Duration.between(start.atStartOfDay(), end.atStartOfDay()).toDays();
        if (totalDays < 1) {
            totalDays = 1;
        }

        List<AnalyticsBurndownPointDto> burndownPoints = new ArrayList<>();
        LocalDate current = start;
        int dayIndex = 0;

        while (!current.isAfter(end)) {
            double idealRemaining = Math.max(0.0, totalScopeHours - ((totalScopeHours / totalDays) * dayIndex));

            // Actual remaining: sum of estimated hours of tasks not yet DONE as of current date (or simply not DONE currently)
            // For past/present days, if task status is DONE, it contributes 0. Otherwise its estimated hours.
            double actualRemaining = sprintTasks.stream()
                    .filter(t -> t.getStatus() != TaskStatus.DONE)
                    .mapToDouble(t -> t.getEstimatedHours() != null ? t.getEstimatedHours() : 8.0)
                    .sum();

            burndownPoints.add(new AnalyticsBurndownPointDto(current, idealRemaining, actualRemaining));
            current = current.plusDays(1);
            dayIndex++;
        }

        return burndownPoints;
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
