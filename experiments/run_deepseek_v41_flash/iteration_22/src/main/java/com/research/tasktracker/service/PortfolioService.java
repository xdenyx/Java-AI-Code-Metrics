package com.research.tasktracker.service;

import com.research.tasktracker.dto.PortfolioEntryResponse;
import com.research.tasktracker.dto.PortfolioReportResponse;
import com.research.tasktracker.mapper.DtoMapper;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.WorkLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class PortfolioService {

    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final WorkLogRepository workLogRepository;

    public PortfolioService(ProjectRepository projectRepository,
                            TaskRepository taskRepository,
                            WorkLogRepository workLogRepository) {
        this.projectRepository = projectRepository;
        this.taskRepository = taskRepository;
        this.workLogRepository = workLogRepository;
    }

    public PortfolioReportResponse portfolioReport() {
        List<Project> projects = projectRepository.findAll();
        PortfolioReportResponse response = new PortfolioReportResponse();
        List<PortfolioEntryResponse> entries = new ArrayList<>();
        int totalTasks = 0;
        int totalCompleted = 0;
        int totalOverdue = 0;
        double totalEstimated = 0.0;
        double totalLogged = 0.0;

        if (projects != null) {
            for (Project project : projects) {
                PortfolioEntryResponse entry = new PortfolioEntryResponse();
                entry.setProjectId(project.getId());
                entry.setProjectName(project.getName());

                List<Task> tasks = taskRepository.findByProjectId(project.getId());
                int completed = 0;
                int open = 0;
                int overdue = 0;
                double estimated = 0.0;
                int count = 0;
                if (tasks != null) {
                    count = tasks.size();
                    for (Task task : tasks) {
                        if (task.getEstimatedHours() != null) {
                            estimated += task.getEstimatedHours().doubleValue();
                        }
                        if (task.getStatus() == TaskStatus.DONE) {
                            completed++;
                        } else {
                            open++;
                            if (DtoMapper.isOverdue(task)) {
                                overdue++;
                            }
                        }
                    }
                }
                Double loggedSum = workLogRepository.sumHoursByProjectId(project.getId());
                double logged = loggedSum == null ? 0.0 : loggedSum.doubleValue();

                entry.setTotalTasks(count);
                entry.setCompletedTasks(completed);
                entry.setOpenTasks(open);
                entry.setOverdueTasks(overdue);
                entry.setEstimatedHours(round(estimated));
                entry.setLoggedHours(round(logged));
                entries.add(entry);

                totalTasks += count;
                totalCompleted += completed;
                totalOverdue += overdue;
                totalEstimated += estimated;
                totalLogged += logged;
            }
        }

        response.setTotalProjects(projects == null ? 0 : projects.size());
        response.setTotalTasks(totalTasks);
        response.setCompletedTasks(totalCompleted);
        response.setOpenTasks(totalTasks - totalCompleted);
        response.setOverdueTasks(totalOverdue);
        response.setEstimatedHours(round(totalEstimated));
        response.setLoggedHours(round(totalLogged));
        response.setProjects(entries);
        return response;
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
