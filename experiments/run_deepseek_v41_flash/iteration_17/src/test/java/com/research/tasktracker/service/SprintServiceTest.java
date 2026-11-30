package com.research.tasktracker.service;

import com.research.tasktracker.dto.SprintRequest;
import com.research.tasktracker.dto.SprintResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SprintServiceTest {

    @Mock
    private SprintRepository sprintRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private MembershipService membershipService;

    @InjectMocks
    private SprintService sprintService;

    private Project project(Long id, String name) {
        Project project = new Project(name, name + " desc");
        project.setId(id);
        return project;
    }

    private Sprint sprint(Long id, Project project, String name, SprintStatus status) {
        Sprint sprint = new Sprint(project, name);
        sprint.setId(id);
        sprint.setStatus(status);
        return sprint;
    }

    private Task task(Long id, Project project, String title, TaskStatus status) {
        Task task = new Task(project, title);
        task.setId(id);
        task.setStatus(status);
        return task;
    }

    @Test
    void createSprintDefaultsToPlanned() {
        Project project = project(1L, "Alpha");
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(sprintRepository.save(any(Sprint.class))).thenAnswer(invocation -> {
            Sprint s = invocation.getArgument(0);
            s.setId(10L);
            return s;
        });
        when(taskRepository.findBySprintId(anyLong())).thenReturn(List.of());

        SprintRequest request = new SprintRequest("Sprint 1", "goal",
                LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 15));

        SprintResponse response = sprintService.create(1L, request);

        assertEquals(10L, response.getId());
        assertEquals("Sprint 1", response.getName());
        assertEquals(SprintStatus.PLANNED, response.getStatus());
        assertEquals(1L, response.getProjectId());
    }

    @Test
    void createSprintThrowsWhenProjectMissing() {
        when(projectRepository.findById(99L)).thenReturn(Optional.empty());
        SprintRequest request = new SprintRequest("Sprint", null, null, null);

        assertThrows(ResourceNotFoundException.class, () -> sprintService.create(99L, request));
        verify(sprintRepository, never()).save(any(Sprint.class));
    }

    @Test
    void createSprintRejectsInvalidDateRange() {
        Project project = project(1L, "Alpha");
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));

        SprintRequest request = new SprintRequest("Sprint", null,
                LocalDate.of(2025, 6, 1), LocalDate.of(2025, 5, 1));

        assertThrows(IllegalArgumentException.class, () -> sprintService.create(1L, request));
        verify(sprintRepository, never()).save(any(Sprint.class));
    }

    @Test
    void activateSprintSetsActiveStatus() {
        Project project = project(1L, "Alpha");
        Sprint sprint = sprint(5L, project, "S1", SprintStatus.PLANNED);
        when(sprintRepository.findById(5L)).thenReturn(Optional.of(sprint));
        when(sprintRepository.existsByProjectIdAndStatus(1L, SprintStatus.ACTIVE)).thenReturn(false);
        when(sprintRepository.save(any(Sprint.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(taskRepository.findBySprintId(5L)).thenReturn(List.of());

        SprintResponse response = sprintService.activate(5L);

        assertEquals(SprintStatus.ACTIVE, response.getStatus());
    }

    @Test
    void activateSprintRejectsWhenAnotherActiveExists() {
        Project project = project(1L, "Alpha");
        Sprint sprint = sprint(5L, project, "S1", SprintStatus.PLANNED);
        when(sprintRepository.findById(5L)).thenReturn(Optional.of(sprint));
        when(sprintRepository.existsByProjectIdAndStatus(1L, SprintStatus.ACTIVE)).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> sprintService.activate(5L));
        verify(sprintRepository, never()).save(any(Sprint.class));
    }

    @Test
    void activateSprintRejectsNonPlannedStatus() {
        Project project = project(1L, "Alpha");
        Sprint sprint = sprint(5L, project, "S1", SprintStatus.COMPLETED);
        when(sprintRepository.findById(5L)).thenReturn(Optional.of(sprint));

        assertThrows(IllegalArgumentException.class, () -> sprintService.activate(5L));
    }

    @Test
    void completeSprintMovesUnfinishedTasksToBacklog() {
        Project project = project(1L, "Alpha");
        Sprint sprint = sprint(5L, project, "S1", SprintStatus.ACTIVE);
        Task done = task(20L, project, "Done", TaskStatus.DONE);
        done.setSprint(sprint);
        Task todo = task(21L, project, "Todo", TaskStatus.TODO);
        todo.setSprint(sprint);

        when(sprintRepository.findById(5L)).thenReturn(Optional.of(sprint));
        when(taskRepository.findBySprintId(5L)).thenReturn(List.of(done, todo));
        when(sprintRepository.save(any(Sprint.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        sprintService.complete(5L);

        assertEquals(SprintStatus.COMPLETED, sprint.getStatus());
        assertEquals(sprint, done.getSprint());
        assertNull(todo.getSprint());
    }

    @Test
    void completeSprintRejectsNonActiveStatus() {
        Project project = project(1L, "Alpha");
        Sprint sprint = sprint(5L, project, "S1", SprintStatus.PLANNED);
        when(sprintRepository.findById(5L)).thenReturn(Optional.of(sprint));

        assertThrows(IllegalArgumentException.class, () -> sprintService.complete(5L));
    }

    @Test
    void assignTaskSetsSprintOnTask() {
        Project project = project(1L, "Alpha");
        Sprint sprint = sprint(5L, project, "S1", SprintStatus.PLANNED);
        Task task = task(20L, project, "Task", TaskStatus.TODO);

        when(sprintRepository.findById(5L)).thenReturn(Optional.of(sprint));
        when(taskRepository.findById(20L)).thenReturn(Optional.of(task));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(taskRepository.findBySprintId(5L)).thenReturn(List.of(task));

        sprintService.assignTask(5L, 20L);

        assertEquals(sprint, task.getSprint());
    }

    @Test
    void assignTaskRejectsTaskFromDifferentProject() {
        Project projectA = project(1L, "Alpha");
        Project projectB = project(2L, "Beta");
        Sprint sprint = sprint(5L, projectA, "S1", SprintStatus.PLANNED);
        Task task = task(20L, projectB, "Task", TaskStatus.TODO);

        when(sprintRepository.findById(5L)).thenReturn(Optional.of(sprint));
        when(taskRepository.findById(20L)).thenReturn(Optional.of(task));

        assertThrows(IllegalArgumentException.class, () -> sprintService.assignTask(5L, 20L));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void assignTaskRejectsCompletedSprint() {
        Project project = project(1L, "Alpha");
        Sprint sprint = sprint(5L, project, "S1", SprintStatus.COMPLETED);
        Task task = task(20L, project, "Task", TaskStatus.TODO);

        when(sprintRepository.findById(5L)).thenReturn(Optional.of(sprint));
        when(taskRepository.findById(20L)).thenReturn(Optional.of(task));

        assertThrows(IllegalArgumentException.class, () -> sprintService.assignTask(5L, 20L));
    }

    @Test
    void assignTaskThrowsWhenTaskMissing() {
        Project project = project(1L, "Alpha");
        Sprint sprint = sprint(5L, project, "S1", SprintStatus.PLANNED);
        when(sprintRepository.findById(5L)).thenReturn(Optional.of(sprint));
        when(taskRepository.findById(20L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> sprintService.assignTask(5L, 20L));
    }

    @Test
    void removeTaskClearsSprintOnTask() {
        Project project = project(1L, "Alpha");
        Sprint sprint = sprint(5L, project, "S1", SprintStatus.ACTIVE);
        Task task = task(20L, project, "Task", TaskStatus.TODO);
        task.setSprint(sprint);

        when(sprintRepository.findById(5L)).thenReturn(Optional.of(sprint));
        when(taskRepository.findById(20L)).thenReturn(Optional.of(task));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(taskRepository.findBySprintId(5L)).thenReturn(List.of(task));

        sprintService.removeTask(5L, 20L);

        assertNull(task.getSprint());
    }

    @Test
    void removeTaskThrowsWhenTaskNotInSprint() {
        Project project = project(1L, "Alpha");
        Sprint sprint = sprint(5L, project, "S1", SprintStatus.ACTIVE);
        Task task = task(20L, project, "Task", TaskStatus.TODO);

        when(sprintRepository.findById(5L)).thenReturn(Optional.of(sprint));
        when(taskRepository.findById(20L)).thenReturn(Optional.of(task));

        assertThrows(ResourceNotFoundException.class, () -> sprintService.removeTask(5L, 20L));
    }

    @Test
    void deleteReleasesTasksThenDeletesSprint() {
        Project project = project(1L, "Alpha");
        Sprint sprint = sprint(5L, project, "S1", SprintStatus.PLANNED);
        Task task = task(20L, project, "Task", TaskStatus.TODO);
        task.setSprint(sprint);

        when(sprintRepository.findById(5L)).thenReturn(Optional.of(sprint));
        when(taskRepository.findBySprintId(5L)).thenReturn(List.of(task));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        sprintService.delete(5L);

        assertNull(task.getSprint());
        verify(sprintRepository).delete(sprint);
    }

    @Test
    void findByProjectThrowsWhenProjectMissing() {
        when(projectRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> sprintService.findByProject(99L));
    }

    @Test
    void findByIdThrowsWhenMissing() {
        when(sprintRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> sprintService.findById(99L));
    }
}
