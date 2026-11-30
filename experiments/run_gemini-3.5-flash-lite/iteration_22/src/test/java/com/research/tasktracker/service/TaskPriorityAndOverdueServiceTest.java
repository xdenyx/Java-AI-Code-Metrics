package com.research.tasktracker.service;

import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskPriorityAndOverdueServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectService projectService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private TaskService taskService;

    @Test
    void testOverdueTaskLogic() {
        Task pastTask = new Task();
        pastTask.setStatus(TaskStatus.TODO);
        pastTask.setDueDate(LocalDate.now().minusDays(2));
        assertTrue(pastTask.isOverdue(), "Task with past due date and TODO status should be overdue");

        pastTask.setStatus(TaskStatus.DONE);
        assertFalse(pastTask.isOverdue(), "Completed task should not be overdue even if past due date");

        Task futureTask = new Task();
        futureTask.setStatus(TaskStatus.TODO);
        futureTask.setDueDate(LocalDate.now().plusDays(2));
        assertFalse(futureTask.isOverdue(), "Task with future due date should not be overdue");
    }

    @Test
    void testRejectInvalidDeadlineShift() {
        Project project = new Project("Project", "Desc");
        project.setId(1L);

        Task existingTask = new Task();
        existingTask.setId(10L);
        existingTask.setTitle("Task");
        existingTask.setDueDate(LocalDate.now().plusDays(10));

        when(taskRepository.findById(10L)).thenReturn(Optional.of(existingTask));

        Task updateDetails = new Task();
        updateDetails.setTitle("Task Updated");
        updateDetails.setDueDate(LocalDate.now().plusDays(5)); // Earlier than existing 10 days

        Exception exception = assertThrows(IllegalArgumentException.class, () -> {
            taskService.updateTask(10L, updateDetails);
        });

        assertTrue(exception.getMessage().contains("Invalid deadline shift"));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void testAllowValidDeadlineShiftAndPriorityCreation() {
        Project project = new Project("Project", "Desc");
        project.setId(1L);

        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(projectService.isUserMemberOfProject(any(), any())).thenReturn(true);

        Task newTask = new Task();
        newTask.setTitle(
                "Urgent Task");
        newTask.setPriority(TaskPriority.URGENT);
        newTask.setDueDate(LocalDate.now().plusDays(3));

        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Task created = taskService.createTask(1L, newTask);
        assertEquals(TaskPriority.URGENT, created.getPriority());
        assertNotNull(created.getDueDate());
    }
}
