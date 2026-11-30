package com.research.tasktracker.service;

import com.research.tasktracker.dto.AssigneeWorkloadResponse;
import com.research.tasktracker.dto.LeadTimeAnalyticsResponse;
import com.research.tasktracker.dto.ProjectAnalyticsSummaryResponse;
import com.research.tasktracker.dto.ProjectVelocityResponse;
import com.research.tasktracker.dto.ProjectWorkloadResponse;
import com.research.tasktracker.dto.SprintBurndownResponse;
import com.research.tasktracker.exception.InvalidSprintStateException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Role;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock
    private ProjectService projectService;

    @Mock
    private SprintService sprintService;

    @Mock
    private SprintRepository sprintRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private WorkLogRepository workLogRepository;

    @Mock
    private UserRepository userRepository;

    private AnalyticsService analyticsService;

    private Project project;
    private Project otherProject;

    @BeforeEach
    void setUp() {
        analyticsService = new AnalyticsService(
                projectService,
                sprintService,
                sprintRepository,
                taskRepository,
                workLogRepository,
                userRepository
        );
        project = new Project("Analytics Project", "Metrics");
        project.setId(1L);
        otherProject = new Project("Other Project", "Other");
        otherProject.setId(2L);
    }

    @Test
    void getProjectVelocity_shouldCalculatePerSprintAndAverageMetrics() {
        Sprint s1 = new Sprint(project, "Sprint 1", "Goal 1", SprintStatus.COMPLETED, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 7));
        s1.setId(10L);
        s1.setCompletedAt(LocalDateTime.of(2026, 7, 7, 17, 0));

        Sprint s2 = new Sprint(project, "Sprint 2", "Goal 2", SprintStatus.COMPLETED, LocalDate.of(2026, 7, 8), LocalDate.of(2026, 7, 14));
        s2.setId(11L);
        s2.setCompletedAt(LocalDateTime.of(2026, 7, 14, 17, 0));

        Sprint activeSprint = new Sprint(project, "Sprint 3", "Goal 3", SprintStatus.ACTIVE, LocalDate.of(2026, 7, 15), LocalDate.of(2026, 7, 21));
        activeSprint.setId(12L);

        Task t1 = createTask(101L, project, s1, "T1", TaskStatus.DONE, TaskPriority.HIGH, 4.0, null, "alice@team.com");
        Task t2 = createTask(102L, project, s1, "T2", TaskStatus.DONE, TaskPriority.MEDIUM, 6.0, null, "bob@team.com");
        Task t3 = createTask(103L, project, s2, "T3", TaskStatus.DONE, TaskPriority.URGENT, 8.0, null, "alice@team.com");
        Task t4 = createTask(104L, project, activeSprint, "T4", TaskStatus.DONE, TaskPriority.LOW, 2.0, null, "bob@team.com");
        Task t5 = createTask(105L, project, activeSprint, "T5", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 5.0, null, "alice@team.com");

        WorkLog wl1 = new WorkLog(t1, "alice@team.com", "Alice", 3.5, LocalDate.of(2026, 7, 3), "Work");
        WorkLog wl3 = new WorkLog(t3, "alice@team.com", "Alice", 7.0, LocalDate.of(2026, 7, 10), "Work");

        when(projectService.findProjectEntityById(1L)).thenReturn(project);
        when(sprintRepository.findByProjectIdOrderByStartDateAscIdAsc(1L)).thenReturn(Arrays.asList(s1, s2, activeSprint));
        when(taskRepository.findByProjectId(1L)).thenReturn(Arrays.asList(t1, t2, t3, t4, t5));
        when(workLogRepository.findByTaskProjectIdOrderByWorkDateDescIdDesc(1L)).thenReturn(Arrays.asList(wl1, wl3));

        ProjectVelocityResponse velocity = analyticsService.getProjectVelocity(1L, false);

        assertEquals(1L, velocity.getProjectId());
        assertEquals(2, velocity.getCompletedSprintCount());
        assertEquals(3, velocity.getTotalCompletedTasks());
        assertEquals(18.0, velocity.getTotalCompletedEstimatedHours());
        assertEquals(1.5, velocity.getAverageTasksPerSprint());
        assertEquals(9.0, velocity.getAverageEstimatedHoursPerSprint());
        assertEquals(2, velocity.getSprints().size());
        assertEquals(3.5, velocity.getSprints().get(0).getTotalLoggedHours());

        ProjectVelocityResponse withActive = analyticsService.getProjectVelocity(1L, true);
        assertEquals(2, withActive.getCompletedSprintCount());
        assertEquals(3, withActive.getSprints().size());
        assertEquals(1, withActive.getSprints().get(2).getCompletedTasks());
        assertEquals(2, withActive.getSprints().get(2).getTotalTasks());
    }

    @Test
    void getSprintBurndown_shouldGenerateIdealAndActualDataPointsIncludingFutureCutoff() {
        Sprint sprint = new Sprint(project, "Sprint 1", "Burndown", SprintStatus.ACTIVE,
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 5));
        sprint.setId(20L);

        Task t1 = createTask(1L, project, sprint, "T1", TaskStatus.DONE, TaskPriority.HIGH, 4.0, null, "alice@team.com");
        t1.setCreatedAt(LocalDateTime.of(2026, 8, 1, 9, 0));
        t1.setResolvedAt(LocalDateTime.of(2026, 8, 2, 14, 0));

        Task t2 = createTask(2L, project, sprint, "T2", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 6.0, null, "bob@team.com");
        t2.setCreatedAt(LocalDateTime.of(2026, 8, 1, 9, 0));

        when(sprintService.findSprintEntityById(20L)).thenReturn(sprint);
        when(taskRepository.findBySprintIdOrderByIdAsc(20L)).thenReturn(Arrays.asList(t1, t2));

        SprintBurndownResponse burndown = analyticsService.getSprintBurndown(20L, LocalDate.of(2026, 8, 3));

        assertEquals(20L, burndown.getSprintId());
        assertEquals(2, burndown.getTotalTasks());
        assertEquals(1, burndown.getCompletedTasks());
        assertEquals(1, burndown.getRemainingTasks());
        assertEquals(10.0, burndown.getTotalEstimatedHours());
        assertEquals(4.0, burndown.getCompletedEstimatedHours());
        assertEquals(6.0, burndown.getRemainingEstimatedHours());
        assertEquals(5, burndown.getDataPoints().size());

        // Day 0 (2026-08-01)
        assertEquals(2.0, burndown.getDataPoints().get(0).getIdealRemainingTasks());
        assertEquals(10.0, burndown.getDataPoints().get(0).getIdealRemainingHours());
        assertEquals(2, burndown.getDataPoints().get(0).getActualRemainingTasks());
        assertEquals(10.0, burndown.getDataPoints().get(0).getActualRemainingHours());
        assertEquals(0, burndown.getDataPoints().get(0).getCompletedTasksOnDate());

        // Day 1 (2026-08-02) - T1 resolved
        assertEquals(1.5, burndown.getDataPoints().get(1).getIdealRemainingTasks());
        assertEquals(7.5, burndown.getDataPoints().get(1).getIdealRemainingHours());
        assertEquals(1, burndown.getDataPoints().get(1).getActualRemainingTasks());
        assertEquals(6.0, burndown.getDataPoints().get(1).getActualRemainingHours());
        assertEquals(1, burndown.getDataPoints().get(1).getCompletedTasksOnDate());
        assertEquals(4.0, burndown.getDataPoints().get(1).getCompletedHoursOnDate());

        // Day 2 (2026-08-03) - reference date
        assertEquals(1, burndown.getDataPoints().get(2).getActualRemainingTasks());
        assertEquals(6.0, burndown.getDataPoints().get(2).getActualRemainingHours());

        // Day 3 & 4 (2026-08-04, 2026-08-05) - future relative to referenceDate
        assertEquals(0.5, burndown.getDataPoints().get(3).getIdealRemainingTasks());
        assertNull(burndown.getDataPoints().get(3).getActualRemainingTasks());
        assertNull(burndown.getDataPoints().get(3).getActualRemainingHours());
        assertEquals(0.0, burndown.getDataPoints().get(4).getIdealRemainingTasks());
        assertEquals(0.0, burndown.getDataPoints().get(4).getIdealRemainingHours());
        assertNull(burndown.getDataPoints().get(4).getActualRemainingTasks());
    }

    @Test
    void getSprintBurndown_whenSingleDaySprintOrInvalidDates_shouldHandleCorrectly() {
        Sprint oneDay = new Sprint(project, "One Day", null, SprintStatus.COMPLETED,
                LocalDate.of(2026, 8, 10), LocalDate.of(2026, 8, 10));
        oneDay.setId(21L);
        when(sprintService.findSprintEntityById(21L)).thenReturn(oneDay);
        when(taskRepository.findBySprintIdOrderByIdAsc(21L)).thenReturn(Collections.emptyList());

        SprintBurndownResponse response = analyticsService.getSprintBurndown(21L, null);
        assertEquals(1, response.getDataPoints().size());
        assertEquals(0.0, response.getDataPoints().get(0).getIdealRemainingTasks());
        assertEquals(0, response.getDataPoints().get(0).getActualRemainingTasks());

        Sprint invalidSprint = new Sprint(project, "Invalid", null, SprintStatus.PLANNED,
                LocalDate.of(2026, 8, 15), LocalDate.of(2026, 8, 10));
        invalidSprint.setId(22L);
        when(sprintService.findSprintEntityById(22L)).thenReturn(invalidSprint);
        assertThrows(InvalidSprintStateException.class, () -> analyticsService.getSprintBurndown(22L, null));
    }

    @Test
    void getProjectLeadTime_shouldComputeAverageMinMaxAndPriorityBreakdown() {
        Task t1 = createTask(1L, project, null, "Fast Urgent", TaskStatus.DONE, TaskPriority.URGENT, 2.0, null, "alice@team.com");
        t1.setCreatedAt(LocalDateTime.of(2026, 9, 1, 10, 0));
        t1.setStartedAt(LocalDateTime.of(2026, 9, 1, 14, 0));
        t1.setResolvedAt(LocalDateTime.of(2026, 9, 2, 10, 0)); // lead=24h, cycle=20h

        Task t2 = createTask(2L, project, null, "Slow High", TaskStatus.DONE, TaskPriority.HIGH, 5.0, null, "bob@team.com");
        t2.setCreatedAt(LocalDateTime.of(2026, 9, 1, 10, 0));
        t2.setStartedAt(LocalDateTime.of(2026, 9, 2, 10, 0));
        t2.setResolvedAt(LocalDateTime.of(2026, 9, 3, 10, 0)); // lead=48h, cycle=24h

        Task t3 = createTask(3L, project, null, "Open Medium", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 4.0, null, "alice@team.com");
        t3.setCreatedAt(LocalDateTime.of(2026, 9, 1, 10, 0));

        when(projectService.findProjectEntityById(1L)).thenReturn(project);
        when(taskRepository.findByProjectId(1L)).thenReturn(Arrays.asList(t1, t2, t3));

        LeadTimeAnalyticsResponse response = analyticsService.getProjectLeadTime(1L, null, null);

        assertEquals(3, response.getTotalTasks());
        assertEquals(2, response.getCompletedTaskCount());
        assertEquals(36.0, response.getAverageLeadTimeHours());
        assertEquals(1.5, response.getAverageLeadTimeDays());
        assertEquals(24.0, response.getMinLeadTimeHours());
        assertEquals(48.0, response.getMaxLeadTimeHours());
        assertEquals(22.0, response.getAverageCycleTimeHours());
        assertEquals(4, response.getByPriority().size());

        LeadTimeAnalyticsResponse urgentOnly = analyticsService.getProjectLeadTime(1L, null, TaskPriority.URGENT);
        assertEquals(1, urgentOnly.getTotalTasks());
        assertEquals(1, urgentOnly.getCompletedTaskCount());
        assertEquals(24.0, urgentOnly.getAverageLeadTimeHours());
        assertEquals(1, urgentOnly.getByPriority().size());
    }

    @Test
    void getProjectWorkload_shouldAggregateTasksHoursAndOverduePerAssignee() {
        LocalDate refDate = LocalDate.of(2026, 9, 10);
        User alice = new User("Alice", "alice@team.com", "pw", Role.MEMBER);
        User bob = new User("Bob", "bob@team.com", "pw", Role.MEMBER);

        Task t1 = createTask(1L, project, null, "A1", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 5.0, refDate.minusDays(2), "alice@team.com");
        Task t2 = createTask(2L, project, null, "A2", TaskStatus.DONE, TaskPriority.MEDIUM, 3.0, refDate.minusDays(5), "ALICE@TEAM.COM");
        Task t3 = createTask(3L, project, null, "B1", TaskStatus.TODO, TaskPriority.LOW, 4.0, refDate.plusDays(3), "bob@team.com");
        Task t4 = createTask(4L, project, null, "U1", TaskStatus.BACKLOG, TaskPriority.LOW, 2.0, null, null);

        WorkLog wl1 = new WorkLog(t1, "alice@team.com", "Alice", 4.5, refDate.minusDays(1), "API");
        WorkLog wl4 = new WorkLog(t4, "bob@team.com", "Bob", 1.0, refDate.minusDays(1), "Triage");

        when(projectService.findProjectEntityById(1L)).thenReturn(project);
        when(taskRepository.findByProjectId(1L)).thenReturn(Arrays.asList(t1, t2, t3, t4));
        when(workLogRepository.findByTaskProjectIdOrderByWorkDateDescIdDesc(1L)).thenReturn(Arrays.asList(wl1, wl4));
        when(userRepository.findAll()).thenReturn(Arrays.asList(alice, bob));

        ProjectWorkloadResponse workload = analyticsService.getProjectWorkload(1L, null, refDate);

        assertEquals(4, workload.getTotalTasks());
        assertEquals(3, workload.getAssignedTaskCount());
        assertEquals(1, workload.getUnassignedTaskCount());
        assertEquals(14.0, workload.getTotalEstimatedHours());
        assertEquals(5.5, workload.getTotalLoggedHours());
        assertEquals(2.0, workload.getUnassignedEstimatedHours());
        assertEquals(1.0, workload.getUnassignedLoggedHours());

        List<AssigneeWorkloadResponse> assignees = workload.getAssignees();
        assertEquals(2, assignees.size());
        assertEquals("alice@team.com", assignees.get(0).getAssigneeEmail());
        assertEquals("Alice", assignees.get(0).getAssigneeName());
        assertEquals(2, assignees.get(0).getTotalTasks());
        assertEquals(1, assignees.get(0).getInProgressCount());
        assertEquals(1, assignees.get(0).getDoneCount());
        assertEquals(1, assignees.get(0).getActiveTaskCount());
        assertEquals(1, assignees.get(0).getOverdueCount());
        assertEquals(8.0, assignees.get(0).getTotalEstimatedHours());
        assertEquals(4.5, assignees.get(0).getTotalLoggedHours());
        assertEquals(50.0, assignees.get(0).getWorkloadSharePercentage());

        assertEquals("bob@team.com", assignees.get(1).getAssigneeEmail());
        assertEquals(1, assignees.get(1).getTodoCount());
        assertEquals(0, assignees.get(1).getOverdueCount());
        assertEquals(25.0, assignees.get(1).getWorkloadSharePercentage());
    }

    @Test
    void analytics_whenMissingProjectOrCrossProjectSprint_shouldThrowExpectedExceptions() {
        when(projectService.findProjectEntityById(999L)).thenThrow(new ResourceNotFoundException("Project not found"));
        assertThrows(ResourceNotFoundException.class, () -> analyticsService.getProjectVelocity(999L));

        Sprint sprintInOtherProject = new Sprint(otherProject, "Other Sprint", null, SprintStatus.ACTIVE,
                LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 14));
        sprintInOtherProject.setId(77L);

        when(projectService.findProjectEntityById(1L)).thenReturn(project);
        when(sprintService.findSprintEntityById(77L)).thenReturn(sprintInOtherProject);

        assertThrows(IllegalArgumentException.class, () -> analyticsService.getProjectLeadTime(1L, 77L, null));
        assertThrows(IllegalArgumentException.class, () -> analyticsService.getProjectWorkload(1L, 77L, null));
    }

    @Test
    void getProjectAnalyticsSummary_shouldReturnCombinedResponse() {
        when(projectService.findProjectEntityById(1L)).thenReturn(project);
        when(sprintRepository.findByProjectIdOrderByStartDateAscIdAsc(1L)).thenReturn(Collections.emptyList());
        when(taskRepository.findByProjectId(1L)).thenReturn(Collections.emptyList());
        when(workLogRepository.findByTaskProjectIdOrderByWorkDateDescIdDesc(1L)).thenReturn(Collections.emptyList());
        when(userRepository.findAll()).thenReturn(Collections.emptyList());

        ProjectAnalyticsSummaryResponse summary = analyticsService.getProjectAnalyticsSummary(1L);

        assertNotNull(summary);
        assertEquals(1L, summary.getProjectId());
        assertNotNull(summary.getVelocity());
        assertNotNull(summary.getLeadTime());
        assertNotNull(summary.getWorkload());
        assertEquals(0.0, summary.getVelocity().getAverageTasksPerSprint());
        assertEquals(0.0, summary.getLeadTime().getAverageLeadTimeHours());
        assertEquals(0, summary.getWorkload().getTotalTasks());
    }

    private Task createTask(
            Long id,
            Project proj,
            Sprint sprint,
            String title,
            TaskStatus status,
            TaskPriority priority,
            Double estimatedHours,
            LocalDate dueDate,
            String assigneeEmail) {
        Task t = new Task(proj, title, "Desc", status, priority, dueDate, assigneeEmail);
        t.setId(id);
        t.setSprint(sprint);
        t.setEstimatedHours(estimatedHours);
        return t;
    }
}