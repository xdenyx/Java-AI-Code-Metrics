package com.research.tasktracker.service;

import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskSubtaskAndDependencyServiceTest {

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
    void testCreateSubtaskSuccess() {
        Project project = new Project("Project", "Desc");
        project.setId(1L);

        Task parent = new Task();
        parent.setId(10L);
        parent.setTitle("Parent Task");
        parent.setProject(project);

        when(taskRepository.findById(10L)).thenReturn(Optional.of(parent));
        when(projectService.isUserMemberOfProject(any(), any())).thenReturn(true);
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        Task subtask = new Task();
        subtask.setTitle("Subtask A");

        Task created = taskService.createSubtask(10L, subtask);
        assertNotNull(created.getParentTask());
        assertEquals(10L, created.getParentTask().getId());
        assertEquals(project, created.getProject());
    }

    @Test
    void testPreventMarkingDoneWhenBlockerNotDone() {
        Task blocker = new Task();
        blocker.setId(1L);
        blocker.setTitle("Blocker");
        blocker.setStatus(TaskStatus.TODO);

        Task task = new Task();
        task.setId(2L);
        task.setTitle("Main Task");
        task.setStatus(TaskStatus.TODO);
        task.getBlockers().add(blocker);

        when(taskRepository.findById(2L)).thenReturn(Optional.of(task));

        Task updateDetails = new Task();
        updateDetails.setTitle("Main Task");
        updateDetails.setStatus(TaskStatus.DONE);

        Exception ex = assertThrows(IllegalStateException.class, () -> {
            taskService.updateTask(2L, updateDetails);
        });

        assertTrue(ex.getMessage().contains("Task cannot be marked as DONE"));
    }

    @Test
    void testAllowMarkingDoneWhenBlockerIsDone() {
        Task blocker = new Task();
        blocker.setId(1L);
        blocker.setTitle("Blocker");
        blocker.setStatus(TaskStatus.DONE);

        Task task = new Task();
        task.setId(2L);
        task.setTitle("Main Task");
        task.setStatus(TaskStatus.TODO);
        task.getBlockers().add(blocker);

        when(taskRepository.findById(2L)).thenReturn(Optional.of(task));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        Task updateDetails = new Task();
        updateDetails.setTitle("Main Task");
        updateDetails.setStatus(TaskStatus.DONE);

        Task updated = taskService.updateTask(2L, updateDetails);
        assertEquals(TaskStatus.DONE, updated.getStatus());
    }

    @Test
    void testDetectCircularDependency() {
        Task taskA = new Task();
        taskA.setId(1L);
        taskA.setTitle("Task A");

        Task taskB = new Task();
        taskB.setId(2L);
        taskB.setTitle("Task B");
        taskB.getBlockers().add(taskA); // B depends on A

        when(taskRepository.findById(1L)).thenReturn(Optional.of(taskA));
        when(taskRepository.findById(2L)).thenReturn(Optional.of(taskB));

        // Try to add B as blocker to A (A depends on B -> cycle A -> B -> A)
        Exception ex = assertThrows(IllegalArgumentException.class, () -> {
            taskService.addBlocker(1L, 2L);
        });

        assertTrue(ex.getMessage().contains("Circular task dependency detected"));
    }
}
