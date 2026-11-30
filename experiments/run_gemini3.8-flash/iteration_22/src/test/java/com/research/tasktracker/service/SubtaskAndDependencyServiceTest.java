package com.research.tasktracker.service;

import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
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
public class SubtaskAndDependencyServiceTest {

    @Autowired
    private TaskService taskService;

    @Autowired
    private ProjectService projectService;

    private Long projectId;
    private Long anotherProjectId;

    @BeforeEach
    public void setup() {
        ProjectResponse project = projectService.createProject(new ProjectRequest("Dependency Project", "For subtask and dependency tests"));
        this.projectId = project.getId();

        ProjectResponse anotherProject = projectService.createProject(new ProjectRequest("Other Project", "Second project for cross-project tests"));
        this.anotherProjectId = anotherProject.getId();
    }

    @Test
    public void testCreateSubtaskViaDirectServiceMethod() {
        TaskResponse parent = taskService.createTask(projectId, new TaskRequest("Parent Task", "Parent Desc", TaskStatus.TODO, null, null));
        assertNull(parent.getParentTaskId());
        assertTrue(parent.getSubtaskIds().isEmpty());

        TaskRequest subReq = new TaskRequest("Child Subtask", "Child Desc", TaskStatus.TODO, TaskPriority.HIGH, LocalDate.now().plusDays(2), null);
        TaskResponse subtask = taskService.createSubtask(parent.getId(), subReq);

        assertNotNull(subtask.getId());
        assertEquals(parent.getId(), subtask.getParentTaskId());

        List<TaskResponse> subtasks = taskService.getSubtasks(parent.getId());
        assertEquals(1, subtasks.size());
        assertEquals(subtask.getId(), subtasks.get(0).getId());

        TaskResponse reloadedParent = taskService.getTaskById(parent.getId());
        assertTrue(reloadedParent.getSubtaskIds().contains(subtask.getId()));
    }

    @Test
    public void testCreateSubtaskWithNonExistentParentThrowsResourceNotFound() {
        TaskRequest subReq = new TaskRequest("Orphan Subtask", "Desc", TaskStatus.TODO, null, null);
        assertThrows(ResourceNotFoundException.class, () -> taskService.createSubtask(999999L, subReq));
    }

    @Test
    public void testCreateSubtaskInDifferentProjectThrowsIllegalArgumentException() {
        TaskResponse parentInProj1 = taskService.createTask(projectId, new TaskRequest("Proj 1 Parent", "Desc", TaskStatus.TODO, null, null));

        TaskRequest subReq = new TaskRequest("Proj 2 Task with Proj 1 Parent", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, null, null, parentInProj1.getId());
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            taskService.createTask(anotherProjectId, subReq);
        });
        assertEquals("Parent task belongs to a different project", ex.getMessage());
    }

    @Test
    public void testSelfParentingRejected() {
        TaskResponse task = taskService.createTask(projectId, new TaskRequest("Solo Task", "Desc", TaskStatus.TODO, null, null));

        TaskRequest updateReq = new TaskRequest("Solo Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, null, null, task.getId());
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            taskService.updateTask(task.getId(), updateReq);
        });
        assertEquals("Task cannot be its own parent", ex.getMessage());
    }

    @Test
    public void testCircularParentChildHierarchyRejected() {
        TaskResponse taskA = taskService.createTask(projectId, new TaskRequest("Task A", "Desc", TaskStatus.TODO, null, null));
        TaskResponse taskB = taskService.createSubtask(taskA.getId(), new TaskRequest("Task B", "Desc", TaskStatus.TODO, null, null));
        TaskResponse taskC = taskService.createSubtask(taskB.getId(), new TaskRequest("Task C", "Desc", TaskStatus.TODO, null, null));

        TaskRequest updateAReq = new TaskRequest("Task A", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, null, null, taskC.getId());
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            taskService.updateTask(taskA.getId(), updateAReq);
        });
        assertEquals("Circular parent-child relationship detected", ex.getMessage());
    }

    @Test
    public void testAddAndRemoveBlockerDependency() {
        TaskResponse taskA = taskService.createTask(projectId, new TaskRequest("Task A", "Desc", TaskStatus.TODO, null, null));
        TaskResponse taskB = taskService.createTask(projectId, new TaskRequest("Task B (Blocker)", "Desc", TaskStatus.TODO, null, null));

        TaskResponse updatedA = taskService.addBlocker(taskA.getId(), taskB.getId());
        assertTrue(updatedA.getBlockerTaskIds().contains(taskB.getId()));

        List<TaskResponse> blockers = taskService.getBlockers(taskA.getId());
        assertEquals(1, blockers.size());
        assertEquals(taskB.getId(), blockers.get(0).getId());

        List<TaskResponse> blocked = taskService.getBlockedTasks(taskB.getId());
        assertEquals(1, blocked.size());
        assertEquals(taskA.getId(), blocked.get(0).getId());

        TaskResponse unblockedA = taskService.removeBlocker(taskA.getId(), taskB.getId());
        assertTrue(unblockedA.getBlockerTaskIds().isEmpty());
    }

    @Test
    public void testTaskCannotBlockItself() {
        TaskResponse taskA = taskService.createTask(projectId, new TaskRequest("Self Blocker Test", "Desc", TaskStatus.TODO, null, null));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            taskService.addBlocker(taskA.getId(), taskA.getId());
        });
        assertEquals("Task cannot block itself", ex.getMessage());
    }

    @Test
    public void testDirectCircularBlockerDependencyRejected() {
        TaskResponse taskA = taskService.createTask(projectId, new TaskRequest("Task A", "Desc", TaskStatus.TODO, null, null));
        TaskResponse taskB = taskService.createTask(projectId, new TaskRequest("Task B", "Desc", TaskStatus.TODO, null, null));

        taskService.addBlocker(taskA.getId(), taskB.getId());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            taskService.addBlocker(taskB.getId(), taskA.getId());
        });
        assertTrue(ex.getMessage().contains("Circular blocker dependency detected"));
    }

    @Test
    public void testTransitiveCircularBlockerDependencyRejected() {
        TaskResponse taskA = taskService.createTask(projectId, new TaskRequest("Task A", "Desc", TaskStatus.TODO, null, null));
        TaskResponse taskB = taskService.createTask(projectId, new TaskRequest("Task B", "Desc", TaskStatus.TODO, null, null));
        TaskResponse taskC = taskService.createTask(projectId, new TaskRequest("Task C", "Desc", TaskStatus.TODO, null, null));

        taskService.addBlocker(taskA.getId(), taskB.getId());
        taskService.addBlocker(taskB.getId(), taskC.getId());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            taskService.addBlocker(taskC.getId(), taskA.getId());
        });
        assertTrue(ex.getMessage().contains("Circular blocker dependency detected"));
    }

    @Test
    public void testCannotMoveTaskToDoneIfBlockerIsNotDone() {
        TaskResponse blockerTask = taskService.createTask(projectId, new TaskRequest("Blocker Task", "Must finish first", TaskStatus.TODO, null, null));
        TaskResponse dependentTask = taskService.createTask(projectId, new TaskRequest("Dependent Task", "Needs blocker done", TaskStatus.TODO, null, null));

        taskService.addBlocker(dependentTask.getId(), blockerTask.getId());

        TaskRequest finishReq = new TaskRequest("Dependent Task", "Needs blocker done", TaskStatus.DONE, null, null);
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            taskService.updateTask(dependentTask.getId(), finishReq);
        });
        assertTrue(ex.getMessage().contains("Cannot complete task because blocker task"));
        assertTrue(ex.getMessage().contains("is not DONE"));
    }

    @Test
    public void testCanMoveTaskToDoneWhenAllBlockersAreDone() {
        TaskResponse blocker1 = taskService.createTask(projectId, new TaskRequest("Blocker 1", "Desc", TaskStatus.TODO, null, null));
        TaskResponse blocker2 = taskService.createTask(projectId, new TaskRequest("Blocker 2", "Desc", TaskStatus.TODO, null, null));
        TaskResponse dependent = taskService.createTask(projectId, new TaskRequest("Dependent", "Desc", TaskStatus.TODO, null, null));

        taskService.addBlocker(dependent.getId(), blocker1.getId());
        taskService.addBlocker(dependent.getId(), blocker2.getId());

        taskService.updateTask(blocker1.getId(), new TaskRequest("Blocker 1", "Desc", TaskStatus.DONE, null, null));
        taskService.updateTask(blocker2.getId(), new TaskRequest("Blocker 2", "Desc", TaskStatus.DONE, null, null));

        TaskResponse completed = taskService.updateTask(dependent.getId(), new TaskRequest("Dependent", "Desc", TaskStatus.DONE, null, null));
        assertEquals(TaskStatus.DONE, completed.getStatus());
    }

    @Test
    public void testCannotAddUncompletedBlockerToCompletedTask() {
        TaskResponse completedTask = taskService.createTask(projectId, new TaskRequest("Completed Task", "Desc", TaskStatus.DONE, null, null));
        TaskResponse unfinishedBlocker = taskService.createTask(projectId, new TaskRequest("Unfinished Blocker", "Desc", TaskStatus.IN_PROGRESS, null, null));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            taskService.addBlocker(completedTask.getId(), unfinishedBlocker.getId());
        });
        assertEquals("Cannot add an uncompleted blocker to a completed task", ex.getMessage());
    }

    @Test
    public void testDeletingTaskCleansUpBlockerAssociations() {
        TaskResponse taskA = taskService.createTask(projectId, new TaskRequest("Task A", "Desc", TaskStatus.TODO, null, null));
        TaskResponse taskB = taskService.createTask(projectId, new TaskRequest("Task B", "Desc", TaskStatus.TODO, null, null));

        taskService.addBlocker(taskA.getId(), taskB.getId());

        taskService.deleteTask(taskB.getId());

        TaskResponse reloadedA = taskService.getTaskById(taskA.getId());
        assertTrue(reloadedA.getBlockerTaskIds().isEmpty());
    }
}
