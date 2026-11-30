package com.research.tasktracker;

import com.research.tasktracker.dto.BurndownResponse;
import com.research.tasktracker.dto.LeadTimeResponse;
import com.research.tasktracker.dto.VelocityResponse;
import com.research.tasktracker.dto.WorkloadEntry;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.service.AnalyticsService;
import com.research.tasktracker.service.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AnalyticsServiceTest {

    private TaskRepository tasks;
    private SprintRepository sprints;
    private ProjectRepository projects;
    private AnalyticsService service;

    @BeforeEach
    void setUp() {
        tasks = Mockito.mock(TaskRepository.class);
        sprints = Mockito.mock(SprintRepository.class);
        projects = Mockito.mock(ProjectRepository.class);
        service = new AnalyticsService(tasks, sprints, projects);
        Mockito.when(projects.existsById(1L)).thenReturn(true);
    }

    private Task task(TaskStatus status, String assignee, Double est) {
        Task t = new Task();
        t.setStatus(status);
        t.setAssigneeEmail(assignee);
        t.setEstimatedHours(est);
        return t;
    }

    private Sprint sprint(long id, SprintStatus st, LocalDate start, LocalDate end) {
        Sprint s = new Sprint();
        s.setId(id);
        s.setProjectId(1L);
        s.setName("S" + id);
        s.setStatus(st);
        s.setStartDate(start);
        s.setEndDate(end);
        return s;
    }

    @Test
    void velocityAveragesCompletedSprintsOnly() {
        Sprint a = sprint(1, SprintStatus.COMPLETED, LocalDate.of(2030, 1, 1), LocalDate.of(2030, 1, 14));
        Sprint b = sprint(2, SprintStatus.COMPLETED, LocalDate.of(2030, 1, 15), LocalDate.of(2030, 1, 28));
        Sprint c = sprint(3, SprintStatus.ACTIVE, LocalDate.of(2030, 2, 1), LocalDate.of(2030, 2, 14));
        Mockito.when(sprints.findByProjectIdOrderByIdAsc(1L)).thenReturn(Arrays.asList(a, b, c));
        Mockito.when(tasks.findBySprintId(1L)).thenReturn(Arrays.asList(
                task(TaskStatus.DONE, null, null), task(TaskStatus.DONE, null, null)));
        Mockito.when(tasks.findBySprintId(2L)).thenReturn(Collections.singletonList(
                task(TaskStatus.DONE, null, null)));
        VelocityResponse r = service.velocity(1L);
        assertEquals(2, r.getCompletedSprintCount());
        assertEquals(1.5, r.getAverageVelocity());
        assertEquals(2, r.getSprints().get(0).getCompletedTasks());
    }

    @Test
    void velocityWithoutCompletedSprintsIsZero() {
        Mockito.when(sprints.findByProjectIdOrderByIdAsc(1L)).thenReturn(Collections.emptyList());
        VelocityResponse r = service.velocity(1L);
        assertEquals(0.0, r.getAverageVelocity());
        assertEquals(0, r.getSprints().size());
    }

    @Test
    void burndownCountsRemainingPerDay() {
        LocalDate start = LocalDate.of(2030, 1, 1);
        Sprint s = sprint(1, SprintStatus.ACTIVE, start, LocalDate.of(2030, 1, 5));
        Mockito.when(sprints.findById(1L)).thenReturn(Optional.of(s));
        Task t1 = task(TaskStatus.DONE, null, null);
        t1.setCompletedAt(LocalDateTime.of(2030, 1, 2, 10, 0));
        Task t2 = task(TaskStatus.IN_PROGRESS, null, null);
        Mockito.when(tasks.findBySprintId(1L)).thenReturn(Arrays.asList(t1, t2));
        BurndownResponse r = service.burndown(1L, 1L, LocalDate.of(2030, 1, 3));
        assertEquals(3, r.getPoints().size());
        assertEquals(2, r.getPoints().get(0).getRemaining());
        assertEquals(1, r.getPoints().get(1).getRemaining());
        assertEquals(1, r.getPoints().get(2).getRemaining());
        assertEquals(2.0, r.getPoints().get(0).getIdeal());
        assertEquals(1.0, r.getPoints().get(2).getIdeal());
    }

    @Test
    void burndownBeforeStartHasNoPointsAndCapsAtEnd() {
        LocalDate start = LocalDate.of(2030, 1, 10);
        Sprint s = sprint(1, SprintStatus.PLANNED, start, LocalDate.of(2030, 1, 12));
        Mockito.when(sprints.findById(1L)).thenReturn(Optional.of(s));
        Mockito.when(tasks.findBySprintId(1L)).thenReturn(Collections.emptyList());
        assertEquals(0, service.burndown(1L, 1L, LocalDate.of(2030, 1, 1)).getPoints().size());
        assertEquals(3, service.burndown(1L, 1L, LocalDate.of(2031, 1, 1)).getPoints().size());
    }

    @Test
    void burndownUnknownOrForeignSprintIsNotFound() {
        Mockito.when(sprints.findById(9L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.burndown(1L, 9L));
        Sprint foreign = sprint(2, SprintStatus.ACTIVE, LocalDate.of(2030, 1, 1), LocalDate.of(2030, 1, 2));
        foreign.setProjectId(5L);
        Mockito.when(sprints.findById(2L)).thenReturn(Optional.of(foreign));
        assertThrows(ResourceNotFoundException.class, () -> service.burndown(1L, 2L));
    }

    @Test
    void leadTimeAveragesCompletedTasks() {
        LocalDateTime now = LocalDateTime.of(2030, 1, 1, 12, 0);
        Task a = task(TaskStatus.DONE, null, null);
        a.setCreatedAt(now.minusHours(10));
        a.setCompletedAt(now.minusHours(4));
        Task b = task(TaskStatus.DONE, null, null);
        b.setCreatedAt(now.minusHours(4));
        b.setCompletedAt(now.minusHours(2));
        Task open = task(TaskStatus.TODO, null, null);
        open.setCreatedAt(now.minusHours(50));
        Mockito.when(tasks.findByProjectId(1L)).thenReturn(Arrays.asList(a, b, open));
        LeadTimeResponse r = service.leadTime(1L);
        assertEquals(2, r.getSampleSize());
        assertEquals(4.0, r.getAverageHours());
        assertEquals(2.0, r.getMinHours());
        assertEquals(6.0, r.getMaxHours());
    }

    @Test
    void leadTimeWithoutSamplesIsZero() {
        Mockito.when(tasks.findByProjectId(1L)).thenReturn(Collections.emptyList());
        LeadTimeResponse r = service.leadTime(1L);
        assertEquals(0, r.getSampleSize());
        assertEquals(0.0, r.getAverageHours());
    }

    @Test
    void workloadGroupsByAssigneeAndSortsByOpen() {
        Mockito.when(tasks.findByProjectId(1L)).thenReturn(Arrays.asList(
                task(TaskStatus.TODO, "a@x.com", 2.0),
                task(TaskStatus.DONE, "a@x.com", 5.0),
                task(TaskStatus.IN_PROGRESS, "b@x.com", 1.5),
                task(TaskStatus.TODO, "b@x.com", 1.0),
                task(TaskStatus.TODO, null, null),
                task(TaskStatus.ARCHIVED, "c@x.com", null)));
        List<WorkloadEntry> r = service.workload(1L);
        assertEquals(3, r.size());
        assertEquals("b@x.com", r.get(0).getAssignee());
        assertEquals(2, r.get(0).getOpenTasks());
        assertEquals(2.5, r.get(0).getRemainingEstimatedHours());
        assertEquals("a@x.com", r.get(1).getAssignee());
        assertEquals(1, r.get(1).getDoneTasks());
        assertEquals(2, r.get(1).getTotalTasks());
        assertNull(r.get(2).getAssignee());
    }

    @Test
    void missingProjectIsNotFound() {
        assertThrows(ResourceNotFoundException.class, () -> service.velocity(2L));
        assertThrows(ResourceNotFoundException.class, () -> service.leadTime(2L));
        assertThrows(ResourceNotFoundException.class, () -> service.workload(2L));
        assertThrows(ResourceNotFoundException.class, () -> service.burndown(2L, 1L));
    }
}