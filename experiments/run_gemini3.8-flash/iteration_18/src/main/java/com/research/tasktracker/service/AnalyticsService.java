package com.research.tasktracker.service;

import com.research.tasktracker.dto.AssigneeWorkloadResponse;
import com.research.tasktracker.dto.BurndownDataPoint;
import com.research.tasktracker.dto.LeadTimeResponse;
import com.research.tasktracker.dto.ProjectAnalyticsSummaryResponse;
import com.research.tasktracker.dto.ProjectVelocityResponse;
import com.research.tasktracker.dto.SprintBurndownResponse;
import com.research.tasktracker.dto.SprintVelocityResponse;
import com.research.tasktracker.dto.TaskLeadTimeResponse;
import com.research.tasktracker.dto.WorkloadDistributionResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.model.WorkLog;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class AnalyticsService {

    private final ProjectService projectService;
    private final SprintService sprintService;
    private final TaskRepository taskRepository;
    private final SprintRepository sprintRepository;
    private final UserRepository userRepository;

    public AnalyticsService(ProjectService projectService,
                            SprintService sprintService,
                            TaskRepository taskRepository,
                            SprintRepository sprintRepository,
                            UserRepository userRepository) {
        this.projectService = projectService;
        this.sprintService = sprintService;
        this.taskRepository = taskRepository;
        this.sprintRepository = sprintRepository;
        this.userRepository = userRepository;
    }

    public ProjectVelocityResponse getProjectVelocity(Long projectId) {
        Project project = projectService.findProjectEntity(projectId);
        List<Sprint> sprints = sprintRepository.findByProjectIdOrderByCreatedAtDesc(projectId);

        List<SprintVelocityResponse> sprintVelocities = new ArrayList<SprintVelocityResponse>();
        int completedSprintsCount = 0;
        double totalCompletedTasksInCompletedSprints = 0.0;
        double totalCompletedHoursInCompletedSprints = 0.0;

        double totalCompletedTasksAllSprints = 0.0;
        double totalCompletedHoursAllSprints = 0.0;

        for (Sprint sprint : sprints) {
            List<Task> sprintTasks = taskRepository.findBySprintId(sprint.getId());
            int completedTasks = 0;
            double completedHours = 0.0;
            int totalTasks = sprintTasks.size();
            double totalEstimated = 0.0;
            double totalLogged = 0.0;

            for (Task task : sprintTasks) {
                double est = task.getEstimatedHours() != null ? task.getEstimatedHours() : 0.0;
                double log = task.calculateTotalLoggedHours();
                totalEstimated += est;
                totalLogged += log;

                if (task.getStatus() == TaskStatus.DONE) {
                    completedTasks++;
                    completedHours += est;
                }
            }

            totalCompletedTasksAllSprints += completedTasks;
            totalCompletedHoursAllSprints += completedHours;

            if (sprint.getStatus() == SprintStatus.COMPLETED) {
                completedSprintsCount++;
                totalCompletedTasksInCompletedSprints += completedTasks;
                totalCompletedHoursInCompletedSprints += completedHours;
            }

            sprintVelocities.add(new SprintVelocityResponse(
                    sprint.getId(),
                    sprint.getName(),
                    sprint.getStatus(),
                    completedTasks,
                    round(completedHours),
                    totalTasks,
                    round(totalEstimated),
                    round(totalLogged)
            ));
        }

        double avgTasks = 0.0;
        double avgHours = 0.0;

        if (completedSprintsCount > 0) {
            avgTasks = round(totalCompletedTasksInCompletedSprints / completedSprintsCount);
            avgHours = round(totalCompletedHoursInCompletedSprints / completedSprintsCount);
        } else if (!sprints.isEmpty()) {
            avgTasks = round(totalCompletedTasksAllSprints / sprints.size());
            avgHours = round(totalCompletedHoursAllSprints / sprints.size());
        }

        double primaryVelocity = avgHours > 0.0 ? avgHours : avgTasks;

        return new ProjectVelocityResponse(
                project.getId(),
                project.getName(),
                primaryVelocity,
                avgTasks,
                avgHours,
                completedSprintsCount,
                sprints.size(),
                sprintVelocities
        );
    }

    public SprintBurndownResponse getSprintBurndown(Long projectId, Long sprintId) {
        Sprint sprint = sprintService.findSprintEntity(sprintId);
        if (projectId != null && !sprint.getProject().getId().equals(projectId)) {
            throw new ResourceNotFoundException("Sprint with id " + sprintId + " does not belong to project " + projectId);
        }

        List<Task> tasks = taskRepository.findBySprintId(sprintId);
        LocalDate startDate = sprint.getStartDate();
        if (startDate == null) {
            startDate = sprint.getCreatedAt() != null ? sprint.getCreatedAt().toLocalDate() : LocalDate.now();
        }

        LocalDate endDate = sprint.getEndDate();
        if (endDate == null) {
            endDate = startDate.plusDays(13);
        }
        if (endDate.isBefore(startDate)) {
            endDate = startDate;
        }

        int totalDays = (int) ChronoUnit.DAYS.between(startDate, endDate) + 1;
        if (totalDays <= 0) {
            totalDays = 1;
        }

        double totalEstimatedHours = 0.0;
        int totalTasks = tasks.size();
        for (Task t : tasks) {
            if (t.getEstimatedHours() != null) {
                totalEstimatedHours += t.getEstimatedHours();
            }
        }
        totalEstimatedHours = round(totalEstimatedHours);

        List<BurndownDataPoint> dataPoints = new ArrayList<BurndownDataPoint>();
        for (int i = 0; i < totalDays; i++) {
            LocalDate currentDate = startDate.plusDays(i);
            double progressFraction = totalDays > 1 ? ((double) i / (totalDays - 1)) : 1.0;
            double idealRemainingHours = Math.max(0.0, round(totalEstimatedHours - (totalEstimatedHours * progressFraction)));
            double idealRemainingTasks = Math.max(0.0, round(totalTasks - (totalTasks * progressFraction)));

            int completedTasksOnDate = 0;
            double completedHoursOnDate = 0.0;
            int actualRemainingTasks = 0;
            double actualRemainingHours = 0.0;
            double loggedHoursOnDate = 0.0;

            for (Task task : tasks) {
                boolean isDone = task.getStatus() == TaskStatus.DONE;
                boolean taskCompletedOnOrBefore = false;

                if (isDone) {
                    LocalDate doneDate = task.getCompletedAt() != null
                            ? task.getCompletedAt().toLocalDate()
                            : (task.getCreatedAt() != null ? task.getCreatedAt().toLocalDate() : currentDate);
                    taskCompletedOnOrBefore = !doneDate.isAfter(currentDate);
                }

                double taskEst = task.getEstimatedHours() != null ? task.getEstimatedHours() : 0.0;
                if (taskCompletedOnOrBefore) {
                    completedTasksOnDate++;
                    completedHoursOnDate += taskEst;
                } else {
                    actualRemainingTasks++;
                    actualRemainingHours += taskEst;
                }

                if (task.getWorkLogs() != null) {
                    for (WorkLog wl : task.getWorkLogs()) {
                        if (wl.getWorkDate() != null && !wl.getWorkDate().isAfter(currentDate)) {
                            if (wl.getHoursSpent() != null) {
                                loggedHoursOnDate += wl.getHoursSpent();
                            }
                        }
                    }
                }
            }

            dataPoints.add(new BurndownDataPoint(
                    currentDate,
                    idealRemainingHours,
                    round(actualRemainingHours),
                    idealRemainingTasks,
                    actualRemainingTasks,
                    completedTasksOnDate,
                    round(completedHoursOnDate),
                    round(loggedHoursOnDate)
            ));
        }

        return new SprintBurndownResponse(
                sprint.getId(),
                sprint.getName(),
                sprint.getStatus(),
                startDate,
                endDate,
                totalEstimatedHours,
                totalTasks,
                dataPoints
        );
    }

    public LeadTimeResponse getProjectLeadTime(Long projectId) {
        Project project = projectService.findProjectEntity(projectId);
        List<Task> tasks = taskRepository.findByProjectId(projectId);

        List<TaskLeadTimeResponse> taskLeadTimes = new ArrayList<TaskLeadTimeResponse>();
        Map<String, List<Double>> leadTimesByPriorityMap = new LinkedHashMap<String, List<Double>>();
        for (TaskPriority tp : TaskPriority.values()) {
            leadTimesByPriorityMap.put(tp.name(), new ArrayList<Double>());
        }

        double totalLeadTimeHours = 0.0;
        double totalCycleTimeHours = 0.0;
        int completedCount = 0;

        for (Task task : tasks) {
            if (task.getStatus() == TaskStatus.DONE || task.getCompletedAt() != null) {
                completedCount++;
                LocalDateTime created = task.getCreatedAt() != null ? task.getCreatedAt() : LocalDateTime.now();
                LocalDateTime completed = task.getCompletedAt() != null ? task.getCompletedAt() : LocalDateTime.now();
                LocalDateTime started = task.getStartedAt() != null ? task.getStartedAt() : created;

                double leadTimeHours = Math.max(0.0, Duration.between(created, completed).toSeconds() / 3600.0);
                double cycleTimeHours = Math.max(0.0, Duration.between(started, completed).toSeconds() / 3600.0);

                leadTimeHours = round(leadTimeHours);
                cycleTimeHours = round(cycleTimeHours);

                totalLeadTimeHours += leadTimeHours;
                totalCycleTimeHours += cycleTimeHours;

                String prioKey = task.getPriority() != null ? task.getPriority().name() : TaskPriority.MEDIUM.name();
                if (!leadTimesByPriorityMap.containsKey(prioKey)) {
                    leadTimesByPriorityMap.put(prioKey, new ArrayList<Double>());
                }
                leadTimesByPriorityMap.get(prioKey).add(leadTimeHours);

                taskLeadTimes.add(new TaskLeadTimeResponse(
                        task.getId(),
                        task.getTitle(),
                        task.getPriority(),
                        created,
                        started,
                        completed,
                        leadTimeHours,
                        cycleTimeHours
                ));
            }
        }

        taskLeadTimes.sort(Comparator.comparing(TaskLeadTimeResponse::getCompletedAt).reversed());

        double avgLeadHours = completedCount > 0 ? round(totalLeadTimeHours / completedCount) : 0.0;
        double avgLeadDays = round(avgLeadHours / 24.0);
        double avgCycleHours = completedCount > 0 ? round(totalCycleTimeHours / completedCount) : 0.0;
        double avgCycleDays = round(avgCycleHours / 24.0);

        Map<String, Double> priorityAverages = new LinkedHashMap<String, Double>();
        for (Map.Entry<String, List<Double>> entry : leadTimesByPriorityMap.entrySet()) {
            List<Double> list = entry.getValue();
            if (list.isEmpty()) {
                priorityAverages.put(entry.getKey(), 0.0);
            } else {
                double sum = 0.0;
                for (Double val : list) {
                    sum += val;
                }
                priorityAverages.put(entry.getKey(), round(sum / list.size()));
            }
        }

        return new LeadTimeResponse(
                project.getId(),
                project.getName(),
                completedCount,
                avgLeadHours,
                avgLeadDays,
                avgCycleHours,
                avgCycleDays,
                priorityAverages,
                taskLeadTimes
        );
    }

    public WorkloadDistributionResponse getProjectWorkload(Long projectId) {
        Project project = projectService.findProjectEntity(projectId);
        List<Task> tasks = taskRepository.findByProjectId(projectId);

        Map<String, List<Task>> tasksByAssignee = new LinkedHashMap<String, List<Task>>();
        for (Task task : tasks) {
            String email = task.getAssigneeEmail();
            if (email == null || email.trim().isEmpty()) {
                email = "Unassigned";
            } else {
                email = email.trim();
            }
            if (!tasksByAssignee.containsKey(email)) {
                tasksByAssignee.put(email, new ArrayList<Task>());
            }
            tasksByAssignee.get(email).add(task);
        }

        List<AssigneeWorkloadResponse> assigneeWorkloads = new ArrayList<AssigneeWorkloadResponse>();
        double grandEstimated = 0.0;
        double grandLogged = 0.0;
        int grandTotalTasks = tasks.size();

        for (Map.Entry<String, List<Task>> entry : tasksByAssignee.entrySet()) {
            String emailKey = entry.getKey();
            List<Task> memberTasks = entry.getValue();

            String username = emailKey;
            if (!"Unassigned".equalsIgnoreCase(emailKey)) {
                Optional<User> userOpt = userRepository.findByEmail(emailKey);
                if (!userOpt.isPresent()) {
                    userOpt = userRepository.findByUsername(emailKey);
                }
                if (userOpt.isPresent()) {
                    username = userOpt.get().getUsername();
                }
            }

            int totalMemberTasks = memberTasks.size();
            int openTasks = 0;
            int completedTasks = 0;
            int overdueTasks = 0;
            double estimatedHours = 0.0;
            double loggedHours = 0.0;

            Map<String, Integer> statusCounts = new LinkedHashMap<String, Integer>();
            for (TaskStatus ts : TaskStatus.values()) {
                statusCounts.put(ts.name(), 0);
            }

            Map<String, Integer> priorityCounts = new LinkedHashMap<String, Integer>();
            for (TaskPriority tp : TaskPriority.values()) {
                priorityCounts.put(tp.name(), 0);
            }

            for (Task t : memberTasks) {
                double est = t.getEstimatedHours() != null ? t.getEstimatedHours() : 0.0;
                double log = t.calculateTotalLoggedHours();
                estimatedHours += est;
                loggedHours += log;

                if (t.getStatus() == TaskStatus.DONE) {
                    completedTasks++;
                } else if (t.getStatus() != TaskStatus.ARCHIVED) {
                    openTasks++;
                }

                if (t.isOverdue()) {
                    overdueTasks++;
                }

                String sName = t.getStatus().name();
                statusCounts.put(sName, statusCounts.getOrDefault(sName, 0) + 1);

                String pName = t.getPriority() != null ? t.getPriority().name() : TaskPriority.MEDIUM.name();
                priorityCounts.put(pName, priorityCounts.getOrDefault(pName, 0) + 1);
            }

            estimatedHours = round(estimatedHours);
            loggedHours = round(loggedHours);
            double remaining = Math.max(0.0, round(estimatedHours - loggedHours));

            grandEstimated += estimatedHours;
            grandLogged += loggedHours;

            assigneeWorkloads.add(new AssigneeWorkloadResponse(
                    emailKey,
                    username,
                    totalMemberTasks,
                    openTasks,
                    completedTasks,
                    overdueTasks,
                    estimatedHours,
                    loggedHours,
                    remaining,
                    statusCounts,
                    priorityCounts
            ));
        }

        assigneeWorkloads.sort(Comparator.comparing(AssigneeWorkloadResponse::getOpenTasks).reversed()
                .thenComparing(AssigneeWorkloadResponse::getTotalTasks).reversed());

        grandEstimated = round(grandEstimated);
        grandLogged = round(grandLogged);
        double grandRemaining = Math.max(0.0, round(grandEstimated - grandLogged));

        return new WorkloadDistributionResponse(
                project.getId(),
                project.getName(),
                grandTotalTasks,
                assigneeWorkloads.size(),
                grandEstimated,
                grandLogged,
                grandRemaining,
                assigneeWorkloads
        );
    }

    public ProjectAnalyticsSummaryResponse getProjectAnalyticsSummary(Long projectId) {
        Project project = projectService.findProjectEntity(projectId);
        ProjectVelocityResponse velocity = getProjectVelocity(projectId);
        LeadTimeResponse leadTime = getProjectLeadTime(projectId);
        WorkloadDistributionResponse workload = getProjectWorkload(projectId);

        return new ProjectAnalyticsSummaryResponse(
                project.getId(),
                project.getName(),
                velocity,
                leadTime,
                workload
        );
    }

    private double round(double val) {
        if (Double.isNaN(val) || Double.isInfinite(val)) {
            return 0.0;
        }
        return Math.round(val * 100.0) / 100.0;
    }
}
