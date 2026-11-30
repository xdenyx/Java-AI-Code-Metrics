package com.research.tasktracker.service;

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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AnalyticsServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private SprintRepository sprintRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private WorkLogRepository workLogRepository;

    @Mock
    private MembershipService membershipService;

    @InjectMocks
    private AnalyticsService analyticsService;

    private Project project(Long id) {
        Project project = new Project("P" + id, "desc");
        project.setId(id);
        return project;
    }

    private Sprint sprint(Long id, Project project, SprintStatus status) {
        Sprint sprint = new Sprint(project, "Sprint " + id);
        sprint.setId(id);
        sprint.setStatus(status);
        return sprint;
    }

    private Task task(Long id, Project project, TaskStatus status, String assignee, Double est) {
        Task task = new Task(project, "Task " + id);
        task.setId(id);
        task.setStatus(status);
        task.setAssigneeEmail(assignee);
        task.setEstimatedHours(est);
        return task;
    }

    @Test
    void velocityAveragesCompletedSprints() {
        Project project = project(1L);
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));

        Sprint s1 = sprint(10L, project, SprintStatus.COMPLETED);
        Sprint s2 = sprint(11L, project, SprintStatus.COMPLETED);
        Sprint s3 = sprint(12L, project, SprintStatus.ACTIVE);
        when(sprintRepository.findByProjectIdOrderByIdAsc(1L)).thenReturn(List.of(s1, s2, s3));

        when(taskRepository.findBySprintId(10L)).thenReturn(
                List.of(task(100L, project, TaskStatus.DONE, null, null),
                        task(101L, project, TaskStatus.DONE, null, null),
                        task(102L, project, TaskStatus.TODO, null, null)));
        when(taskRepository.findBySprintId(11L)).thenReturn(
                List.of(task(103L, project, TaskStatus.DONE, null, null),
                        task(104L, project, TaskStatus.TODO, null, null)));

        ProjectVelocityResponse response = analyticsService.projectVelocity(1L);

        assertEquals(1L, response.getProjectId());
        assertEquals(2, response.getCompletedSprints());
        assertEquals(3, response.getTotalCompletedTasks());
        assertEquals(1.5, response.getAverageVelocity(), 0.001);
        assertEquals(2, response.getSprintVelocities().size());
        SprintVelocity v1 = response.getSprintVelocities().get(0);
        assertEquals(2, v1.getCompletedTasks());
        assertEquals(3, v1.getTotalTasks());
        verify(membershipService).requireAccess(1L);
    }

    @Test
    void velocityReturnsZeroWhenNoCompletedSprints() {
        Project project = project(2L);
        when(projectRepository.findById(2L)).thenReturn(Optional.of(project));
        when(sprintRepository.findByProjectIdOrderByIdAsc(2L)).thenReturn(new ArrayList<>());

        ProjectVelocityResponse response = analyticsService.projectVelocity(2L);

        assertEquals(0, response.getCompletedSprints());
        assertEquals(0, response.getTotalCompletedTasks());
        assertEquals(0.0, response.getAverageVelocity(), 0.001);
        assertTrue(response.getSprintVelocities().isEmpty());
    }

    @Test
    void velocityThrowsForUnknownProject() {
        when(projectRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> analyticsService.projectVelocity(99L));
    }

    @Test
    void burndownProducesOnePointPerDay() {
        Project project = project(3L);
        Sprint sprint = sprint(20L, project, SprintStatus.ACTIVE);
        sprint.setStartDate(LocalDate.of(2025, 1, 1));
        sprint.setEndDate(LocalDate.of(2025, 1, 3));
        when(sprintRepository.findById(20L)).thenReturn(Optional.of(sprint));

        Task t1 = task(200L, project, TaskStatus.TODO, null, null);
        Task t2 = task(201L, project, TaskStatus.TODO, null, null);
        Task t3 = task(202L, project, TaskStatus.DONE, null, null);
        t3.setCompletedAt(LocalDateTime.of(2025, 1, 2, 10, 0));
        when(taskRepository.findBySprintId(20L)).thenReturn(List.of(t1, t2, t3));

        SprintBurndownResponse response = analyticsService.sprintBurndown(20L);

        assertEquals(20L, response.getSprintId());
        assertEquals(3, response.getTotalTasks());
        assertEquals(3, response.getPoints().size());
        assertEquals(3, response.getPoints().get(0).getActualRemaining());
        assertEquals(2, response.getPoints().get(1).getActualRemaining());
        assertEquals(2, response.getPoints().get(2).getActualRemaining());
        assertEquals(3, response.getPoints().get(0).getIdealRemaining());
        assertEquals(0, response.getPoints().get(2).getIdealRemaining());
    }

    @Test
    void burndownReturnsEmptyWhenDatesMissing() {
        Project project = project(4L);
        Sprint sprint = sprint(21L, project, SprintStatus.PLANNED);
        when(sprintRepository.findById(21L)).thenReturn(Optional.of(sprint));
        when(taskRepository.findBySprintId(21L)).thenReturn(new ArrayList<>());

        SprintBurndownResponse response = analyticsService.sprintBurndown(21L);

        assertEquals(0, response.getTotalTasks());
        assertTrue(response.getPoints().isEmpty());
    }

    @Test
    void burndownThrowsForUnknownSprint() {
        when(sprintRepository.findById(404L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> analyticsService.sprintBurndown(404L));
    }

    @Test
    void leadTimeAveragesCompletedTasks() {
        Project project = project(5L);
        when(projectRepository.findById(5L)).thenReturn(Optional.of(project));

        Task t1 = task(300L, project, TaskStatus.DONE, null, null);
        t1.setCreatedAt(LocalDateTime.of(2025, 1, 1, 0, 0));
        t1.setCompletedAt(LocalDateTime.of(2025, 1, 2, 12, 0));
        Task t2 = task(301L, project, TaskStatus.DONE, null, null);
        t2.setCreatedAt(LocalDateTime.of(2025, 1, 1, 0, 0));
        t2.setCompletedAt(LocalDateTime.of(2025, 1, 3, 0, 0));
        Task t3 = task(302L, project, TaskStatus.TODO, null, null);

        when(taskRepository.findByProjectId(5L)).thenReturn(List.of(t1, t2, t3));

        ProjectLeadTimeResponse response = analyticsService.projectLeadTime(5L);

        assertEquals(2, response.getCompletedTaskCount());
        assertEquals(42.0, response.getAverageLeadTimeHours(), 0.01);
        assertEquals(36.0, response.getMinLeadTimeHours(), 0.01);
        assertEquals(48.0, response.getMaxLeadTimeHours(), 0.01);
    }

    @Test
    void leadTimeIsZeroWhenNoCompletedTasks() {
        Project project = project(6L);
        when(projectRepository.findById(6L)).thenReturn(Optional.of(project));
        when(taskRepository.findByProjectId(6L)).thenReturn(
                List.of(task(310L, project, TaskStatus.TODO, null, null)));

        ProjectLeadTimeResponse response = analyticsService.projectLeadTime(6L);

        assertEquals(0, response.getCompletedTaskCount());
        assertEquals(0.0, response.getAverageLeadTimeHours(), 0.001);
    }

    @Test
    void leadTimeThrowsForUnknownProject() {
        when(projectRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> analyticsService.projectLeadTime(99L));
    }

    @Test
    void workloadBucketsByAssignee() {
        Project project = project(7L);
        when(projectRepository.findById(7L)).thenReturn(Optional.of(project));

        Task t1 = task(400L, project, TaskStatus.TODO, "alice@example.com", 4.0);
        Task t2 = task(401L, project, TaskStatus.DONE, "alice@example.com", 2.0);
        Task t3 = task(402L, project, TaskStatus.TODO, "bob@example.com", 3.0);
        Task t4 = task(403L, project, TaskStatus.TODO, null, null);
        when(taskRepository.findByProjectId(7L)).thenReturn(List.of(t1, t2, t3, t4));
        when(workLogRepository.sumHoursByTaskId(400L)).thenReturn(2.5);
        when(workLogRepository.sumHoursByTaskId(401L)).thenReturn(null);
        when(workLogRepository.sumHoursByTaskId(402L)).thenReturn(1.0);
        when(workLogRepository.sumHoursByTaskId(403L)).thenReturn(null);

        ProjectWorkloadResponse response = analyticsService.projectWorkload(7L);

        assertEquals(7L, response.getProjectId());
        assertEquals(4, response.getTotalTasks());
        assertEquals(3, response.getEntries().size());
        WorkloadEntry alice = findEntry(response, "alice@example.com");
        assertNotNull(alice);
        assertEquals(2, alice.getTaskCount());
        assertEquals(1, alice.getOpenTaskCount());
        assertEquals(6.0, alice.getEstimatedHours(), 0.01);
        assertEquals(2.5, alice.getLoggedHours(), 0.01);
        WorkloadEntry unassigned = findEntry(response, AnalyticsService.UNASSIGNED_BUCKET);
        assertNotNull(unassigned);
        assertEquals(1, unassigned.getTaskCount());
    }

    @Test
    void workloadThrowsForUnknownProject() {
        when(projectRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> analyticsService.projectWorkload(99L));
    }

    private WorkloadEntry findEntry(ProjectWorkloadResponse response, String email) {
        for (WorkloadEntry entry : response.getEntries()) {
            if (email.equals(entry.getAssigneeEmail())) {
                return entry;
            }
        }
        return null;
    }
}
