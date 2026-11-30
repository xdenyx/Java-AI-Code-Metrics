package com.research.tasktracker.service;

import com.research.tasktracker.dto.AnalyticsBurndownPointDto;
import com.research.tasktracker.dto.ProjectAnalyticsDto;
import com.research.tasktracker.model.*;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private SprintRepository sprintRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectService projectService;

    @InjectMocks
    private AnalyticsService analyticsService;

    @Test
    void testGetProjectAnalyticsCalculations() {
        Project project = new Project("Project", "Desc");
        project.setId(1L);

        Sprint completedSprint = new Sprint(project, "Sprint 1", "Desc", SprintStatus.COMPLETED, LocalDate.now().minusWeeks(2), LocalDate.now().minusWeeks(1));
        completedSprint.setId(10L);

        Task task1 = new Task("Task 1", "Desc", TaskStatus.DONE, TaskPriority.MEDIUM, LocalDate.now(), "alice@research.com");
        task1.setEstimatedHours(10.0);
        task1.setSprint(completedSprint);
        task1.setProject(project);

        Task task2 = new Task("Task 2", "Desc", TaskStatus.TODO, TaskPriority.HIGH, LocalDate.now().plusDays(5), "bob@research.com");
        task2.setEstimatedHours(15.0);
        task2.setProject(project);

        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(projectService.isUserMemberOfProject(any(), any())).thenReturn(true);
        when(sprintRepository.findByProjectId(1L)).thenReturn(Arrays.asList(completedSprint));
        when(taskRepository.findByProjectId(1L)).thenReturn(Arrays.asList(task1, task2));

        ProjectAnalyticsDto analytics = analyticsService.getProjectAnalytics(1L);

        assertNotNull(analytics);
        assertEquals(1L, analytics.getProjectId());
        assertEquals(10.0, analytics.getAverageVelocity(), 0.001);
        assertEquals(2, analytics.getWorkloadDistribution().size());
    }

    @Test
    void testGetSprintBurndownPoints() {
        Project project = new Project("Project", "Desc");
        project.setId(1L);

        Sprint sprint = new Sprint(project, "Sprint 1", "Desc", SprintStatus.ACTIVE, LocalDate.of(2023, 11, 1), LocalDate.of(2023, 11, 3));
        sprint.setId(5L);

        Task task1 = new Task();
        task1.setEstimatedHours(10.0);
        task1.setStatus(TaskStatus.TODO);
        task1.setSprint(sprint);
        task1.setProject(project);

        when(sprintRepository.findById(5L)).thenReturn(Optional.of(sprint));
        when(projectService.isUserMemberOfProject(any(), any())).thenReturn(true);
        when(taskRepository.findByProjectId(1L)).thenReturn(Arrays.asList(task1));

        List<AnalyticsBurndownPointDto> points = analyticsService.getSprintBurndown(5L);

        assertNotNull(points);
        assertEquals(3, points.size());
        assertEquals(LocalDate.of(2023, 11, 1), points.get(0).getDate());
        assertEquals(10.0, points.get(0).getIdealRemainingHours(), 0.001);
    }
}
