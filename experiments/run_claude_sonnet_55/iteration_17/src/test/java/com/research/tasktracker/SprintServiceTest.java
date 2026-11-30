package com.research.tasktracker;

import com.research.tasktracker.dto.SprintRequest;
import com.research.tasktracker.dto.SprintResponse;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.service.AuditService;
import com.research.tasktracker.service.DuplicateResourceException;
import com.research.tasktracker.service.InvalidRequestException;
import com.research.tasktracker.service.ResourceNotFoundException;
import com.research.tasktracker.service.SprintService;
import com.research.tasktracker.service.TaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SprintServiceTest {

    private SprintRepository sprints;
    private TaskRepository tasks;
    private ProjectRepository projects;
    private SprintService service;

    @BeforeEach
    void setUp() {
        sprints = Mockito.mock(SprintRepository.class);
        tasks = Mockito.mock(TaskRepository.class);
        projects = Mockito.mock(ProjectRepository.class);
        service = new SprintService(sprints, tasks, projects, Mockito.mock(TaskService.class),
                Mockito.mock(AuditService.class));
        Mockito.when(projects.existsById(1L)).thenReturn(true);
        Mockito.when(sprints.save(Mockito.any(Sprint.class))).thenAnswer(inv -> {
            Sprint s = inv.getArgument(0);
            if (s.getId() == null) {
                s.setId(9L);
            }
            return s;
        });
        Mockito.when(tasks.save(Mockito.any(Task.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private SprintRequest req(String name, LocalDate start, LocalDate end) {
        SprintRequest r = new SprintRequest();
        r.setName(name);
        r.setStartDate(start);
        r.setEndDate(end);
        return r;
    }

    private Sprint sprint(SprintStatus status) {
        Sprint s = new Sprint();
        s.setId(9L);
        s.setProjectId(1L);
        s.setName("S");
        s.setStatus(status);
        Mockito.when(sprints.findById(9L)).thenReturn(Optional.of(s));
        return s;
    }

    private Task task(long id, TaskStatus status, Long sprintId) {
        Project p = new Project();
        p.setId(1L);
        Task t = new Task();
        t.setId(id);
        t.setProject(p);
        t.setStatus(status);
        t.setSprintId(sprintId);
        return t;
    }

    @Test
    void createStartsPlanned() {
        SprintResponse r = service.create(1L, req(" Sprint 1 ", LocalDate.of(2030, 1, 1), LocalDate.of(2030, 1, 14)));
        assertEquals(SprintStatus.PLANNED, r.getStatus());
        assertEquals("Sprint 1", r.getName());
    }

    @Test
    void createRejectsBadDatesAndMissingProject() {
        assertThrows(InvalidRequestException.class,
                () -> service.create(1L, req("S", LocalDate.of(2030, 2, 1), LocalDate.of(2030, 1, 1))));
        assertThrows(ResourceNotFoundException.class,
                () -> service.create(2L, req("S", LocalDate.of(2030, 1, 1), LocalDate.of(2030, 1, 2))));
    }

    @Test
    void startActivatesPlannedSprint() {
        sprint(SprintStatus.PLANNED);
        assertEquals(SprintStatus.ACTIVE, service.start(1L, 9L).getStatus());
    }

    @Test
    void startFailsWhenAnotherActive() {
        sprint(SprintStatus.PLANNED);
        Mockito.when(sprints.existsByProjectIdAndStatus(1L, SprintStatus.ACTIVE)).thenReturn(true);
        assertThrows(DuplicateResourceException.class, () -> service.start(1L, 9L));
    }

    @Test
    void startFailsWhenNotPlanned() {
        sprint(SprintStatus.COMPLETED);
        assertThrows(InvalidRequestException.class, () -> service.start(1L, 9L));
    }

    @Test
    void completeMovesUnfinishedTasksToBacklog() {
        sprint(SprintStatus.ACTIVE);
        Task open = task(1, TaskStatus.IN_PROGRESS, 9L);
        Task done = task(2, TaskStatus.DONE, 9L);
        Task todo = task(3, TaskStatus.TODO, 9L);
        Mockito.when(tasks.findBySprintId(9L)).thenReturn(Arrays.asList(open, done, todo));
        SprintResponse r = service.complete(1L, 9L);
        assertEquals(SprintStatus.COMPLETED, r.getStatus());
        assertEquals(2, r.getMovedToBacklog().intValue());
        assertNull(open.getSprintId());
        assertNull(todo.getSprintId());
        assertEquals(9L, done.getSprintId().longValue());
    }

    @Test
    void completeRequiresActive() {
        sprint(SprintStatus.PLANNED);
        assertThrows(InvalidRequestException.class, () -> service.complete(1L, 9L));
    }

    @Test
    void sprintOfOtherProjectIsNotFound() {
        Sprint s = sprint(SprintStatus.PLANNED);
        s.setProjectId(5L);
        assertThrows(ResourceNotFoundException.class, () -> service.get(1L, 9L));
    }

    @Test
    void assignRules() {
        Task t = task(1, TaskStatus.TODO, null);
        Mockito.when(tasks.findById(1L)).thenReturn(Optional.of(t));
        sprint(SprintStatus.PLANNED);
        service.assignTask(1L, 9L);
        assertEquals(9L, t.getSprintId().longValue());
        service.assignTask(1L, null);
        assertNull(t.getSprintId());
        Mockito.when(sprints.findById(8L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.assignTask(1L, 8L));
        Sprint other = sprint(SprintStatus.PLANNED);
        other.setProjectId(4L);
        assertThrows(InvalidRequestException.class, () -> service.assignTask(1L, 9L));
        other.setProjectId(1L);
        other.setStatus(SprintStatus.COMPLETED);
        assertThrows(InvalidRequestException.class, () -> service.assignTask(1L, 9L));
    }

    @Test
    void deleteActiveRejected() {
        sprint(SprintStatus.ACTIVE);
        assertThrows(InvalidRequestException.class, () -> service.delete(1L, 9L));
    }

    @Test
    void updateCompletedRejected() {
        sprint(SprintStatus.COMPLETED);
        assertThrows(InvalidRequestException.class,
                () -> service.update(1L, 9L, req("S", LocalDate.of(2030, 1, 1), LocalDate.of(2030, 1, 2))));
    }
}
