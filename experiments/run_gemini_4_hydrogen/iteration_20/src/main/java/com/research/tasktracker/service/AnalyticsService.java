package com.research.tasktracker.service;

import com.research.tasktracker.dto.AssigneeWorkloadResponse;
import com.research.tasktracker.dto.BurndownDataPointResponse;
import com.research.tasktracker.dto.LeadTimeAnalyticsResponse;
import com.research.tasktracker.dto.PriorityLeadTimeResponse;
import com.research.tasktracker.dto.ProjectAnalyticsSummaryResponse;
import com.research.tasktracker.dto.ProjectVelocityResponse;
import com.research.tasktracker.dto.ProjectWorkloadResponse;
import com.research.tasktracker.dto.SprintBurndownResponse;
import com.research.tasktracker.dto.SprintVelocityItemResponse;
import com.research.tasktracker.exception.InvalidSprintStateException;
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
import com.research.tasktracker.repository.WorkLogRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AnalyticsService {

    private final ProjectService projectService;
    private final SprintService sprintService;
    private final SprintRepository sprintRepository;
    private final TaskRepository taskRepository;
    private final WorkLogRepository workLogRepository;
    private final UserRepository userRepository;

    @Autowired
    public AnalyticsService(
            ProjectService projectService,
            SprintService sprintService,
            SprintRepository sprintRepository,
            TaskRepository taskRepository,
            WorkLogRepository workLogRepository,
            UserRepository userRepository) {
        this.projectService = projectService;
        this.sprintService = sprintService;
        this.sprintRepository = sprintRepository;
        this.taskRepository = taskRepository;
        this.workLogRepository = workLogRepository;
        this.userRepository = userRepository;
    }

    public ProjectAnalyticsSummaryResponse getProjectAnalyticsSummary(Long projectId) {
        Project project = projectService.findProjectEntityById(projectId);
        ProjectVelocityResponse velocity = getProjectVelocity(projectId, false);
        LeadTimeAnalyticsResponse leadTime = getProjectLeadTime(projectId, null, null);
        ProjectWorkloadResponse workload = getProjectWorkload(projectId, null, null);
        return new ProjectAnalyticsSummaryResponse(
                project.getId(),
                project.getName(),
                velocity,
                leadTime,
                workload
        );
    }

    public ProjectVelocityResponse getProjectVelocity(Long projectId) {
        return getProjectVelocity(projectId, false);
    }

    public ProjectVelocityResponse getProjectVelocity(Long projectId, boolean includeActive) {
        Project project = projectService.findProjectEntityById(projectId);
        List<Sprint> allSprints = sprintRepository.findByProjectIdOrderByStartDateAscIdAsc(projectId);
        List<Task> projectTasks = taskRepository.findByProjectId(projectId);
        Map<Long, BigDecimal> loggedHoursByTaskId = aggregateLoggedHoursByTask(projectId);

        Map<Long, List<Task>> tasksBySprintId = new HashMap<>();
        if (projectTasks != null) {
            for (Task task : projectTasks) {
                if (task != null && task.getSprint() != null && task.getSprint().getId() != null) {
                    tasksBySprintId.computeIfAbsent(task.getSprint().getId(), k -> new ArrayList<>()).add(task);
                }
            }
        }

        List<SprintVelocityItemResponse> sprintItems = new ArrayList<>();
        int completedSprintCount = 0;
        int totalCompletedTasks = 0;
        BigDecimal totalCompletedHours = BigDecimal.ZERO;

        if (allSprints != null) {
            for (Sprint sprint : allSprints) {
                if (sprint == null) {
                    continue;
                }
                boolean isCompleted = sprint.getStatus() == SprintStatus.COMPLETED;
                boolean isIncluded = isCompleted || (includeActive && sprint.getStatus() == SprintStatus.ACTIVE);
                if (!isIncluded) {
                    continue;
                }

                List<Task> sprintTasks = tasksBySprintId.getOrDefault(sprint.getId(), new ArrayList<>());
                int totalTasks = 0;
                int completedTasks = 0;
                BigDecimal sprintTotalEstimated = BigDecimal.ZERO;
                BigDecimal sprintCompletedEstimated = BigDecimal.ZERO;
                BigDecimal sprintLogged = BigDecimal.ZERO;

                for (Task task : sprintTasks) {
                    totalTasks++;
                    BigDecimal est = task.getEstimatedHours() != null
                            ? BigDecimal.valueOf(task.getEstimatedHours())
                            : BigDecimal.ZERO;
                    sprintTotalEstimated = sprintTotalEstimated.add(est);

                    if (task.getId() != null && loggedHoursByTaskId.containsKey(task.getId())) {
                        sprintLogged = sprintLogged.add(loggedHoursByTaskId.get(task.getId()));
                    }

                    if (isTaskCompleted(task)) {
                        completedTasks++;
                        sprintCompletedEstimated = sprintCompletedEstimated.add(est);
                    }
                }

                if (isCompleted) {
                    completedSprintCount++;
                    totalCompletedTasks += completedTasks;
                    totalCompletedHours = totalCompletedHours.add(sprintCompletedEstimated);
                }

                sprintItems.add(new SprintVelocityItemResponse(
                        sprint.getId(),
                        sprint.getName(),
                        sprint.getStatus(),
                        sprint.getStartDate(),
                        sprint.getEndDate(),
                        sprint.getCompletedAt(),
                        totalTasks,
                        completedTasks,
                        round2(sprintTotalEstimated.doubleValue()),
                        round2(sprintCompletedEstimated.doubleValue()),
                        round2(sprintLogged.doubleValue())
                ));
            }
        }

        double avgTasks = completedSprintCount > 0
                ? round2((double) totalCompletedTasks / completedSprintCount)
                : 0.0;
        double avgHours = completedSprintCount > 0
                ? round2(totalCompletedHours.doubleValue() / completedSprintCount)
                : 0.0;

        return new ProjectVelocityResponse(
                project.getId(),
                project.getName(),
                completedSprintCount,
                totalCompletedTasks,
                round2(totalCompletedHours.doubleValue()),
                avgTasks,
                avgHours,
                sprintItems
        );
    }

    public SprintBurndownResponse getSprintBurndown(Long sprintId) {
        return getSprintBurndown(sprintId, null);
    }

    public SprintBurndownResponse getSprintBurndown(Long sprintId, LocalDate referenceDate) {
        Sprint sprint = sprintService.findSprintEntityById(sprintId);
        LocalDate startDate = sprint.getStartDate();
        LocalDate endDate = sprint.getEndDate();
        if (startDate == null || endDate == null || endDate.isBefore(startDate)) {
            throw new InvalidSprintStateException("Sprint dates are invalid for burndown calculation");
        }

        LocalDate effectiveReferenceDate;
        if (referenceDate != null) {
            effectiveReferenceDate = referenceDate;
        } else if (sprint.getStatus() == SprintStatus.COMPLETED) {
            effectiveReferenceDate = endDate;
        } else {
            effectiveReferenceDate = LocalDate.now();
        }

        List<Task> sprintTasks = taskRepository.findBySprintIdOrderByIdAsc(sprintId);
        if (sprintTasks == null) {
            sprintTasks = new ArrayList<>();
        }

        int totalTasks = sprintTasks.size();
        BigDecimal totalEstimated = BigDecimal.ZERO;
        int currentCompletedTasks = 0;
        BigDecimal currentCompletedHours = BigDecimal.ZERO;

        for (Task task : sprintTasks) {
            BigDecimal est = task.getEstimatedHours() != null
                    ? BigDecimal.valueOf(task.getEstimatedHours())
                    : BigDecimal.ZERO;
            totalEstimated = totalEstimated.add(est);

            if (isTaskCompletedAsOf(task, effectiveReferenceDate, effectiveReferenceDate)) {
                currentCompletedTasks++;
                currentCompletedHours = currentCompletedHours.add(est);
            }
        }

        int remainingTasks = totalTasks - currentCompletedTasks;
        BigDecimal remainingHours = totalEstimated.subtract(currentCompletedHours);
        if (remainingHours.compareTo(BigDecimal.ZERO) < 0) {
            remainingHours = BigDecimal.ZERO;
        }

        long totalDays = ChronoUnit.DAYS.between(startDate, endDate) + 1;
        long intervals = totalDays > 1 ? totalDays - 1 : 0;

        List<BurndownDataPointResponse> dataPoints = new ArrayList<>();
        for (long dayOffset = 0; dayOffset < totalDays; dayOffset++) {
            LocalDate currentDate = startDate.plusDays(dayOffset);
            double idealRemainingTasks;
            double idealRemainingHours;
            if (intervals == 0) {
                idealRemainingTasks = 0.0;
                idealRemainingHours = 0.0;
            } else {
                double fractionRemaining = (double) (intervals - dayOffset) / (double) intervals;
                idealRemainingTasks = round2(totalTasks * fractionRemaining);
                idealRemainingHours = round2(totalEstimated.doubleValue() * fractionRemaining);
            }

            Integer actualRemainingTasks = null;
            Double actualRemainingHours = null;
            int completedOnDate = 0;
            BigDecimal completedHoursOnDate = BigDecimal.ZERO;

            if (!currentDate.isAfter(effectiveReferenceDate)) {
                int remainingCount = 0;
                BigDecimal remainingEst = BigDecimal.ZERO;

                for (Task task : sprintTasks) {
                    BigDecimal est = task.getEstimatedHours() != null
                            ? BigDecimal.valueOf(task.getEstimatedHours())
                            : BigDecimal.ZERO;
                    LocalDate resolvedDate = resolveCompletionDate(task, effectiveReferenceDate);
                    if (resolvedDate != null && !resolvedDate.isAfter(currentDate)) {
                        if (resolvedDate.equals(currentDate)) {
                            completedOnDate++;
                            completedHoursOnDate = completedHoursOnDate.add(est);
                        }
                    } else {
                        remainingCount++;
                        remainingEst = remainingEst.add(est);
                    }
                }
                actualRemainingTasks = remainingCount;
                actualRemainingHours = round2(remainingEst.doubleValue());
            }

            dataPoints.add(new BurndownDataPointResponse(
                    currentDate,
                    idealRemainingTasks,
                    actualRemainingTasks,
                    idealRemainingHours,
                    actualRemainingHours,
                    completedOnDate,
                    round2(completedHoursOnDate.doubleValue())
            ));
        }

        Long projectId = sprint.getProject() != null ? sprint.getProject().getId() : null;
        return new SprintBurndownResponse(
                sprint.getId(),
                projectId,
                sprint.getName(),
                sprint.getStatus(),
                startDate,
                endDate,
                effectiveReferenceDate,
                totalTasks,
                currentCompletedTasks,
                remainingTasks,
                round2(totalEstimated.doubleValue()),
                round2(currentCompletedHours.doubleValue()),
                round2(remainingHours.doubleValue()),
                dataPoints
        );
    }

    public LeadTimeAnalyticsResponse getProjectLeadTime(Long projectId) {
        return getProjectLeadTime(projectId, null, null);
    }

    public LeadTimeAnalyticsResponse getProjectLeadTime(Long projectId, Long sprintId, TaskPriority priorityFilter) {
        Project project = projectService.findProjectEntityById(projectId);
        List<Task> tasks = resolveProjectTasks(projectId, sprintId);

        int totalTasks = 0;
        int completedCount = 0;
        double sumLeadHours = 0.0;
        double sumCycleHours = 0.0;
        int cycleCount = 0;
        Double minLeadHours = null;
        Double maxLeadHours = null;

        Map<TaskPriority, List<Double>> leadHoursByPriority = new EnumMap<>(TaskPriority.class);
        Map<TaskPriority, List<Double>> cycleHoursByPriority = new EnumMap<>(TaskPriority.class);
        for (TaskPriority p : TaskPriority.values()) {
            leadHoursByPriority.put(p, new ArrayList<>());
            cycleHoursByPriority.put(p, new ArrayList<>());
        }

        for (Task task : tasks) {
            if (task == null) {
                continue;
            }
            TaskPriority taskPriority = task.getPriority() != null ? task.getPriority() : TaskPriority.MEDIUM;
            if (priorityFilter != null && taskPriority != priorityFilter) {
                continue;
            }
            totalTasks++;

            if (isTaskCompleted(task) && task.getCreatedAt() != null && task.getResolvedAt() != null) {
                double leadHours = computeDurationHours(task.getCreatedAt(), task.getResolvedAt());
                completedCount++;
                sumLeadHours += leadHours;
                if (minLeadHours == null || leadHours < minLeadHours) {
                    minLeadHours = leadHours;
                }
                if (maxLeadHours == null || leadHours > maxLeadHours) {
                    maxLeadHours = leadHours;
                }
                leadHoursByPriority.get(taskPriority).add(leadHours);

                if (task.getStartedAt() != null) {
                    double cycleHours = computeDurationHours(task.getStartedAt(), task.getResolvedAt());
                    sumCycleHours += cycleHours;
                    cycleCount++;
                    cycleHoursByPriority.get(taskPriority).add(cycleHours);
                }
            }
        }

        double avgLeadHours = completedCount > 0 ? round2(sumLeadHours / completedCount) : 0.0;
        double avgLeadDays = completedCount > 0 ? round2((sumLeadHours / completedCount) / 24.0) : 0.0;
        double minLead = minLeadHours != null ? round2(minLeadHours) : 0.0;
        double maxLead = maxLeadHours != null ? round2(maxLeadHours) : 0.0;
        double avgCycleHours = cycleCount > 0 ? round2(sumCycleHours / cycleCount) : 0.0;

        List<PriorityLeadTimeResponse> byPriority = new ArrayList<>();
        for (TaskPriority p : TaskPriority.values()) {
            if (priorityFilter != null && p != priorityFilter) {
                continue;
            }
            List<Double> pLeads = leadHoursByPriority.get(p);
            List<Double> pCycles = cycleHoursByPriority.get(p);
            double pAvgLead = 0.0;
            if (!pLeads.isEmpty()) {
                double pSum = 0.0;
                for (Double d : pLeads) {
                    pSum += d;
                }
                pAvgLead = round2(pSum / pLeads.size());
            }
            double pAvgCycle = 0.0;
            if (!pCycles.isEmpty()) {
                double cSum = 0.0;
                for (Double d : pCycles) {
                    cSum += d;
                }
                pAvgCycle = round2(cSum / pCycles.size());
            }
            byPriority.add(new PriorityLeadTimeResponse(p, pLeads.size(), pAvgLead, pAvgCycle));
        }

        return new LeadTimeAnalyticsResponse(
                project.getId(),
                project.getName(),
                sprintId,
                priorityFilter,
                totalTasks,
                completedCount,
                avgLeadHours,
                avgLeadDays,
                minLead,
                maxLead,
                avgCycleHours,
                byPriority
        );
    }

    public ProjectWorkloadResponse getProjectWorkload(Long projectId) {
        return getProjectWorkload(projectId, null, null);
    }

    public ProjectWorkloadResponse getProjectWorkload(Long projectId, Long sprintId, LocalDate referenceDate) {
        Project project = projectService.findProjectEntityById(projectId);
        LocalDate effectiveDate = referenceDate != null ? referenceDate : LocalDate.now();
        List<Task> tasks = resolveProjectTasks(projectId, sprintId);
        Map<Long, BigDecimal> loggedHoursByTaskId = aggregateLoggedHoursByTask(projectId);
        Map<String, String> userNamesByEmailLower = loadUserNamesByEmailLower();

        int totalTasks = 0;
        int assignedTaskCount = 0;
        int unassignedTaskCount = 0;
        BigDecimal totalEstimatedHours = BigDecimal.ZERO;
        BigDecimal totalLoggedHours = BigDecimal.ZERO;
        BigDecimal unassignedEstimatedHours = BigDecimal.ZERO;
        BigDecimal unassignedLoggedHours = BigDecimal.ZERO;

        Map<String, AssigneeAccumulator> accumulators = new LinkedHashMap<>();

        for (Task task : tasks) {
            if (task == null) {
                continue;
            }
            totalTasks++;
            BigDecimal est = task.getEstimatedHours() != null
                    ? BigDecimal.valueOf(task.getEstimatedHours())
                    : BigDecimal.ZERO;
            BigDecimal logged = task.getId() != null
                    ? loggedHoursByTaskId.getOrDefault(task.getId(), BigDecimal.ZERO)
                    : BigDecimal.ZERO;

            totalEstimatedHours = totalEstimatedHours.add(est);
            totalLoggedHours = totalLoggedHours.add(logged);

            String rawAssignee = task.getAssigneeEmail();
            if (rawAssignee == null || rawAssignee.trim().isEmpty()) {
                unassignedTaskCount++;
                unassignedEstimatedHours = unassignedEstimatedHours.add(est);
                unassignedLoggedHours = unassignedLoggedHours.add(logged);
                continue;
            }

            assignedTaskCount++;
            String trimmedEmail = rawAssignee.trim();
            String key = trimmedEmail.toLowerCase();
            AssigneeAccumulator acc = accumulators.get(key);
            if (acc == null) {
                String resolvedName = userNamesByEmailLower.getOrDefault(key, trimmedEmail);
                acc = new AssigneeAccumulator(trimmedEmail, resolvedName);
                accumulators.put(key, acc);
            }
            acc.recordTask(task, est, logged, effectiveDate);
        }

        List<AssigneeWorkloadResponse> assignees = new ArrayList<>();
        for (AssigneeAccumulator acc : accumulators.values()) {
            double share = totalTasks > 0
                    ? round2((acc.totalTasks * 100.0) / totalTasks)
                    : 0.0;
            assignees.add(acc.toResponse(share));
        }

        assignees.sort(Comparator.comparingInt(AssigneeWorkloadResponse::getTotalTasks).reversed()
                .thenComparing(AssigneeWorkloadResponse::getAssigneeEmail, String.CASE_INSENSITIVE_ORDER));

        return new ProjectWorkloadResponse(
                project.getId(),
                project.getName(),
                sprintId,
                effectiveDate,
                totalTasks,
                assignedTaskCount,
                unassignedTaskCount,
                round2(totalEstimatedHours.doubleValue()),
                round2(totalLoggedHours.doubleValue()),
                round2(unassignedEstimatedHours.doubleValue()),
                round2(unassignedLoggedHours.doubleValue()),
                assignees
        );
    }

    private List<Task> resolveProjectTasks(Long projectId, Long sprintId) {
        if (sprintId != null) {
            Sprint sprint = sprintService.findSprintEntityById(sprintId);
            Long sprintProjectId = sprint.getProject() != null ? sprint.getProject().getId() : null;
            if (!Objects.equals(projectId, sprintProjectId)) {
                throw new IllegalArgumentException(
                        "Sprint " + sprintId + " does not belong to project " + projectId
                );
            }
            List<Task> sprintTasks = taskRepository.findBySprintIdOrderByIdAsc(sprintId);
            return sprintTasks != null ? sprintTasks : new ArrayList<>();
        }
        List<Task> projectTasks = taskRepository.findByProjectId(projectId);
        return projectTasks != null ? projectTasks : new ArrayList<>();
    }

    private Map<Long, BigDecimal> aggregateLoggedHoursByTask(Long projectId) {
        Map<Long, BigDecimal> map = new HashMap<>();
        if (workLogRepository == null) {
            return map;
        }
        List<WorkLog> workLogs = workLogRepository.findByTaskProjectIdOrderByWorkDateDescIdDesc(projectId);
        if (workLogs == null) {
            return map;
        }
        for (WorkLog wl : workLogs) {
            if (wl != null && wl.getTask() != null && wl.getTask().getId() != null && wl.getSpentHours() != null) {
                Long taskId = wl.getTask().getId();
                BigDecimal current = map.getOrDefault(taskId, BigDecimal.ZERO);
                map.put(taskId, current.add(BigDecimal.valueOf(wl.getSpentHours())));
            }
        }
        return map;
    }

    private Map<String, String> loadUserNamesByEmailLower() {
        Map<String, String> map = new HashMap<>();
        if (userRepository == null) {
            return map;
        }
        List<User> users = userRepository.findAll();
        if (users == null) {
            return map;
        }
        for (User user : users) {
            if (user != null && user.getEmail() != null && !user.getEmail().trim().isEmpty()) {
                String key = user.getEmail().trim().toLowerCase();
                String name = (user.getName() != null && !user.getName().trim().isEmpty())
                        ? user.getName().trim()
                        : user.getEmail().trim();
                map.put(key, name);
            }
        }
        return map;
    }

    private boolean isTaskCompleted(Task task) {
        return task != null && (task.getStatus() == TaskStatus.DONE || task.getStatus() == TaskStatus.ARCHIVED);
    }

    private boolean isTaskCompletedAsOf(Task task, LocalDate date, LocalDate fallbackDate) {
        LocalDate resolvedDate = resolveCompletionDate(task, fallbackDate);
        return resolvedDate != null && !resolvedDate.isAfter(date);
    }

    private LocalDate resolveCompletionDate(Task task, LocalDate fallbackDate) {
        if (!isTaskCompleted(task)) {
            return null;
        }
        if (task.getResolvedAt() != null) {
            return task.getResolvedAt().toLocalDate();
        }
        if (task.getCreatedAt() != null) {
            return task.getCreatedAt().toLocalDate();
        }
        return fallbackDate;
    }

    private double computeDurationHours(LocalDateTime from, LocalDateTime to) {
        if (from == null || to == null) {
            return 0.0;
        }
        long seconds = Duration.between(from, to).getSeconds();
        if (seconds <= 0L) {
            return 0.0;
        }
        return seconds / 3600.0;
    }

    private double round2(double value) {
        if (!Double.isFinite(value)) {
            return 0.0;
        }
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private static final class AssigneeAccumulator {

        private final String assigneeEmail;
        private final String assigneeName;
        private int totalTasks;
        private int backlogCount;
        private int todoCount;
        private int inProgressCount;
        private int inReviewCount;
        private int blockedCount;
        private int doneCount;
        private int archivedCount;
        private int activeTaskCount;
        private int overdueCount;
        private BigDecimal totalEstimatedHours = BigDecimal.ZERO;
        private BigDecimal totalLoggedHours = BigDecimal.ZERO;

        private AssigneeAccumulator(String assigneeEmail, String assigneeName) {
            this.assigneeEmail = assigneeEmail;
            this.assigneeName = assigneeName;
        }

        private void recordTask(Task task, BigDecimal est, BigDecimal logged, LocalDate referenceDate) {
            totalTasks++;
            totalEstimatedHours = totalEstimatedHours.add(est);
            totalLoggedHours = totalLoggedHours.add(logged);

            TaskStatus status = task.getStatus() != null ? task.getStatus() : TaskStatus.TODO;
            switch (status) {
                case BACKLOG:
                    backlogCount++;
                    break;
                case TODO:
                    todoCount++;
                    break;
                case IN_PROGRESS:
                    inProgressCount++;
                    break;
                case IN_REVIEW:
                    inReviewCount++;
                    break;
                case BLOCKED:
                    blockedCount++;
                    break;
                case DONE:
                    doneCount++;
                    break;
                case ARCHIVED:
                    archivedCount++;
                    break;
                default:
                    break;
            }

            if (status != TaskStatus.DONE && status != TaskStatus.ARCHIVED) {
                activeTaskCount++;
                if (task.getDueDate() != null && task.getDueDate().isBefore(referenceDate)) {
                    overdueCount++;
                }
            }
        }

        private AssigneeWorkloadResponse toResponse(double workloadSharePercentage) {
            double est = BigDecimal.valueOf(totalEstimatedHours.doubleValue())
                    .setScale(2, RoundingMode.HALF_UP)
                    .doubleValue();
            double logged = BigDecimal.valueOf(totalLoggedHours.doubleValue())
                    .setScale(2, RoundingMode.HALF_UP)
                    .doubleValue();
            return new AssigneeWorkloadResponse(
                    assigneeEmail,
                    assigneeName,
                    totalTasks,
                    backlogCount,
                    todoCount,
                    inProgressCount,
                    inReviewCount,
                    blockedCount,
                    doneCount,
                    archivedCount,
                    activeTaskCount,
                    overdueCount,
                    est,
                    logged,
                    workloadSharePercentage
            );
        }
    }
}