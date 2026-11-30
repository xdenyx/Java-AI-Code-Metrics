package com.research.tasktracker.service;

import com.research.tasktracker.dto.PortfolioProjectSummaryResponse;
import com.research.tasktracker.dto.PortfolioReportResponse;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.WorkLog;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.WorkLogRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PortfolioReportService {

    private final ProjectRepository projectRepository;
    private final ProjectService projectService;
    private final TaskRepository taskRepository;
    private final SprintRepository sprintRepository;
    private final LabelRepository labelRepository;
    private final WorkLogRepository workLogRepository;

    @Autowired
    public PortfolioReportService(
            ProjectRepository projectRepository,
            ProjectService projectService,
            TaskRepository taskRepository,
            SprintRepository sprintRepository,
            LabelRepository labelRepository,
            WorkLogRepository workLogRepository) {
        this.projectRepository = projectRepository;
        this.projectService = projectService;
        this.taskRepository = taskRepository;
        this.sprintRepository = sprintRepository;
        this.labelRepository = labelRepository;
        this.workLogRepository = workLogRepository;
    }

    public PortfolioReportResponse getPortfolioReport(
            Boolean includeArchived,
            List<Long> projectIds,
            LocalDate referenceDate) {
        boolean effectiveIncludeArchived = Boolean.TRUE.equals(includeArchived);
        LocalDate effectiveDate = referenceDate != null ? referenceDate : LocalDate.now();

        List<Project> targetProjects = resolveTargetProjects(effectiveIncludeArchived, projectIds);

        Map<String, Integer> tasksByStatus = new LinkedHashMap<>();
        for (TaskStatus status : TaskStatus.values()) {
            tasksByStatus.put(status.name(), 0);
        }
        Map<String, Integer> tasksByPriority = new LinkedHashMap<>();
        for (TaskPriority priority : TaskPriority.values()) {
            tasksByPriority.put(priority.name(), 0);
        }

        int activeProjects = 0;
        int archivedProjects = 0;
        int totalTasks = 0;
        int completedTasks = 0;
        int activeTasks = 0;
        int overdueTasks = 0;
        int blockedTasks = 0;
        int slaBreachedTasks = 0;
        BigDecimal totalEstimated = BigDecimal.ZERO;
        BigDecimal totalLogged = BigDecimal.ZERO;

        List<PortfolioProjectSummaryResponse> projectSummaries = new ArrayList<>();

        for (Project project : targetProjects) {
            if (project.isArchived()) {
                archivedProjects++;
            } else {
                activeProjects++;
            }

            Long pid = project.getId();
            List<Task> tasks = taskRepository.findByProjectId(pid);
            List<Sprint> sprints = sprintRepository.findByProjectIdOrderByStartDateAscIdAsc(pid);
            List<Label> labels = labelRepository.findByProjectIdOrderByNameAscIdAsc(pid);
            List<WorkLog> workLogs = workLogRepository.findByTaskProjectIdOrderByWorkDateDescIdDesc(pid);

            BigDecimal projLogged = BigDecimal.ZERO;
            if (workLogs != null) {
                for (WorkLog wl : workLogs) {
                    if (wl != null && wl.getSpentHours() != null) {
                        projLogged = projLogged.add(BigDecimal.valueOf(wl.getSpentHours()));
                    }
                }
            }

            int projTotalTasks = 0;
            int projTodo = 0;
            int projInProgress = 0;
            int projInReview = 0;
            int projBlocked = 0;
            int projDone = 0;
            int projCompleted = 0;
            int projOverdue = 0;
            int projSlaBreached = 0;
            BigDecimal projEstimated = BigDecimal.ZERO;

            if (tasks != null) {
                for (Task task : tasks) {
                    if (task == null || task.isDeleted()) {
                        continue;
                    }
                    projTotalTasks++;
                    totalTasks++;

                    TaskStatus status = task.getStatus() != null ? task.getStatus() : TaskStatus.TODO;
                    TaskPriority priority = task.getPriority() != null ? task.getPriority() : TaskPriority.MEDIUM;

                    tasksByStatus.put(status.name(), tasksByStatus.getOrDefault(status.name(), 0) + 1);
                    tasksByPriority.put(priority.name(), tasksByPriority.getOrDefault(priority.name(), 0) + 1);

                    switch (status) {
                        case TODO:
                            projTodo++;
                            break;
                        case IN_PROGRESS:
                            projInProgress++;
                            break;
                        case IN_REVIEW:
                            projInReview++;
                            break;
                        case BLOCKED:
                            projBlocked++;
                            blockedTasks++;
                            break;
                        case DONE:
                            projDone++;
                            break;
                        default:
                            break;
                    }

                    if (status == TaskStatus.DONE || status == TaskStatus.ARCHIVED) {
                        projCompleted++;
                        completedTasks++;
                    } else {
                        activeTasks++;
                        if (task.getDueDate() != null && task.getDueDate().isBefore(effectiveDate)) {
                            projOverdue++;
                            overdueTasks++;
                        }
                    }

                    if (task.isSlaBreached()) {
                        projSlaBreached++;
                        slaBreachedTasks++;
                    }

                    if (task.getEstimatedHours() != null) {
                        projEstimated = projEstimated.add(BigDecimal.valueOf(task.getEstimatedHours()));
                    }
                }
            }

            int totalSprints = 0;
            int activeSprints = 0;
            int completedSprints = 0;
            if (sprints != null) {
                for (Sprint sprint : sprints) {
                    if (sprint == null) {
                        continue;
                    }
                    totalSprints++;
                    if (sprint.getStatus() == SprintStatus.ACTIVE) {
                        activeSprints++;
                    } else if (sprint.getStatus() == SprintStatus.COMPLETED) {
                        completedSprints++;
                    }
                }
            }

            int totalLabels = labels != null ? labels.size() : 0;
            double projCompletionRate = projTotalTasks > 0
                    ? round2((projCompleted * 100.0) / projTotalTasks)
                    : 0.0;

            totalEstimated = totalEstimated.add(projEstimated);
            totalLogged = totalLogged.add(projLogged);

            projectSummaries.add(new PortfolioProjectSummaryResponse(
                    project.getId(),
                    project.getName(),
                    project.getOwnerEmail(),
                    project.isArchived(),
                    projTotalTasks,
                    projTodo,
                    projInProgress,
                    projInReview,
                    projBlocked,
                    projDone,
                    projOverdue,
                    projSlaBreached,
                    projCompletionRate,
                    round2(projEstimated.doubleValue()),
                    round2(projLogged.doubleValue()),
                    totalSprints,
                    activeSprints,
                    completedSprints,
                    totalLabels
            ));
        }

        projectSummaries.sort(Comparator.comparing(PortfolioProjectSummaryResponse::getProjectId,
                Comparator.nullsLast(Comparator.naturalOrder())));

        double overallCompletionRate = totalTasks > 0
                ? round2((completedTasks * 100.0) / totalTasks)
                : 0.0;

        return new PortfolioReportResponse(
                effectiveDate,
                effectiveIncludeArchived,
                projectSummaries.size(),
                activeProjects,
                archivedProjects,
                totalTasks,
                completedTasks,
                activeTasks,
                overdueTasks,
                blockedTasks,
                slaBreachedTasks,
                overallCompletionRate,
                round2(totalEstimated.doubleValue()),
                round2(totalLogged.doubleValue()),
                tasksByStatus,
                tasksByPriority,
                projectSummaries
        );
    }

    private List<Project> resolveTargetProjects(boolean includeArchived, List<Long> projectIds) {
        List<Project> result = new ArrayList<>();
        if (projectIds != null && !projectIds.isEmpty()) {
            Set<Long> uniqueIds = new LinkedHashSet<>();
            for (Long id : projectIds) {
                if (id == null) {
                    throw new IllegalArgumentException("projectIds must not contain null");
                }
                uniqueIds.add(id);
            }
            for (Long id : uniqueIds) {
                Project project = projectService.findProjectEntityById(id);
                if (!includeArchived && project.isArchived()) {
                    continue;
                }
                result.add(project);
            }
            return result;
        }

        List<Project> allProjects = projectRepository.findAll();
        if (allProjects != null) {
            for (Project project : allProjects) {
                if (project == null || project.isDeleted()) {
                    continue;
                }
                if (!includeArchived && project.isArchived()) {
                    continue;
                }
                result.add(project);
            }
        }
        return result;
    }

    private double round2(double value) {
        if (!Double.isFinite(value)) {
            return 0.0;
        }
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
