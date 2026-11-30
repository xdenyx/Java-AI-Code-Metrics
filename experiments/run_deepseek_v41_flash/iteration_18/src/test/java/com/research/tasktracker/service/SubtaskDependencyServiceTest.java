package com.research.tasktracker.service;

import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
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

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SubtaskDependencyServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectRepository projectRepository;

    @InjectMocks
    private TaskService taskService;

    private Task task(Long id, String title, TaskStatus status) {
        Task task = new Task();
        task.setId(id);
        task.setTitle(title);
        task.setStatus(status);
        return task;
    }

    private Project project(Long id, String name) {
        Project project = new Project(name, name + " description");
        project.setId(id);
        return project;
    }

    @Test
    void createSubtaskLinksParentAndProject() {
        Project project = project(1L, "Alpha");
        Task parent = task(10L, "Parent task", TaskStatus.TODO);
        parent.setProject(project);

        when(taskRepository.findById(10L)).thenReturn(Optional.of(parent));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> {
            Task saved = invocation.getArgument(0);
            saved.setId(11L);
            return saved;
        });

        TaskRequest request = new TaskRequest("Child task", "desc", TaskStatus.TODO, null);
        TaskResponse response = taskService.createSubtask(10L, request);

        assertEquals(11L, response.getId());
        assertEquals("Child task", response.getTitle());
        assertEquals(10L, response.getParentTaskId());
        assertEquals(1L, response.getProjectId());
        assertEquals(TaskStatus.TODO, response.getStatus());
    }

    @Test
    void createSubtaskThrowsWhenParentMissing() {
        when(taskRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> taskService.createSubtask(999L, new TaskRequest("Orphan", null, TaskStatus.TODO, null)));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void findSubtasksReturnsChildren() {
        Task parent = task(20L, "Parent", TaskStatus.TODO);
        when(taskRepository.findById(20L)).thenReturn(Optional.of(parent));
        when(taskRepository.findByParentTaskIdOrderByIdAsc(20L))
                .thenReturn(List.of(task(21L, "Child 1", TaskStatus.TODO), task(22L, "Child 2", TaskStatus.TODO)));

        List<TaskResponse> subtasks = taskService.findSubtasks(20L);

        assertEquals(2, subtasks.size());
        assertEquals(21L, subtasks.get(0).getId());
    }

    @Test
    void findSubtasksUnknownParentThrows() {
        when(taskRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> taskService.findSubtasks(404L));
    }

    @Test
    void addBlockerAddsDependency() {
        Task target = task(30L, "Target", TaskStatus.TODO);
        Task blocker = task(31L, "Blocker", TaskStatus.TODO);
        when(taskRepository.findById(30L)).thenReturn(Optional.of(target));
        when(taskRepository.findById(31L)).thenReturn(Optional.of(blocker));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TaskResponse response = taskService.addBlocker(30L, 31L);

        assertTrue(response.getBlockerIds().contains(31L));
        assertEquals(1, target.getBlockers().size());
    }

    @Test
    void addBlockerRejectsSelfReference() {
        assertThrows(IllegalArgumentException.class, () -> taskService.addBlocker(30L, 30L));
        verify(taskRepository, never()).findById(any());
    }

    @Test
    void addBlockerRejectsDirectCycle() {
        Task a = task(40L, "A", TaskStatus.TODO);
        Task b = task(41L, "B", TaskStatus.TODO);
        a.getBlockers().add(b);
        when(taskRepository.findById(41L)).thenReturn(Optional.of(b));
        when(taskRepository.findById(40L)).thenReturn(Optional.of(a));

        assertThrows(IllegalArgumentException.class, () -> taskService.addBlocker(41L, 40L));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void addBlockerRejectsTransitiveCycle() {
        Task a = task(50L, "A", TaskStatus.TODO);
        Task b = task(51L, "B", TaskStatus.TODO);
        Task c = task(52L, "C", TaskStatus.TODO);
        a.getBlockers().add(b);
        b.getBlockers().add(c);
        when(taskRepository.findById(52L)).thenReturn(Optional.of(c));
        when(taskRepository.findById(50L)).thenReturn(Optional.of(a));

        assertThrows(IllegalArgumentException.class, () -> taskService.addBlocker(52L, 50L));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void addBlockerThrowsWhenBlockerMissing() {
        Task target = task(60L, "Target", TaskStatus.TODO);
        when(taskRepository.findById(60L)).thenReturn(Optional.of(target));
        when(taskRepository.findById(61L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> taskService.addBlocker(60L, 61L));
    }

    @Test
    void removeBlockerRemovesDependency() {
        Task target = task(70L, "Target", TaskStatus.TODO);
        Task blocker = task(71L, "Blocker", TaskStatus.TODO);
        target.getBlockers().add(blocker);
        when(taskRepository.findById(70L)).thenReturn(Optional.of(target));
        when(taskRepository.findById(71L)).thenReturn(Optional.of(blocker));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        taskService.removeBlocker(70L, 71L);

        assertTrue(target.getBlockers().isEmpty());
        verify(taskRepository).save(target);
    }

    @Test
    void removeBlockerThrowsWhenNotPresent() {
        Task target = task(80L, "Target", TaskStatus.TODO);
        Task blocker = task(81L, "Blocker", TaskStatus.TODO);
        when(taskRepository.findById(80L)).thenReturn(Optional.of(target));
        when(taskRepository.findById(81L)).thenReturn(Optional.of(blocker));

        assertThrows(ResourceNotFoundException.class, () -> taskService.removeBlocker(80L, 81L));
    }

    @Test
    void updateRejectsDoneWhenBlockerIsNotDone() {
        Task target = task(90L, "Target", TaskStatus.TODO);
        Task blocker = task(91L, "Blocker", TaskStatus.IN_PROGRESS);
        target.getBlockers().add(blocker);
        when(taskRepository.findById(90L)).thenReturn(Optional.of(target));

        TaskRequest request = new TaskRequest("Target", "desc", TaskStatus.DONE, null);

        assertThrows(IllegalArgumentException.class, () -> taskService.update(90L, request));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void updateAllowsDoneWhenAllBlockersAreDone() {
        Task target = task(100L, "Target", TaskStatus.TODO);
        Task blocker = task(101L, "Blocker", TaskStatus.DONE);
        target.getBlockers().add(blocker);
        when(taskRepository.findById(100L)).thenReturn(Optional.of(target));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TaskRequest request = new TaskRequest("Target", "desc", TaskStatus.DONE, null);
        TaskResponse response = taskService.update(100L, request);

        assertEquals(TaskStatus.DONE, response.getStatus());
        assertTrue(response.getBlockerIds().contains(101L));
    }

    @Test
    void updateToInProgressDoesNotRequireBlockersDone() {
        Task target = task(110L, "Target", TaskStatus.TODO);
        Task blocker = task(111L, "Blocker", TaskStatus.TODO);
        target.getBlockers().add(blocker);
        when(taskRepository.findById(110L)).thenReturn(Optional.of(target));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TaskRequest request = new TaskRequest("Target", "desc", TaskStatus.IN_PROGRESS, null);
        TaskResponse response = taskService.update(110L, request);

        assertEquals(TaskStatus.IN_PROGRESS, response.getStatus());
    }
}
