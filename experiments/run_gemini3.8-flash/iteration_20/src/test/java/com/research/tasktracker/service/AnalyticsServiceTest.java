package com.research.tasktracker.service;

import com.research.tasktracker.dto.LeadTimeResponse;
import com.research.tasktracker.dto.ProjectAnalyticsSummaryResponse;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.dto.ProjectVelocityResponse;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.SprintBurndownResponse;
import com.research.tasktracker.dto.SprintRequest;
import com.research.tasktracker.dto.SprintResponse;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.dto.WorkLogRequest;
import com.research.tasktracker.dto.WorkloadDistributionResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
@WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
public class AnalyticsServiceTest {

    @Autowired
    private AnalyticsService analyticsService;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private SprintService sprintService;

    @Autowired
    private TaskService taskService;

    @Autowired
    private WorkLogService workLogService;

    @Autowired
    private AuthService authService;

    @Autowired
    private TaskRepository taskRepository;

    private Long projectId;

    @BeforeEach
    public void setup() {
        ProjectResponse project = projectService.createProject(new ProjectRequest("Analytics Test Project", "Testing analytics algorithms"));
        this.projectId = project.getId();

        try {
            authService.register(new RegisterRequest("analyst_dev1", "dev1@analytics.com", "password123", "MEMBER"));
        } catch (Exception ignored) {}

        try {
            authService.register(new RegisterRequest("analyst_dev2", "dev2@analytics.com", "password123", "MEMBER"));
        } catch (Exception ignored) {}
    }

    @Test
    public void testProjectVelocityWithCompletedSprints() {
        SprintResponse s1 = sprintService.createSprint(projectId, new SprintRequest("Sprint 1", "Goal 1", LocalDate.now().minusDays(20), LocalDate.now().minusDays(7)));
        TaskResponse t1 = taskService.createTask(projectId, new TaskRequest("Task 1", "Desc", TaskStatus.DONE, TaskPriority.HIGH, null, "dev1@analytics.com", null, null, 5.0));
        TaskResponse t2 = taskService.createTask(projectId, new TaskRequest("Task 2", "Desc", TaskStatus.DONE, TaskPriority.MEDIUM, null, "dev2@analytics.com", null, null, 3.0));
        sprintService.assignTaskToSprint(s1.getId(), t1.getId());
        sprintService.assignTaskToSprint(s1.getId(), t2.getId());
        sprintService.completeSprint(s1.getId());

        SprintResponse s2 = sprintService.createSprint(projectId, new SprintRequest("Sprint 2", "Goal 2", LocalDate.now().minusDays(6), LocalDate.now().plusDays(7)));
        sprintService.startSprint(s2.getId());
        TaskResponse t3 = taskService.createTask(projectId, new TaskRequest("Task 3", "Desc", TaskStatus.DONE, TaskPriority.URGENT, null, "dev1@analytics.com", null, null, 8.0));
        TaskResponse t4 = taskService.createTask(projectId, new TaskRequest("Task 4", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.LOW, null, "dev2@analytics.com", null, null, 4.0));
        sprintService.assignTaskToSprint(s2.getId(), t3.getId());
        sprintService.assignTaskToSprint(s2.getId(), t4.getId());
        sprintService.completeSprint(s2.getId());

        ProjectVelocityResponse velocity = analyticsService.getProjectVelocity(projectId);
        assertNotNull(velocity);
        assertEquals(projectId, velocity.getProjectId());
        assertEquals(2, velocity.getCompletedSprintsCount());
        assertEquals(2, velocity.getTotalSprintsCount());
        assertEquals(1.5, velocity.getAverageVelocityTasks());
        assertEquals(8.0, velocity.getAverageVelocityHours());
        assertEquals(8.0, velocity.getAverageVelocity());
        assertEquals(2, velocity.getSprintVelocities().size());
    }

    @Test
    public void testProjectVelocityWhenNoSprintsExist() {
        ProjectVelocityResponse velocity = analyticsService.getProjectVelocity(projectId);
        assertEquals(0, velocity.getTotalSprintsCount());
        assertEquals(0, velocity.getCompletedSprintsCount());
        assertEquals(0.0, velocity.getAverageVelocity());
        assertTrue(velocity.getSprintVelocities().isEmpty());
    }

    @Test
    public void testSprintBurndownCalculation() {
        LocalDate start = LocalDate.now().minusDays(4);
        LocalDate end = LocalDate.now().plusDays(5);
        SprintResponse sprint = sprintService.createSprint(projectId, new SprintRequest("Burndown Sprint", "Goal", start, end));
        sprintService.startSprint(sprint.getId());

        TaskResponse t1 = taskService.createTask(projectId, new TaskRequest("Task 1", "Desc", TaskStatus.DONE, TaskPriority.MEDIUM, null, "dev1@analytics.com", null, null, 6.0));
        TaskResponse t2 = taskService.createTask(projectId, new TaskRequest("Task 2", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, null, "dev2@analytics.com", null, null, 4.0));
        sprintService.assignTaskToSprint(sprint.getId(), t1.getId());
        sprintService.assignTaskToSprint(sprint.getId(), t2.getId());

        Task entity1 = taskRepository.findById(t1.getId()).orElseThrow();
        entity1.setCompletedAt(start.plusDays(2).atTime(15, 0));
        taskRepository.save(entity1);

        workLogService.createWorkLog(t1.getId(), new WorkLogRequest(3.0, start.plusDays(1), "Work on t1"));
        workLogService.createWorkLog(t2.getId(), new WorkLogRequest(2.0, start.plusDays(3), "Work on t2"));

        SprintBurndownResponse burndown = analyticsService.getSprintBurndown(projectId, sprint.getId());
        assertNotNull(burndown);
        assertEquals(sprint.getId(), burndown.getSprintId());
        assertEquals(10.0, burndown.getTotalEstimatedHours());
        assertEquals(2, burndown.getTotalTasks());
        assertEquals(10, burndown.getDataPoints().size());

        assertEquals(10.0, burndown.getDataPoints().get(0).getIdealRemainingHours());
        assertEquals(10.0, burndown.getDataPoints().get(0).getActualRemainingHours());
        assertEquals(2, burndown.getDataPoints().get(0).getActualRemainingTasks());

        assertEquals(4.0, burndown.getDataPoints().get(2).getActualRemainingHours());
        assertEquals(1, burndown.getDataPoints().get(2).getActualRemainingTasks());
        assertEquals(1, burndown.getDataPoints().get(2).getCompletedTasks());

        assertEquals(0.0, burndown.getDataPoints().get(9).getIdealRemainingHours());
        assertEquals(5.0, burndown.getDataPoints().get(9).getLoggedHours());
    }

    @Test
    public void testSprintBurndownMismatchedProjectThrowsNotFound() {
        ProjectResponse otherProj = projectService.createProject(new ProjectRequest("Other Proj", "Desc"));
        SprintResponse sprint = sprintService.createSprint(projectId, new SprintRequest("P1 Sprint", "Goal", LocalDate.now(), LocalDate.now().plusDays(7)));

        assertThrows(ResourceNotFoundException.class, () -> {
            analyticsService.getSprintBurndown(otherProj.getId(), sprint.getId());
        });
    }

    @Test
    public void testLeadTimeAndCycleTimeCalculation() {
        TaskResponse t1 = taskService.createTask(projectId, new TaskRequest("Lead Task 1", "Desc", TaskStatus.DONE, TaskPriority.HIGH, null, "dev1@analytics.com"));
        Task entity1 = taskRepository.findById(t1.getId()).orElseThrow();
        entity1.setCreatedAt(LocalDateTime.now().minusHours(48));
        entity1.setStartedAt(LocalDateTime.now().minusHours(24));
        entity1.setCompletedAt(LocalDateTime.now());
        taskRepository.save(entity1);

        TaskResponse t2 = taskService.createTask(projectId, new TaskRequest("Lead Task 2", "Desc", TaskStatus.DONE, TaskPriority.LOW, null, "dev2@analytics.com"));
        Task entity2 = taskRepository.findById(t2.getId()).orElseThrow();
        entity2.setCreatedAt(LocalDateTime.now().minusHours(24));
        entity2.setStartedAt(LocalDateTime.now().minusHours(12));
        entity2.setCompletedAt(LocalDateTime.now());
        taskRepository.save(entity2);

        taskService.createTask(projectId, new TaskRequest("Unfinished Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, null, null));

        LeadTimeResponse leadTime = analyticsService.getProjectLeadTime(projectId);
        assertNotNull(leadTime);
        assertEquals(projectId, leadTime.getProjectId());
        assertEquals(2, leadTime.getCompletedTaskCount());
        assertEquals(36.0, leadTime.getAverageLeadTimeHours());
        assertEquals(1.5, leadTime.getAverageLeadTimeDays());
        assertEquals(18.0, leadTime.getAverageCycleTimeHours());
        assertEquals(0.75, leadTime.getAverageCycleTimeDays());

        assertTrue(leadTime.getLeadTimeByPriority().containsKey("HIGH"));
        assertEquals(48.0, leadTime.getLeadTimeByPriority().get("HIGH"));
        assertEquals(24.0, leadTime.getLeadTimeByPriority().get("LOW"));
        assertEquals(0.0, leadTime.getLeadTimeByPriority().get("URGENT"));
        assertEquals(2, leadTime.getTaskLeadTimes().size());
    }

    @Test
    public void testLeadTimeWithNoCompletedTasks() {
        taskService.createTask(projectId, new TaskRequest("Open Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, null, null));

        LeadTimeResponse leadTime = analyticsService.getProjectLeadTime(projectId);
        assertEquals(0, leadTime.getCompletedTaskCount());
        assertEquals(0.0, leadTime.getAverageLeadTimeHours());
        assertEquals(0.0, leadTime.getAverageLeadTimeDays());
        assertTrue(leadTime.getTaskLeadTimes().isEmpty());
    }

    @Test
    public void testWorkloadDistributionPerAssignee() {
        taskService.createTask(projectId, new TaskRequest("Dev1 Task 1", "Desc", TaskStatus.TODO, TaskPriority.HIGH, LocalDate.now().minusDays(1), "dev1@analytics.com", null, null, 10.0));
        taskService.createTask(projectId, new TaskRequest("Dev1 Task 2", "Desc", TaskStatus.DONE, TaskPriority.MEDIUM, null, "dev1@analytics.com", null, null, 5.0));

        TaskResponse t3 = taskService.createTask(projectId, new TaskRequest("Dev2 Task 1", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.URGENT, LocalDate.now().plusDays(2), "dev2@analytics.com", null, null, 8.0));
        workLogService.createWorkLog(t3.getId(), new WorkLogRequest(3.0, LocalDate.now(), "Work"));

        taskService.createTask(projectId, new TaskRequest("Unassigned Task", "Desc", TaskStatus.BACKLOG, TaskPriority.LOW, null, null, null, null, 4.0));

        WorkloadDistributionResponse workload = analyticsService.getProjectWorkload(projectId);
        assertNotNull(workload);
        assertEquals(projectId, workload.getProjectId());
        assertEquals(4, workload.getTotalTasks());
        assertEquals(3, workload.getTotalAssignees());
        assertEquals(27.0, workload.getTotalEstimatedHours());
        assertEquals(3.0, workload.getTotalLoggedHours());
        assertEquals(24.0, workload.getTotalRemainingHours());

        var dev1Workload = workload.getAssigneeWorkloads().stream()
                .filter(w -> "dev1@analytics.com".equalsIgnoreCase(w.getAssigneeEmail()))
                .findFirst().orElseThrow();
        assertEquals("analyst_dev1", dev1Workload.getAssigneeUsername());
        assertEquals(2, dev1Workload.getTotalTasks());
        assertEquals(1, dev1Workload.getOpenTasks());
        assertEquals(1, dev1Workload.getCompletedTasks());
        assertEquals(1, dev1Workload.getOverdueTasks());
        assertEquals(15.0, dev1Workload.getTotalEstimatedHours());

        var dev2Workload = workload.getAssigneeWorkloads().stream()
                .filter(w -> "dev2@analytics.com".equalsIgnoreCase(w.getAssigneeEmail()))
                .findFirst().orElseThrow();
        assertEquals(1, dev2Workload.getOpenTasks());
        assertEquals(8.0, dev2Workload.getTotalEstimatedHours());
        assertEquals(3.0, dev2Workload.getTotalLoggedHours());
        assertEquals(5.0, dev2Workload.getRemainingHours());

        var unassignedWorkload = workload.getAssigneeWorkloads().stream()
                .filter(w -> "Unassigned".equalsIgnoreCase(w.getAssigneeEmail()))
                .findFirst().orElseThrow();
        assertEquals(1, unassignedWorkload.getTotalTasks());
        assertEquals(4.0, unassignedWorkload.getTotalEstimatedHours());
    }

    @Test
    public void testProjectAnalyticsSummary() {
        taskService.createTask(projectId, new TaskRequest("Summary Task", "Desc", TaskStatus.DONE, TaskPriority.MEDIUM, null, "dev1@analytics.com", null, null, 4.0));

        ProjectAnalyticsSummaryResponse summary = analyticsService.getProjectAnalyticsSummary(projectId);
        assertNotNull(summary);
        assertEquals(projectId, summary.getProjectId());
        assertNotNull(summary.getVelocity());
        assertNotNull(summary.getLeadTime());
        assertNotNull(summary.getWorkload());
        assertEquals(1, summary.getWorkload().getTotalTasks());
        assertEquals(1, summary.getLeadTime().getCompletedTaskCount());
    }
}
