package com.research.tasktracker.service;

import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.dto.SprintRequest;
import com.research.tasktracker.dto.SprintResponse;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
@WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
public class SprintServiceTest {

    @Autowired
    private SprintService sprintService;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private TaskService taskService;

    private Long projectId;
    private Long otherProjectId;

    @BeforeEach
    public void setup() {
        ProjectResponse p1 = projectService.createProject(new ProjectRequest("Sprint Test Project", "For testing sprints"));
        this.projectId = p1.getId();

        ProjectResponse p2 = projectService.createProject(new ProjectRequest("Other Project", "Second project for isolation tests"));
        this.otherProjectId = p2.getId();
    }

    @Test
    public void testCreateSprintPlannedByDefault() {
        SprintRequest request = new SprintRequest("Sprint 1", "Goal for sprint 1", LocalDate.now(), LocalDate.now().plusDays(14));
        SprintResponse response = sprintService.createSprint(projectId, request);

        assertNotNull(response.getId());
        assertEquals(projectId, response.getProjectId());
        assertEquals("Sprint 1", response.getName());
        assertEquals("Goal for sprint 1", response.getGoal());
        assertEquals(SprintStatus.PLANNED, response.getStatus());
        assertEquals(0, response.getTaskCount());
    }

    @Test
    public void testCreateSprintInvalidDatesThrowsException() {
        SprintRequest request = new SprintRequest("Invalid Sprint", "Dates reversed", LocalDate.now().plusDays(10), LocalDate.now().plusDays(2));
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            sprintService.createSprint(projectId, request);
        });
        assertEquals("Sprint start date cannot be after end date", ex.getMessage());
    }

    @Test
    public void testCreateSprintDirectlyActiveWhenNoneActive() {
        SprintRequest request = new SprintRequest("Direct Active", "Goal", SprintStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusDays(7));
        SprintResponse response = sprintService.createSprint(projectId, request);

        assertEquals(SprintStatus.ACTIVE, response.getStatus());
    }

    @Test
    public void testCreateActiveSprintFailsIfAnotherIsActive() {
        SprintRequest s1 = new SprintRequest("Sprint 1 Active", "Goal", SprintStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusDays(7));
        sprintService.createSprint(projectId, s1);

        SprintRequest s2 = new SprintRequest("Sprint 2 Active", "Goal", SprintStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusDays(7));
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            sprintService.createSprint(projectId, s2);
        });
        assertEquals("Project already has an active sprint", ex.getMessage());
    }

    @Test
    public void testStartSprintSucceedsAndSetsActive() {
        SprintRequest request = new SprintRequest("Sprint 1", "Goal", LocalDate.now(), LocalDate.now().plusDays(14));
        SprintResponse created = sprintService.createSprint(projectId, request);

        SprintResponse started = sprintService.startSprint(created.getId());
        assertEquals(SprintStatus.ACTIVE, started.getStatus());
    }

    @Test
    public void testStartSprintFailsIfAnotherSprintIsActive() {
        SprintResponse s1 = sprintService.createSprint(projectId, new SprintRequest("Sprint 1", "Goal", LocalDate.now(), LocalDate.now().plusDays(14)));
        SprintResponse s2 = sprintService.createSprint(projectId, new SprintRequest("Sprint 2", "Goal", LocalDate.now().plusDays(15), LocalDate.now().plusDays(28)));

        sprintService.startSprint(s1.getId());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            sprintService.startSprint(s2.getId());
        });
        assertEquals("Project already has an active sprint", ex.getMessage());
    }

    @Test
    public void testDifferentProjectsCanBothHaveActiveSprint() {
        SprintResponse p1Sprint = sprintService.createSprint(projectId, new SprintRequest("P1 Sprint", "Goal", SprintStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusDays(7)));
        SprintResponse p2Sprint = sprintService.createSprint(otherProjectId, new SprintRequest("P2 Sprint", "Goal", SprintStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusDays(7)));

        assertEquals(SprintStatus.ACTIVE, p1Sprint.getStatus());
        assertEquals(SprintStatus.ACTIVE, p2Sprint.getStatus());
    }

    @Test
    public void testAssignTaskToSprintSuccess() {
        SprintResponse sprint = sprintService.createSprint(projectId, new SprintRequest("Sprint Alpha", "Goal", LocalDate.now(), LocalDate.now().plusDays(14)));
        TaskResponse task = taskService.createTask(projectId, new TaskRequest("Task in Project", "Desc", TaskStatus.TODO, null, null));

        TaskResponse assigned = sprintService.assignTaskToSprint(sprint.getId(), task.getId());
        assertEquals(sprint.getId(), assigned.getSprintId());

        List<TaskResponse> tasksInSprint = sprintService.getTasksInSprint(sprint.getId());
        assertEquals(1, tasksInSprint.size());
        assertEquals(task.getId(), tasksInSprint.get(0).getId());
    }

    @Test
    public void testAssignTaskToSprintFailsIfDifferentProject() {
        SprintResponse sprintInP1 = sprintService.createSprint(projectId, new SprintRequest("Sprint in P1", "Goal", LocalDate.now(), LocalDate.now().plusDays(14)));
        TaskResponse taskInP2 = taskService.createTask(otherProjectId, new TaskRequest("Task in P2", "Desc", TaskStatus.TODO, null, null));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            sprintService.assignTaskToSprint(sprintInP1.getId(), taskInP2.getId());
        });
        assertEquals("Task and Sprint belong to different projects", ex.getMessage());
    }

    @Test
    public void testAssignTaskToSprintFailsIfSprintIsCompleted() {
        SprintResponse sprint = sprintService.createSprint(projectId, new SprintRequest("Done Sprint", "Goal", LocalDate.now(), LocalDate.now().plusDays(14)));
        sprintService.completeSprint(sprint.getId());

        TaskResponse task = taskService.createTask(projectId, new TaskRequest("Task", "Desc", TaskStatus.TODO, null, null));
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            sprintService.assignTaskToSprint(sprint.getId(), task.getId());
        });
        assertEquals("Cannot assign tasks to a completed sprint", ex.getMessage());
    }

    @Test
    public void testRemoveTaskFromSprintSuccess() {
        SprintResponse sprint = sprintService.createSprint(projectId, new SprintRequest("Sprint Beta", "Goal", LocalDate.now(), LocalDate.now().plusDays(14)));
        TaskResponse task = taskService.createTask(projectId, new TaskRequest("Task in Beta", "Desc", TaskStatus.TODO, null, null));
        sprintService.assignTaskToSprint(sprint.getId(), task.getId());

        TaskResponse unassigned = sprintService.removeTaskFromSprint(sprint.getId(), task.getId());
        assertNull(unassigned.getSprintId());

        List<TaskResponse> tasksInSprint = sprintService.getTasksInSprint(sprint.getId());
        assertTrue(tasksInSprint.isEmpty());
    }

    @Test
    public void testCompleteSprintMovesUnfinishedTasksToBacklogAndKeepsDoneTasks() {
        SprintResponse sprint = sprintService.createSprint(projectId, new SprintRequest("Sprint Iteration", "Deliver features", LocalDate.now(), LocalDate.now().plusDays(14)));
        sprintService.startSprint(sprint.getId());

        TaskResponse taskTodo = taskService.createTask(projectId, new TaskRequest("Task Todo", "Desc", TaskStatus.TODO, null, null));
        TaskResponse taskInProgress = taskService.createTask(projectId, new TaskRequest("Task In Progress", "Desc", TaskStatus.IN_PROGRESS, null, null));
        TaskResponse taskDone = taskService.createTask(projectId, new TaskRequest("Task Done", "Desc", TaskStatus.DONE, null, null));

        sprintService.assignTaskToSprint(sprint.getId(), taskTodo.getId());
        sprintService.assignTaskToSprint(sprint.getId(), taskInProgress.getId());
        sprintService.assignTaskToSprint(sprint.getId(), taskDone.getId());

        SprintResponse completedSprint = sprintService.completeSprint(sprint.getId());
        assertEquals(SprintStatus.COMPLETED, completedSprint.getStatus());

        TaskResponse reloadedTodo = taskService.getTaskById(taskTodo.getId());
        TaskResponse reloadedInProgress = taskService.getTaskById(taskInProgress.getId());
        TaskResponse reloadedDone = taskService.getTaskById(taskDone.getId());

        assertNull(reloadedTodo.getSprintId(), "Unfinished TODO task should move to backlog (null sprint)");
        assertNull(reloadedInProgress.getSprintId(), "Unfinished IN_PROGRESS task should move to backlog (null sprint)");
        assertEquals(sprint.getId(), reloadedDone.getSprintId(), "Finished DONE task should remain associated with completed sprint");

        List<TaskResponse> tasksRemainingInSprint = sprintService.getTasksInSprint(sprint.getId());
        assertEquals(1, tasksRemainingInSprint.size());
        assertEquals(taskDone.getId(), tasksRemainingInSprint.get(0).getId());
    }

    @Test
    public void testDeleteSprintUnlinksTasks() {
        SprintResponse sprint = sprintService.createSprint(projectId, new SprintRequest("To Be Deleted Sprint", "Goal", LocalDate.now(), LocalDate.now().plusDays(14)));
        TaskResponse task = taskService.createTask(projectId, new TaskRequest("Task in Deleted Sprint", "Desc", TaskStatus.TODO, null, null));
        sprintService.assignTaskToSprint(sprint.getId(), task.getId());

        sprintService.deleteSprint(sprint.getId());

        TaskResponse reloadedTask = taskService.getTaskById(task.getId());
        assertNull(reloadedTask.getSprintId());
    }
}
