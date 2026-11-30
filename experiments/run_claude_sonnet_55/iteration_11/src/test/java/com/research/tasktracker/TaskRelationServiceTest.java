package com.research.tasktracker;

import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskDependency;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.TaskDependencyRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.service.AuditService;
import com.research.tasktracker.service.DuplicateResourceException;
import com.research.tasktracker.service.InvalidRequestException;
import com.research.tasktracker.service.ProjectService;
import com.research.tasktracker.service.ResourceNotFoundException;
import com.research.tasktracker.service.TaskDependencyService;
import com.research.tasktracker.service.TaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TaskRelationServiceTest {

    private TaskRepository repo;
    private TaskDependencyRepository deps;
    private TaskService taskService;
    private TaskDependencyService depService;
    private Project project;

    @BeforeEach
    void setUp() {
        repo = Mockito.mock(TaskRepository.class);
        deps = Mockito.mock(TaskDependencyRepository.class);
        AuditService audit = Mockito.mock(AuditService.class);
        taskService = new TaskService(repo, Mockito.mock(ProjectService.class), audit);
        taskService.setDependencyRepository(deps);
        depService = new TaskDependencyService(repo, deps, taskService, audit);
        project = new Project();
        project.setId(1L);
        Mockito.when(repo.save(Mockito.any(Task.class))).thenAnswer(inv -> inv.getArgument(0));
        Mockito.when(deps.findByTaskId(Mockito.anyLong())).thenReturn(Collections.emptyList());
        Mockito.when(deps.findByTaskIdAndBlockerId(Mockito.anyLong(), Mockito.anyLong()))
                .thenReturn(Optional.empty());
    }

    private Task task(long id, TaskStatus status) {
        Task t = new Task();
        t.setId(id);
        t.setProject(project);
        t.setTitle("T" + id);
        t.setStatus(status);
        Mockito.when(repo.findById(id)).thenReturn(Optional.of(t));
        return t;
    }

    private TaskRequest done() {
        TaskRequest r = new TaskRequest();
        r.setTitle("T");
        r.setStatus(TaskStatus.DONE);
        return r;
    }

    @Test
    void cannotCompleteTaskWithOpenBlocker() {
        task(1L, TaskStatus.TODO);
        task(2L, TaskStatus.IN_PROGRESS);
        Mockito.when(deps.findByTaskId(1L))
                .thenReturn(Collections.singletonList(new TaskDependency(1L, 2L)));
        assertThrows(InvalidRequestException.class, () -> taskService.update(1L, done()));
    }

    @Test
    void canCompleteTaskWhenBlockerDone() {
        task(1L, TaskStatus.TODO);
        task(2L, TaskStatus.DONE);
        Mockito.when(deps.findByTaskId(1L))
                .thenReturn(Collections.singletonList(new TaskDependency(1L, 2L)));
        assertEquals(TaskStatus.DONE, taskService.update(1L, done()).getStatus());
    }

    @Test
    void selfBlockerRejected() {
        task(1L, TaskStatus.TODO);
        assertThrows(InvalidRequestException.class, () -> depService.addBlocker(1L, 1L));
    }

    @Test
    void missingBlockerIsNotFound() {
        task(1L, TaskStatus.TODO);
        Mockito.when(repo.findById(9L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> depService.addBlocker(1L, 9L));
    }

    @Test
    void transitiveCycleRejected() {
        task(1L, TaskStatus.TODO);
        task(2L, TaskStatus.TODO);
        task(3L, TaskStatus.TODO);
        // 2 blocked by 3, 3 blocked by 1; now 1 blocked by 2 would close a cycle
        Mockito.when(deps.findByTaskId(2L))
                .thenReturn(Collections.singletonList(new TaskDependency(2L, 3L)));
        Mockito.when(deps.findByTaskId(3L))
                .thenReturn(Collections.singletonList(new TaskDependency(3L, 1L)));
        assertThrows(InvalidRequestException.class, () -> depService.addBlocker(1L, 2L));
    }

    @Test
    void duplicateBlockerRejected() {
        task(1L, TaskStatus.TODO);
        task(2L, TaskStatus.TODO);
        Mockito.when(deps.findByTaskIdAndBlockerId(1L, 2L))
                .thenReturn(Optional.of(new TaskDependency(1L, 2L)));
        assertThrows(DuplicateResourceException.class, () -> depService.addBlocker(1L, 2L));
    }

    @Test
    void validBlockerIsSaved() {
        task(1L, TaskStatus.TODO);
        task(2L, TaskStatus.TODO);
        depService.addBlocker(1L, 2L);
        Mockito.verify(deps).save(Mockito.any(TaskDependency.class));
    }

    @Test
    void parentCycleRejected() {
        Task a = task(1L, TaskStatus.TODO);
        Task b = task(2L, TaskStatus.TODO);
        b.setParentId(1L);
        assertThrows(InvalidRequestException.class, () -> taskService.setParent(1L, 2L));
        assertThrows(InvalidRequestException.class, () -> taskService.setParent(1L, 1L));
        assertEquals(null, a.getParentId());
    }
}
