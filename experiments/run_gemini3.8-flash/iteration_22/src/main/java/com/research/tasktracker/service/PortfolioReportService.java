package com.research.tasktracker.service;

import com.research.tasktracker.dto.PortfolioReportResponse;
import com.research.tasktracker.dto.ProjectPortfolioSummaryResponse;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class PortfolioReportService {

    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final SprintRepository sprintRepository;

    public PortfolioReportService(ProjectRepository projectRepository,
                                  TaskRepository taskRepository,
                                  SprintRepository sprintRepository) {
        this.projectRepository = projectRepository;
        this.taskRepository = taskRepository;
        this.sprintRepository = sprintRepository;
    }

    public PortfolioReportResponse getPortfolioReport(List<Long> projectIds, String ownerEmail) {
        List<Project> allProjects = projectRepository.findAll();
        List<Project> filteredProjects = new ArrayList<Project>();

        for (Project p : allProjects) {
            if (projectIds != null && !projectIds.isEmpty() && !projectIds.contains(p.getId())) {
                continue;
            }
            if (ownerEmail != null && !ownerEmail.trim().isEmpty()) {
                String pOwner = p.getOwnerEmail();
                if (pOwner == null || !pOwner.trim().equalsIgnoreCase(ownerEmail.trim())) {
                    continue;
                }
            }
            filteredProjects.add(p);
        }

        int totalProjects = filteredProjects.size();
        int grandTotalTasks = 0;
        int grandTotalCompleted = 0;
        int grandTotalOpen = 0;
        int grandTotalOverdue = 0;
        double grandTotalEstimated = 0.0;
        double grandTotalLogged = 0.0;

        Map<String, Integer> globalStatusCounts = new LinkedHashMap<String, Integer>();
        for (TaskStatus ts : TaskStatus.values()) {
            globalStatusCounts.put(ts.name(), 0);
        }

        Map<String, Integer> globalPriorityCounts = new LinkedHashMap<String, Integer>();
        for (TaskPriority tp : TaskPriority.values()) {
            globalPriorityCounts.put(tp.name(), 0);
        }

        List<ProjectPortfolioSummaryResponse> summaries = new ArrayList<ProjectPortfolioSummaryResponse>();

        for (Project project : filteredProjects) {
            List<Task> tasks = taskRepository.findByProjectId(project.getId());
            List<Sprint> sprints = sprintRepository.findByProjectId(project.getId());

            int pTotalTasks = tasks.size();
            int pCompletedTasks = 0;
            int pOpenTasks = 0;
            int pOverdueTasks = 0;
            double pEstimated = 0.0;
            double pLogged = 0.0;

            for (Task t : tasks) {
                double est = t.getEstimatedHours() != null ? t.getEstimatedHours() : 0.0;
                double log = t.calculateTotalLoggedHours();
                pEstimated += est;
                pLogged += log;

                if (t.getStatus() == TaskStatus.DONE) {
                    pCompletedTasks++;
                } else if (t.getStatus() != TaskStatus.ARCHIVED) {
                    pOpenTasks++;
                }

                if (t.isOverdue()) {
                    pOverdueTasks++;
                }

                String sName = t.getStatus().name();
                globalStatusCounts.put(sName, globalStatusCounts.getOrDefault(sName, 0) + 1);

                String pName = t.getPriority() != null ? t.getPriority().name() : TaskPriority.MEDIUM.name();
                globalPriorityCounts.put(pName, globalPriorityCounts.getOrDefault(pName, 0) + 1);
            }

            pEstimated = round(pEstimated);
            pLogged = round(pLogged);
            double pRemaining = Math.max(0.0, round(pEstimated - pLogged));
            double pProgress = pTotalTasks > 0 ? round(((double) pCompletedTasks / pTotalTasks) * 100.0) : 0.0;

            int activeSprintCount = 0;
            for (Sprint s : sprints) {
                if (s.getStatus() == SprintStatus.ACTIVE) {
                    activeSprintCount++;
                }
            }

            String healthStatus = determineHealthStatus(pTotalTasks, pCompletedTasks, pOverdueTasks, pRemaining, pEstimated);

            ProjectPortfolioSummaryResponse summary = new ProjectPortfolioSummaryResponse();
            summary.setProjectId(project.getId());
            summary.setProjectName(project.getName());
            summary.setOwnerEmail(project.getOwnerEmail());
            summary.setTotalTasks(pTotalTasks);
            summary.setCompletedTasks(pCompletedTasks);
            summary.setOpenTasks(pOpenTasks);
            summary.setOverdueTasks(pOverdueTasks);
            summary.setEstimatedHours(pEstimated);
            summary.setLoggedHours(pLogged);
            summary.setRemainingHours(pRemaining);
            summary.setProgressPercentage(pProgress);
            summary.setSprintCount(sprints.size());
            summary.setActiveSprintCount(activeSprintCount);
            summary.setHealthStatus(healthStatus);

            summaries.add(summary);

            grandTotalTasks += pTotalTasks;
            grandTotalCompleted += pCompletedTasks;
            grandTotalOpen += pOpenTasks;
            grandTotalOverdue += pOverdueTasks;
            grandTotalEstimated += pEstimated;
            grandTotalLogged += pLogged;
        }

        grandTotalEstimated = round(grandTotalEstimated);
        grandTotalLogged = round(grandTotalLogged);
        double grandTotalRemaining = Math.max(0.0, round(grandTotalEstimated - grandTotalLogged));
        double overallProgress = grandTotalTasks > 0 ? round(((double) grandTotalCompleted / grandTotalTasks) * 100.0) : 0.0;

        PortfolioReportResponse report = new PortfolioReportResponse();
        report.setTotalProjects(totalProjects);
        report.setTotalTasks(grandTotalTasks);
        report.setTotalCompletedTasks(grandTotalCompleted);
        report.setTotalOpenTasks(grandTotalOpen);
        report.setTotalOverdueTasks(grandTotalOverdue);
        report.setTotalEstimatedHours(grandTotalEstimated);
        report.setTotalLoggedHours(grandTotalLogged);
        report.setTotalRemainingHours(grandTotalRemaining);
        report.setOverallProgressPercentage(overallProgress);
        report.setTasksByStatus(globalStatusCounts);
        report.setTasksByPriority(globalPriorityCounts);
        report.setProjectSummaries(summaries);

        return report;
    }

    private String determineHealthStatus(int total, int completed, int overdue, double remainingHours, double estimatedHours) {
        if (total == 0) {
            return "NOT_STARTED";
        }
        if (completed == total) {
            return "COMPLETED";
        }
        if (overdue > 0) {
            return "AT_RISK";
        }
        if (estimatedHours > 0.0 && remainingHours > estimatedHours * 0.8 && completed == 0) {
            return "NEEDS_ATTENTION";
        }
        return "ON_TRACK";
    }

    private double round(double val) {
        if (Double.isNaN(val) || Double.isInfinite(val)) {
            return 0.0;
        }
        return Math.round(val * 100.0) / 100.0;
    }
}
