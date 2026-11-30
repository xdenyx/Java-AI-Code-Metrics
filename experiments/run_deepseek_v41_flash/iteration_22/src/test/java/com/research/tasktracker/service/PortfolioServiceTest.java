package com.research.tasktracker.service;

import com.research.tasktracker.dto.PortfolioEntryResponse;
import com.research.tasktracker.dto.PortfolioReportResponse;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.WorkLogRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PortfolioServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private WorkLogRepository workLogRepository;

    @InjectMocks
    private PortfolioService portfolioService;

    private Project project(Long id, String name) {
        Project project = new Project(name, name + " desc");
        project.setId(id);
        return project;
    }

    private Task task(Long id, Project project, TaskStatus status, Double estimated) {
        Task task = new Task(project, "Task " + id);
        task.setId(id);
        task.setStatus(status);
        task.setEstimatedHours(estimated);
        return task;
    }

    @Test
    void emptyPortfolioReturnsZeros() {
        when(projectRepository.findAll()).thenReturn(new ArrayList<>());

        PortfolioReportResponse response = portfolioService.portfolioReport();

        assertEquals(0, response.getTotalProjects());
        assertEquals(0, response.getTotalTasks());
        assertEquals(0, response.getCompletedTasks());
        assertEquals(0, response.getOpenTasks());
        assertEquals(0, response.getOverdueTasks());
        assertEquals(0.0, response.getEstimatedHours(), 0.001);
        assertEquals(0.0, response.getLoggedHours(), 0.001);
        assertTrue(response.getProjects().isEmpty());
    }

    @Test
    void portfolioAggregatesAcrossProjects() {
        Project p1 = project(1L, "Alpha");
        Project p2 = project(2L, "Beta");
        when(projectRepository.findAll()).thenReturn(List.of(p1, p2));

        Task done = task(10L, p1, TaskStatus.DONE, 3.0);
        Task open = task(11L, p1, TaskStatus.TODO, 2.0);
        open.setDueDate(LocalDate.now().minusDays(2));
        when(taskRepository.findByProjectId(1L)).thenReturn(List.of(done, open));

        Task open2 = task(20L, p2, TaskStatus.IN_PROGRESS, 5.0);
        when(taskRepository.findByProjectId(2L)).thenReturn(List.of(open2));

        when(workLogRepository.sumHoursByProjectId(1L)).thenReturn(2.5);
        when(workLogRepository.sumHoursByProjectId(2L)).thenReturn(null);

        PortfolioReportResponse response = portfolioService.portfolioReport();

        assertEquals(2, response.getTotalProjects());
        assertEquals(3, response.getTotalTasks());
        assertEquals(1, response.getCompletedTasks());
        assertEquals(2, response.getOpenTasks());
        assertEquals(1, response.getOverdueTasks());
        assertEquals(10.0, response.getEstimatedHours(), 0.01);
        assertEquals(2.5, response.getLoggedHours(), 0.01);
        assertEquals(2, response.getProjects().size());

        PortfolioEntryResponse alpha = response.getProjects().get(0);
        assertEquals(1L, alpha.getProjectId());
        assertEquals("Alpha", alpha.getProjectName());
        assertEquals(2, alpha.getTotalTasks());
        assertEquals(1, alpha.getCompletedTasks());
        assertEquals(1, alpha.getOpenTasks());
        assertEquals(1, alpha.getOverdueTasks());
        assertEquals(5.0, alpha.getEstimatedHours(), 0.01);
        assertEquals(2.5, alpha.getLoggedHours(), 0.01);

        PortfolioEntryResponse beta = response.getProjects().get(1);
        assertEquals(2L, beta.getProjectId());
        assertEquals(1, beta.getTotalTasks());
        assertEquals(0, beta.getCompletedTasks());
        assertEquals(1, beta.getOpenTasks());
    }
}
