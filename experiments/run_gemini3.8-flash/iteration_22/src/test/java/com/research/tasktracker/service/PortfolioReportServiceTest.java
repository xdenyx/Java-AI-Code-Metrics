package com.research.tasktracker.service;

import com.research.tasktracker.dto.PortfolioReportResponse;
import com.research.tasktracker.dto.ProjectPortfolioSummaryResponse;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.dto.SprintRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.WorkLogRequest;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
@WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
public class PortfolioReportServiceTest {

    @Autowired
    private PortfolioReportService portfolioReportService;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private TaskService taskService;

    @Autowired
    private SprintService sprintService;

    @Autowired
    private WorkLogService workLogService;

    private Long project1Id;
    private Long project2Id;

    @BeforeEach
    public void setup() {
        ProjectResponse p1 = projectService.createProject(new ProjectRequest("Alpha Project", "Alpha desc", "alpha_owner@corp.com"));
        this.project1Id = p1.getId();

        ProjectResponse p2 = projectService.createProject(new ProjectRequest("Beta Project", "Beta desc", "beta_owner@corp.com"));
        this.project2Id = p2.getId();

        // Project 1 tasks
        var t1 = taskService.createTask(project1Id, new TaskRequest("Task 1", "Desc 1", TaskStatus.DONE, TaskPriority.HIGH, LocalDate.now().plusDays(2), "dev1@corp.com", null, null, 10.0));
        workLogService.createWorkLog(t1.getId(), new WorkLogRequest(10.0, LocalDate.now(), "Finished task 1"));

        var t2 = taskService.createTask(project1Id, new TaskRequest("Task 2", "Desc 2", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, LocalDate.now().minusDays(2), "dev2@corp.com", null, null, 6.0));
        workLogService.createWorkLog(t2.getId(), new WorkLogRequest(2.0, LocalDate.now(), "Working on task 2"));

        sprintService.createSprint(project1Id, new SprintRequest("Alpha Sprint 1", "Goal", SprintStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusDays(14)));

        // Project 2 tasks
        taskService.createTask(project2Id, new TaskRequest("Task Beta 1", "Desc", TaskStatus.TODO, TaskPriority.LOW, LocalDate.now().plusDays(5), "dev3@corp.com", null, null, 4.0));
    }

    @Test
    public void testGetPortfolioReportAggregatesAcrossAllProjects() {
        PortfolioReportResponse report = portfolioReportService.getPortfolioReport(null, null);

        assertNotNull(report);
        assertTrue(report.getTotalProjects() >= 2);
        assertTrue(report.getTotalTasks() >= 3);
        assertTrue(report.getTotalCompletedTasks() >= 1);
        assertTrue(report.getTotalOpenTasks() >= 2);
        assertTrue(report.getTotalOverdueTasks() >= 1); // t2 is overdue

        assertTrue(report.getTotalEstimatedHours() >= 20.0);
        assertTrue(report.getTotalLoggedHours() >= 12.0);
        assertTrue(report.getOverallProgressPercentage() > 0.0);

        assertNotNull(report.getTasksByStatus());
        assertTrue(report.getTasksByStatus().containsKey("DONE"));
        assertTrue(report.getTasksByStatus().containsKey("IN_PROGRESS"));
        assertTrue(report.getTasksByStatus().containsKey("TODO"));

        ProjectPortfolioSummaryResponse alphaSummary = report.getProjectSummaries().stream()
                .filter(p -> p.getProjectId().equals(project1Id))
                .findFirst().orElseThrow();

        assertEquals("Alpha Project", alphaSummary.getProjectName());
        assertEquals("alpha_owner@corp.com", alphaSummary.getOwnerEmail());
        assertEquals(2, alphaSummary.getTotalTasks());
        assertEquals(1, alphaSummary.getCompletedTasks());
        assertEquals(1, alphaSummary.getOpenTasks());
        assertEquals(1, alphaSummary.getOverdueTasks());
        assertEquals(16.0, alphaSummary.getEstimatedHours());
        assertEquals(12.0, alphaSummary.getLoggedHours());
        assertEquals(4.0, alphaSummary.getRemainingHours());
        assertEquals(50.0, alphaSummary.getProgressPercentage());
        assertEquals(1, alphaSummary.getActiveSprintCount());
        assertEquals("AT_RISK", alphaSummary.getHealthStatus()); // due to overdue task
    }

    @Test
    public void testFilterPortfolioByProjectIds() {
        PortfolioReportResponse report = portfolioReportService.getPortfolioReport(List.of(project2Id), null);

        assertEquals(1, report.getTotalProjects());
        assertEquals(1, report.getTotalTasks());
        assertEquals(0, report.getTotalCompletedTasks());
        assertEquals(1, report.getTotalOpenTasks());
        assertEquals(0, report.getTotalOverdueTasks());
        assertEquals(4.0, report.getTotalEstimatedHours());
        assertEquals(0.0, report.getTotalLoggedHours());
        assertEquals(4.0, report.getTotalRemainingHours());
        assertEquals(project2Id, report.getProjectSummaries().get(0).getProjectId());
    }

    @Test
    public void testFilterPortfolioByOwnerEmail() {
        PortfolioReportResponse report = portfolioReportService.getPortfolioReport(null, "alpha_owner@corp.com");

        assertEquals(1, report.getTotalProjects());
        assertEquals(project1Id, report.getProjectSummaries().get(0).getProjectId());
        assertEquals("Alpha Project", report.getProjectSummaries().get(0).getProjectName());
    }
}
