package com.research.tasktracker.service;

import com.research.tasktracker.dto.BurndownPoint;
import com.research.tasktracker.dto.ProjectLeadTimeResponse;
import com.research.tasktracker.dto.ProjectVelocityResponse;
import com.research.tasktracker.dto.ProjectWorkloadResponse;
import com.research.tasktracker.dto.SprintBurndownResponse;
import com.research.tasktracker.dto.SprintVelocity;
import com.research.tasktracker.dto.WorkloadEntry;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.WorkLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
@Transactional(readOnly = true)
public class AnalyticsService {

    public static final String UNASSIGNED_BUCKET = "unassigned";

    private final ProjectRepository projectRepository;
    private final SprintRepository sprintRepository;
    private final TaskRepository taskRepository;
    private final WorkLogRepository workLogRepository;
    private final MembershipService membershipService;

    public AnalyticsService(ProjectRepository projectRepository,
                            SprintRepository sprintRepository,
                            TaskRepository taskRepository,
                            WorkLogRepository workLogRepository,
                            MembershipService membershipService) {
        this.projectRepository = projectRepository;
        this.sprintRepository = sprintRepository;
        this.taskRepository = taskRepository;
        this.workLogRepository = workLogRepository;
        this.membershipService = membershipService;
    }

    public ProjectVelocityResponse projectVelocity(Long projectId) {
        requireProject(projectId);
        membershipService.requireAccess(projectId);

        List<Sprint> sprints = sprintRepository.findByProjectIdOrderByIdAsc(projectId);
        List<SprintVelocity> velocities = new ArrayList<>();
        int totalCompleted = 0;
        for (Sprint sprint : sprints) {
            if (sprint.getStatus() != SprintStatus.COMPLETED) {
                continue;
            }
            List<Task> tasks = taskRepository.findBySprintId(sprint.getId());
            int done = 0;
            for (Task task : tasks) {
                if (task.getStatus() == TaskStatus.DONE) {
                    done++;
                }
            }
            velocities.add(new SprintVelocity(sprint.getId(), sprint.getName(), done, tasks.size()));
            totalCompleted += done;
        }

        double average = velocities.isEmpty()
                ? 0.0
                : roundTwoDecimals((double) totalCompleted / velocities.size());

        ProjectVelocityResponse response = new ProjectVelocityResponse();
        response.setProjectId(projectId);
        response.setCompletedSprints(velocities.size());
        response.setTotalCompletedTasks(totalCompleted);
        response.setAverageVelocity(average);
        response.setSprintVelocities(velocities);
        return response;
    }

    public SprintBurndownResponse sprintBurndown(Long sprintId) {
        Sprint sprint = sprintRepository.findById(sprintId)
                .orElseThrow(() -> new ResourceNotFoundException("Sprint not found with id: " + sprintId));
        Long projectId = sprint.getProject() == null ? null : sprint.getProject().getId();
        if (projectId != null) {
            membershipService.requireAccess(projectId);
        }

        List<Task> tasks = taskRepository.findBySprintId(sprintId);
        List<BurndownPoint> points = new ArrayList<>();
        LocalDate start = sprint.getStartDate();
        LocalDate end = sprint.getEndDate();

        if (start != null && end != null && !start.isAfter(end)) {
            int total = tasks.size();
            long totalDays = end.toEpochDay() - start.toEpochDay() + 1;
            LocalDate current = start;
            long index = 0;
            while (!current.isAfter(end)) {
                int ideal = 0;
                if (totalDays > 1) {
                    double remainingFraction = (double) (totalDays - 1 - index) / (double) (totalDays - 1);
                    ideal = (int) Math.round(total * remainingFraction);
                } else if (totalDays == 1) {
                    ideal = 0;
                }
                int actual = countRemainingAsOf(tasks, current);
                points.add(new BurndownPoint(current, ideal, actual));
                current = current.plusDays(1);
                index++;
            }
        }

        SprintBurndownResponse response = new SprintBurndownResponse();
        response.setSprintId(sprintId);
        response.setProjectId(projectId);
        response.setStartDate(start);
        response.setEndDate(end);
        response.setTotalTasks(tasks.size());
        response.setPoints(points);
        return response;
    }

    public ProjectLeadTimeResponse projectLeadTime(Long projectId) {
        requireProject(projectId);
        membershipService.requireAccess(projectId);

        List<Task> tasks = taskRepository.findByProjectId(projectId);
        List<Double> leadTimes = new ArrayList<>();
        if (tasks != null) {
            for (Task task : tasks) {
                if (task.getStatus() != TaskStatus.DONE) {
                    continue;
                }
                if (task.getCreatedAt() == null || task.getCompletedAt() == null) {
                    continue;
                }
                long minutes = Duration.between(task.getCreatedAt(), task.getCompletedAt()).toMinutes();
                if (minutes < 0) {
                    continue;
                }
                leadTimes.add(minutes / 60.0);
            }
        }

        double avg = 0.0;
        double min = 0.0;
        double max = 0.0;
        if (!leadTimes.isEmpty()) {
            double sum = 0.0;
            double lo = Double.MAX_VALUE;
            double hi = -Double.MAX_VALUE;
            for (Double v : leadTimes) {
                sum += v;
                if (v < lo) {
                    lo = v;
                }
                if (v > hi) {
                    hi = v;
                }
            }
            avg = roundTwoDecimals(sum / leadTimes.size());
            min = roundTwoDecimals(lo);
            max = roundTwoDecimals(hi);
        }

        ProjectLeadTimeResponse response = new ProjectLeadTimeResponse();
        response.setProjectId(projectId);
        response.setCompletedTaskCount(leadTimes.size());
        response.setAverageLeadTimeHours(avg);
        response.setMinLeadTimeHours(min);
        response.setMaxLeadTimeHours(max);
        return response;
    }

    public ProjectWorkloadResponse projectWorkload(Long projectId) {
        requireProject(projectId);
        membershipService.requireAccess(projectId);

        List<Task> tasks = taskRepository.findByProjectId(projectId);
        Map<String, WorkloadEntry> buckets = new TreeMap<>();

        if (tasks != null) {
            for (Task task : tasks) {
                String assignee = task.getAssigneeEmail();
                if (assignee == null || assignee.trim().isEmpty()) {
                    assignee = UNASSIGNED_BUCKET;
                }
                WorkloadEntry entry = buckets.get(assignee);
                if (entry == null) {
                    entry = new WorkloadEntry(assignee);
                    buckets.put(assignee, entry);
                }
                entry.setTaskCount(entry.getTaskCount() + 1);
                if (task.getStatus() != TaskStatus.DONE && task.getStatus() != TaskStatus.ARCHIVED) {
                    entry.setOpenTaskCount(entry.getOpenTaskCount() + 1);
                }
                if (task.getEstimatedHours() != null) {
                    entry.setEstimatedHours(entry.getEstimatedHours() + task.getEstimatedHours());
                }
                if (task.getId() != null) {
                    Double logged = workLogRepository.sumHoursByTaskId(task.getId());
                    if (logged != null) {
                        entry.setLoggedHours(entry.getLoggedHours() + logged);
                    }
                }
            }
        }

        for (WorkloadEntry entry : buckets.values()) {
            entry.setEstimatedHours(roundTwoDecimals(entry.getEstimatedHours()));
            entry.setLoggedHours(roundTwoDecimals(entry.getLoggedHours()));
        }

        ProjectWorkloadResponse response = new ProjectWorkloadResponse();
        response.setProjectId(projectId);
        response.setTotalTasks(tasks == null ? 0 : tasks.size());
        response.setEntries(new ArrayList<>(buckets.values()));
        return response;
    }

    private void requireProject(Long projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
        if (project.getId() == null) {
            throw new ResourceNotFoundException("Project not found with id: " + projectId);
        }
    }

    private int countRemainingAsOf(List<Task> tasks, LocalDate date) {
        int remaining = 0;
        for (Task task : tasks) {
            if (task.getStatus() == TaskStatus.DONE) {
                LocalDateTime completedAt = task.getCompletedAt();
                if (completedAt != null && completedAt.toLocalDate().isAfter(date)) {
                    remaining++;
                }
            } else {
                remaining++;
            }
        }
        return remaining;
    }

    private double roundTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
