package com.research.tasktracker.service;

import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.CircularDependencyException;
import com.research.tasktracker.exception.DuplicateResourceException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.exception.TaskBlockedException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.TaskRepository;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskSubtaskAndDependencyServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectService projectService;

    @Mock
    private AuditLogService auditLogService;

    private TaskService taskService;

    private Project project1;
    private Project project2;

    @BeforeEach
    void setUp() {
        taskService = new TaskService(taskRepository, projectService, auditLogService);
        project1 = new Project("Project 1", "Desc 1");
        project1.setId(1L);
        project2 = new Project("Project 2", "Desc 2");
        project2.setId(2L);
    }

    @Test
    void createSubtask_shouldLinkParentAndSameProject() {
        Task parent = createTask(10L, project1, "Parent", TaskStatus.TODO);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(parent));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> {
            Task t = inv.getArgument(0);
            t.setId(11L);
            return t;
        });

        TaskRequest request = new TaskRequest("Subtask", "Child work", TaskStatus.TODO, TaskPriority.HIGH, LocalDate.now().plusDays(3), null);
        TaskResponse response = taskService.createSubtask(10L, request);

        assertEquals(11L, response.getId());
        assertEquals(1L, response.getProjectId());
        assertEquals(10L, response.getParentTaskId());
        verify(auditLogService).record(eq("Task"), eq(11L), eq(AuditAction.CREATE), contains("parentTaskId=10"));
    }

    @Test
    void createTask_withCrossProjectParent_shouldThrowIllegalArgument() {
        Task parentInProj2 = createTask(20L, project2, "Other Project Parent", TaskStatus.TODO);
        when(projectService.findProjectEntityById(1L)).thenReturn(project1);
        when(taskRepository.findById(20L)).thenReturn(Optional.of(parentInProj2));

        TaskRequest request = new TaskRequest("Child", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, null, null, 20L, null);

        assertThrows(IllegalArgumentException.class, () -> taskService.createTask(1L, request));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void updateParentTask_whenSelfOrCircular_shouldThrowException() {
        Task root = createTask(1L, project1, "Root", TaskStatus.TODO);
        Task child = createTask(2L, project1, "Child", TaskStatus.TODO);
        Task grandchild = createTask(3L, project1, "Grandchild", TaskStatus.TODO);
        child.setParentTask(root);
        grandchild.setParentTask(child);

        when(taskRepository.findById(1L)).thenReturn(Optional.of(root));
        when(taskRepository.findById(3L)).thenReturn(Optional.of(grandchild));

        assertThrows(IllegalArgumentException.class, () -> taskService.updateParentTask(1L, 1L));
        assertThrows(CircularDependencyException.class, () -> taskService.updateParentTask(1L, 3L));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void updateParentTask_toNull_shouldDetachFromParent() {
        Task root = createTask(1L, project1, "Root", TaskStatus.TODO);
        Task child = createTask(2L, project1, "Child", TaskStatus.TODO);
        child.setParentTask(root);
        root.getSubtasks().add(child);

        when(taskRepository.findById(2L)).thenReturn(Optional.of(child));
        when(taskRepository.save(child)).thenReturn(child);

        TaskResponse response = taskService.updateParentTask(2L, null);

        assertNull(response.getParentTaskId());
        assertTrue(root.getSubtasks().isEmpty());
    }

    @Test
    void addBlocker_whenValid_shouldAddAndRecordAudit() {
        Task taskA = createTask(1L, project1, "Task A", TaskStatus.TODO);
        Task taskB = createTask(2L, project1, "Task B", TaskStatus.IN_PROGRESS);

        when(taskRepository.findById(1L)).thenReturn(Optional.of(taskA));
        when(taskRepository.findById(2L)).thenReturn(Optional.of(taskB));
        when(taskRepository.save(taskA)).thenReturn(taskA);

        TaskResponse response = taskService.addBlocker(1L, 2L);

        assertEquals(Collections.singletonList(2L), response.getBlockerTaskIds());
        verify(auditLogService).record(eq("Task"), eq(1L), eq(AuditAction.UPDATE), contains("Added blocker taskId=2"));
    }

    @Test
    void addBlocker_whenSelfDuplicateOrCircular_shouldThrowExpectedException() {
        Task taskA = createTask(1L, project1, "Task A", TaskStatus.TODO);
        Task taskB = createTask(2L, project1, "Task B", TaskStatus.TODO);
        Task taskC = createTask(3L, project1, "Task C", TaskStatus.TODO);

        taskA.getBlockedBy().add(taskB);
        taskB.getBlocking().add(taskA);
        taskB.getBlockedBy().add(taskC);
        taskC.getBlocking().add(taskB);

        when(taskRepository.findById(1L)).thenReturn(Optional.of(taskA));
        when(taskRepository.findById(2L)).thenReturn(Optional.of(taskB));
        when(taskRepository.findById(3L)).thenReturn(Optional.of(taskC));

        assertThrows(IllegalArgumentException.class, () -> taskService.addBlocker(1L, 1L));
        assertThrows(DuplicateResourceException.class, () -> taskService.addBlocker(1L, 2L));
        assertThrows(CircularDependencyException.class, () -> taskService.addBlocker(2L, 1L));
        assertThrows(CircularDependencyException.class, () -> taskService.addBlocker(3L, 1L));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void updateTaskStatus_whenBlockerNotDone_shouldThrowTaskBlockedException() {
        Task blocked = createTask(1L, project1, "Blocked", TaskStatus.IN_PROGRESS);
        Task blockerDone = createTask(2L, project1, "Blocker Done", TaskStatus.DONE);
        Task blockerTodo = createTask(3L, project1, "Blocker Todo", TaskStatus.TODO);
        blocked.getBlockedBy().addAll(Arrays.asList(blockerDone, blockerTodo));

        when(taskRepository.findById(1L)).thenReturn(Optional.of(blocked));

        assertThrows(TaskBlockedException.class, () -> taskService.updateTaskStatus(1L, TaskStatus.DONE));
        verify(taskRepository, never()).save(any(Task.class));

        blockerTodo.setStatus(TaskStatus.DONE);
        when(taskRepository.save(blocked)).thenReturn(blocked);
        TaskResponse doneResponse = taskService.updateTaskStatus(1L, TaskStatus.DONE);
        assertEquals(TaskStatus.DONE, doneResponse.getStatus());
    }

    @Test
    void updateTask_whenMovingToDoneWithIncompleteBlocker_shouldThrowTaskBlockedException() {
        Task blocked = createTask(1L, project1, "Blocked", TaskStatus.TODO);
        Task blocker = createTask(2L, project1, "Blocker", TaskStatus.IN_PROGRESS);
        blocked.getBlockedBy().add(blocker);

        when(taskRepository.findById(1L)).thenReturn(Optional.of(blocked));

        TaskRequest doneReq = new TaskRequest("Blocked", null, TaskStatus.DONE, TaskPriority.MEDIUM, null, null);
        assertThrows(TaskBlockedException.class, () -> taskService.updateTask(1L, doneReq));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void removeBlocker_whenNotLinked_shouldThrowResourceNotFound() {
        Task taskA = createTask(1L, project1, "Task A", TaskStatus.TODO);
        Task taskB = createTask(2L, project1, "Task B", TaskStatus.TODO);
        when(taskRepository.findById(1L)).thenReturn(Optional.of(taskA));
        when(taskRepository.findById(2L)).thenReturn(Optional.of(taskB));

        assertThrows(ResourceNotFoundException.class, () -> taskService.removeBlocker(1L, 2L));
    }

    @Test
    void getSubtasks_shouldReturnOrderedSubtasks() {
        Task parent = createTask(10L, project1, "Parent", TaskStatus.TODO);
        Task s1 = createTask(11L, project1, "Sub 1", TaskStatus.TODO);
        Task s2 = createTask(12L, project1, "Sub 2", TaskStatus.DONE);
        s1.setParentTask(parent);
        s2.setParentTask(parent);

        when(taskRepository.findById(10L)).thenReturn(Optional.of(parent));
        when(taskRepository.findByParentTaskIdOrderByIdAsc(10L)).thenReturn(Arrays.asList(s1, s2));

        List<TaskResponse> subtasks = taskService.getSubtasks(10L);
        assertEquals(2, subtasks.size());
        assertEquals(10L, subtasks.get(0).getParentTaskId());
        assertEquals(10L, subtasks.get(1).getParentTaskId());
    }

    private Task createTask(Long id, Project project, String title, TaskStatus status) {
        Task task = new Task(project, title, "Desc", status, TaskPriority.MEDIUM, null, null);
        task.setId(id);
        return task;
    }
}
