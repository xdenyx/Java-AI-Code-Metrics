package com.research.tasktracker;

import com.research.tasktracker.dto.TransitionRequest;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskDependency;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.TaskStatusTransition;
import com.research.tasktracker.repository.TaskDependencyRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.TaskStatusTransitionRepository;
import com.research.tasktracker.service.AuditService;
import com.research.tasktracker.service.ForbiddenOperationException;
import com.research.tasktracker.service.InvalidRequestException;
import com.research.tasktracker.service.ResourceNotFoundException;
import com.research.tasktracker.service.TaskService;
import com.research.tasktracker.service.WorkflowService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WorkflowServiceTest {

    private TaskRepository tasks;
    private TaskDependencyRepository deps;
    private TaskStatusTransitionRepository transitions;
    private WorkflowService service;
    private Task task;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        tasks = Mockito.mock(TaskRepository.class);
        deps = Mockito.mock(TaskDependencyRepository.class);
        transitions = Mockito.mock(TaskStatusTransitionRepository.class);
        AuditService audit = Mockito.mock(AuditService.class);
        Mockito.when(audit.currentPrincipal()).thenReturn("alice");
        service = new WorkflowService(tasks, deps, transitions, audit, Mockito.mock(TaskService.class));
        Project p = new Project();
        p.setId(1L);
        task = new Task();
        task.setId(5L);
        task.setProject(p);
        task.setStatus(TaskStatus.TODO);
        Mockito.when(tasks.findById(5L)).thenReturn(Optional.of(task));
        Mockito.when(tasks.save(Mockito.any(Task.class))).thenAnswer(inv -> inv.getArgument(0));
        Mockito.when(deps.findByTaskId(Mockito.anyLong())).thenReturn(Collections.emptyList());
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void login(String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "alice", null, Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private TransitionRequest req(TaskStatus s, String comment) {
        TransitionRequest r = new TransitionRequest();
        r.setStatus(s);
        r.setComment(comment);
        return r;
    }

    @Test
    void validTransitionUpdatesStatusAndRecordsHistory() {
        login("MEMBER");
        service.transition(5L, req(TaskStatus.IN_PROGRESS, null));
        assertEquals(TaskStatus.IN_PROGRESS, task.getStatus());
        ArgumentCaptor<TaskStatusTransition> c = ArgumentCaptor.forClass(TaskStatusTransition.class);
        Mockito.verify(transitions).save(c.capture());
        assertEquals(TaskStatus.TODO, c.getValue().getFromStatus());
        assertEquals(TaskStatus.IN_PROGRESS, c.getValue().getToStatus());
        assertEquals("alice", c.getValue().getActor());
    }

    @Test
    void invalidTransitionIsRejected() {
        login("ADMIN");
        assertThrows(InvalidRequestException.class, () -> service.transition(5L, req(TaskStatus.DONE, "x")));
        assertThrows(InvalidRequestException.class, () -> service.transition(5L, req(TaskStatus.TODO, null)));
        assertThrows(InvalidRequestException.class, () -> service.transition(5L, req(null, null)));
        assertEquals(TaskStatus.TODO, task.getStatus());
    }

    @Test
    void commentRequiredForBlockedAndDone() {
        login("MEMBER");
        task.setStatus(TaskStatus.IN_PROGRESS);
        assertThrows(InvalidRequestException.class, () -> service.transition(5L, req(TaskStatus.BLOCKED, null)));
        assertThrows(InvalidRequestException.class, () -> service.transition(5L, req(TaskStatus.BLOCKED, "   ")));
        service.transition(5L, req(TaskStatus.BLOCKED, " waiting on vendor "));
        assertEquals(TaskStatus.BLOCKED, task.getStatus());
        ArgumentCaptor<TaskStatusTransition> c = ArgumentCaptor.forClass(TaskStatusTransition.class);
        Mockito.verify(transitions).save(c.capture());
        assertEquals("waiting on vendor", c.getValue().getComment());
    }

    @Test
    void doneFromReviewNeedsCommentButNotAdmin() {
        login("MEMBER");
        task.setStatus(TaskStatus.IN_REVIEW);
        assertThrows(InvalidRequestException.class, () -> service.transition(5L, req(TaskStatus.DONE, null)));
        service.transition(5L, req(TaskStatus.DONE, "reviewed"));
        assertEquals(TaskStatus.DONE, task.getStatus());
    }

    @Test
    void adminOnlyTransitionForbiddenForMember() {
        login("MEMBER");
        task.setStatus(TaskStatus.IN_PROGRESS);
        assertThrows(ForbiddenOperationException.class,
                () -> service.transition(5L, req(TaskStatus.DONE, "forced")));
        login("ADMIN");
        service.transition(5L, req(TaskStatus.DONE, "forced"));
        assertEquals(TaskStatus.DONE, task.getStatus());
    }

    @Test
    void doneRejectedWhileBlockerOpen() {
        login("MEMBER");
        task.setStatus(TaskStatus.IN_REVIEW);
        Task blocker = new Task();
        blocker.setId(6L);
        blocker.setStatus(TaskStatus.IN_PROGRESS);
        Mockito.when(tasks.findById(6L)).thenReturn(Optional.of(blocker));
        Mockito.when(deps.findByTaskId(5L)).thenReturn(Collections.singletonList(new TaskDependency(5L, 6L)));
        assertThrows(InvalidRequestException.class, () -> service.transition(5L, req(TaskStatus.DONE, "done")));
        blocker.setStatus(TaskStatus.DONE);
        service.transition(5L, req(TaskStatus.DONE, "done"));
        assertEquals(TaskStatus.DONE, task.getStatus());
    }

    @Test
    void missingTaskIsNotFound() {
        Mockito.when(tasks.findById(9L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.transition(9L, req(TaskStatus.TODO, null)));
        assertThrows(ResourceNotFoundException.class, () -> service.history(9L));
        assertThrows(ResourceNotFoundException.class, () -> service.allowed(9L));
    }

    @Test
    void allowedDependsOnRole() {
        task.setStatus(TaskStatus.DONE);
        login("MEMBER");
        assertEquals(0, service.allowed(5L).size());
        login("ADMIN");
        assertEquals(2, service.allowed(5L).size());
    }
}
