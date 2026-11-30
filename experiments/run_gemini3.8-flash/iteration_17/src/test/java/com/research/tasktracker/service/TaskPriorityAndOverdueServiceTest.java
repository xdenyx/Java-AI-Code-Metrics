package com.research.tasktracker.service;

import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
@WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
public class TaskPriorityAndOverdueServiceTest {

    @Autowired
    private TaskService taskService;

    @Autowired
    private ProjectService projectService;

    private Long projectId;

    @BeforeEach
    public void setUp() {
        ProjectResponse project = projectService.createProject(new ProjectRequest("Priority & Overdue Project", "Test project"));
        this.projectId = project.getId();
    }

    @Test
    public void testTaskPriorityCreationAndDefault() {
        TaskRequest defaultPriorityReq = new TaskRequest("Default Priority Task", "Desc", TaskStatus.TODO, LocalDate.now().plusDays(5), "dev@example.com");
        TaskResponse defaultTask = taskService.createTask(projectId, defaultPriorityReq);
        assertNotNull(defaultTask.getPriority());
        assertEquals(TaskPriority.MEDIUM, defaultTask.getPriority());

        TaskRequest urgentReq = new TaskRequest("Urgent Task", "Desc", TaskStatus.TODO, TaskPriority.URGENT, LocalDate.now().plusDays(1), "dev@example.com");
        TaskResponse urgentTask = taskService.createTask(projectId, urgentReq);
        assertEquals(TaskPriority.URGENT, urgentTask.getPriority());

        TaskRequest lowReq = new TaskRequest("Low Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, LocalDate.now().plusDays(10), "dev@example.com");
        TaskResponse lowTask = taskService.createTask(projectId, lowReq);
        assertEquals(TaskPriority.LOW, lowTask.getPriority());
    }

    @Test
    public void testUpdateTaskPriority() {
        TaskRequest req = new TaskRequest("Updatable Priority Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, LocalDate.now().plusDays(3), null);
        TaskResponse created = taskService.createTask(projectId, req);
        assertEquals(TaskPriority.LOW, created.getPriority());

        TaskRequest updateReq = new TaskRequest("Updatable Priority Task", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, LocalDate.now().plusDays(3), null);
        TaskResponse updated = taskService.updateTask(created.getId(), updateReq);
        assertEquals(TaskPriority.HIGH, updated.getPriority());
    }

    @Test
    public void testOverdueFlagCalculation() {
        TaskRequest overdueReq = new TaskRequest("Overdue Task", "Past due date", TaskStatus.TODO, TaskPriority.HIGH, LocalDate.now().minusDays(3), "dev@example.com");
        TaskResponse overdueTask = taskService.createTask(projectId, overdueReq);
        assertTrue(overdueTask.isOverdue());

        TaskRequest donePastDueReq = new TaskRequest("Completed Past Due Task", "Done already", TaskStatus.DONE, TaskPriority.MEDIUM, LocalDate.now().minusDays(5), "dev@example.com");
        TaskResponse doneTask = taskService.createTask(projectId, donePastDueReq);
        assertFalse(doneTask.isOverdue());

        TaskRequest futureDueReq = new TaskRequest("Future Task", "Due later", TaskStatus.TODO, TaskPriority.LOW, LocalDate.now().plusDays(5), "dev@example.com");
        TaskResponse futureTask = taskService.createTask(projectId, futureDueReq);
        assertFalse(futureTask.isOverdue());

        TaskRequest noDueReq = new TaskRequest("No Due Date Task", "No due date", TaskStatus.TODO, TaskPriority.LOW, null, "dev@example.com");
        TaskResponse noDueTask = taskService.createTask(projectId, noDueReq);
        assertFalse(noDueTask.isOverdue());
    }

    @Test
    public void testGetOverdueTasksList() {
        taskService.createTask(projectId, new TaskRequest("Overdue 1", "Desc", TaskStatus.TODO, TaskPriority.HIGH, LocalDate.now().minusDays(2), null));
        taskService.createTask(projectId, new TaskRequest("Overdue 2", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.URGENT, LocalDate.now().minusDays(1), null));
        taskService.createTask(projectId, new TaskRequest("Not Overdue Done", "Desc", TaskStatus.DONE, TaskPriority.MEDIUM, LocalDate.now().minusDays(4), null));
        taskService.createTask(projectId, new TaskRequest("Not Overdue Future", "Desc", TaskStatus.TODO, TaskPriority.LOW, LocalDate.now().plusDays(3), null));

        List<TaskResponse> overdueTasks = taskService.getOverdueTasksByProjectId(projectId);
        assertEquals(2, overdueTasks.size());
        assertTrue(overdueTasks.stream().allMatch(TaskResponse::isOverdue));
    }

    @Test
    public void testValidDeadlineShift() {
        LocalDate initialDeadline = LocalDate.now().plusDays(2);
        LocalDate shiftedDeadline = LocalDate.now().plusDays(10);

        TaskResponse task = taskService.createTask(projectId, new TaskRequest("Shiftable Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, initialDeadline, null));
        TaskResponse shifted = taskService.shiftDeadline(task.getId(), shiftedDeadline);

        assertEquals(shiftedDeadline, shifted.getDueDate());
        assertFalse(shifted.isOverdue());
    }

    @Test
    public void testShiftDeadlineRejectCompletedTask() {
        TaskResponse task = taskService.createTask(projectId, new TaskRequest("Done Task", "Desc", TaskStatus.DONE, TaskPriority.LOW, LocalDate.now().plusDays(2), null));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            taskService.shiftDeadline(task.getId(), LocalDate.now().plusDays(15));
        });
        assertEquals("Cannot shift deadline for a completed task", ex.getMessage());
    }

    @Test
    public void testShiftDeadlineRejectPastDate() {
        TaskResponse task = taskService.createTask(projectId, new TaskRequest("Active Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, LocalDate.now().plusDays(2), null));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            taskService.shiftDeadline(task.getId(), LocalDate.now().minusDays(1));
        });
        assertEquals("Cannot shift deadline to a date in the past", ex.getMessage());
    }

    @Test
    public void testShiftDeadlineRejectNullDate() {
        TaskResponse task = taskService.createTask(projectId, new TaskRequest("Active Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, LocalDate.now().plusDays(2), null));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            taskService.shiftDeadline(task.getId(), null);
        });
        assertEquals("New deadline cannot be null", ex.getMessage());
    }

    @Test
    public void testShiftDeadlineRejectSameDate() {
        LocalDate sameDate = LocalDate.now().plusDays(5);
        TaskResponse task = taskService.createTask(projectId, new TaskRequest("Active Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, sameDate, null));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            taskService.shiftDeadline(task.getId(), sameDate);
        });
        assertEquals("New deadline must be different from current deadline", ex.getMessage());
    }

    @Test
    public void testUpdateTaskRejectsInvalidDeadlineShiftToPast() {
        LocalDate initialDeadline = LocalDate.now().plusDays(3);
        TaskResponse task = taskService.createTask(projectId, new TaskRequest("Update Reject Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, initialDeadline, null));

        TaskRequest invalidUpdate = new TaskRequest("Update Reject Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, LocalDate.now().minusDays(2), null);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            taskService.updateTask(task.getId(), invalidUpdate);
        });
        assertEquals("Cannot shift deadline to a date in the past", ex.getMessage());
    }
}
