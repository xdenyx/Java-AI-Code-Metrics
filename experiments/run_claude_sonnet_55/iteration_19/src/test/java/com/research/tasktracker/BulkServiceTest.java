package com.research.tasktracker;

import com.research.tasktracker.dto.BulkAssignRequest;
import com.research.tasktracker.dto.BulkLabelRequest;
import com.research.tasktracker.dto.BulkMode;
import com.research.tasktracker.dto.BulkResponse;
import com.research.tasktracker.dto.BulkStatusRequest;
import com.research.tasktracker.dto.TransitionRequest;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskLabelRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.service.AuditService;
import com.research.tasktracker.service.BulkService;
import com.research.tasktracker.service.InvalidRequestException;
import com.research.tasktracker.service.LabelService;
import com.research.tasktracker.service.ResourceNotFoundException;
import com.research.tasktracker.service.TaskService;
import com.research.tasktracker.service.WorkflowService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BulkServiceTest {

    private TaskRepository tasks;
    private ProjectRepository projects;
    private WorkflowService workflow;
    private TaskService taskService;
    private LabelService labelService;
    private LabelRepository labels;
    private TaskLabelRepository taskLabels;
    private BulkService service;

    @BeforeEach
    void setUp() {
        tasks = Mockito.mock(TaskRepository.class);
        projects = Mockito.mock(ProjectRepository.class);
        workflow = Mockito.mock(WorkflowService.class);
        taskService = Mockito.mock(TaskService.class);
        labelService = Mockito.mock(LabelService.class);
        labels = Mockito.mock(LabelRepository.class);
        taskLabels = Mockito.mock(TaskLabelRepository.class);
        service = new BulkService(tasks, projects, workflow, taskService, labelService, labels, taskLabels,
                Mockito.mock(AuditService.class), Mockito.mock(PlatformTransactionManager.class));
        Mockito.when(projects.existsById(1L)).thenReturn(true);
        Project p = new Project();
        p.setId(1L);
        Project other = new Project();
        other.setId(2L);
        for (long id = 1; id <= 3; id++) {
            Task t = new Task();
            t.setId(id);
            t.setProject(p);
            t.setStatus(TaskStatus.TODO);
            Mockito.when(tasks.findById(id)).thenReturn(Optional.of(t));
        }
        Task foreign = new Task();
        foreign.setId(9L);
        foreign.setProject(other);
        Mockito.when(tasks.findById(9L)).thenReturn(Optional.of(foreign));
        Mockito.when(tasks.findById(404L)).thenReturn(Optional.empty());
    }

    private BulkStatusRequest status(BulkMode mode, Long... ids) {
        BulkStatusRequest r = new BulkStatusRequest();
        r.setTaskIds(new ArrayList<>(Arrays.asList(ids)));
        r.setStatus(TaskStatus.IN_PROGRESS);
        r.setMode(mode);
        return r;
    }

    private void failValidationFor(long id) {
        Mockito.doThrow(new InvalidRequestException("nope")).when(workflow)
                .validate(Mockito.argThat(t -> t != null && t.getId() == id), Mockito.any(TransitionRequest.class));
    }

    @Test
    void bestEffortAppliesValidItemsAndReportsFailures() {
        failValidationFor(2L);
        BulkResponse r = service.bulkStatus(1L, status(null, 1L, 2L, 3L, 9L, 404L));
        assertEquals(BulkMode.BEST_EFFORT, r.getMode());
        assertEquals(5, r.getTotal());
        assertEquals(2, r.getSucceeded());
        assertEquals(3, r.getFailed());
        assertTrue(r.getResults().get(0).isSuccess());
        assertEquals("nope", r.getResults().get(1).getError());
        assertFalse(r.getResults().get(3).isSuccess());
        assertFalse(r.getResults().get(4).isSuccess());
        Mockito.verify(workflow).transition(Mockito.eq(1L), Mockito.any(TransitionRequest.class));
        Mockito.verify(workflow).transition(Mockito.eq(3L), Mockito.any(TransitionRequest.class));
        Mockito.verify(workflow, Mockito.never()).transition(Mockito.eq(2L), Mockito.any(TransitionRequest.class));
    }

    @Test
    void bestEffortApplyExceptionIsReportedPerItem() {
        Mockito.when(workflow.transition(Mockito.eq(2L), Mockito.any(TransitionRequest.class)))
                .thenThrow(new RuntimeException("boom"));
        BulkResponse r = service.bulkStatus(1L, status(BulkMode.BEST_EFFORT, 1L, 2L, 3L));
        assertEquals(2, r.getSucceeded());
        assertEquals("boom", r.getResults().get(1).getError());
    }

    @Test
    void transactionalWithInvalidItemAppliesNothing() {
        failValidationFor(2L);
        BulkResponse r = service.bulkStatus(1L, status(BulkMode.TRANSACTIONAL, 1L, 2L, 3L));
        assertFalse(r.isApplied());
        assertEquals(0, r.getSucceeded());
        assertEquals(3, r.getFailed());
        assertEquals("nope", r.getResults().get(1).getError());
        assertTrue(r.getResults().get(0).getError().startsWith("Not applied"));
        Mockito.verify(workflow, Mockito.never()).transition(Mockito.anyLong(), Mockito.any(TransitionRequest.class));
    }

    @Test
    void transactionalAllValidApplied() {
        BulkResponse r = service.bulkStatus(1L, status(BulkMode.TRANSACTIONAL, 1L, 2L, 3L));
        assertTrue(r.isApplied());
        assertEquals(3, r.getSucceeded());
        Mockito.verify(workflow, Mockito.times(3)).transition(Mockito.anyLong(), Mockito.any(TransitionRequest.class));
    }

    @Test
    void transactionalApplyFailureReportsRollback() {
        Mockito.when(workflow.transition(Mockito.eq(2L), Mockito.any(TransitionRequest.class)))
                .thenThrow(new RuntimeException("boom"));
        BulkResponse r = service.bulkStatus(1L, status(BulkMode.TRANSACTIONAL, 1L, 2L, 3L));
        assertFalse(r.isApplied());
        assertEquals(0, r.getSucceeded());
        assertEquals("boom", r.getResults().get(1).getError());
        assertTrue(r.getResults().get(0).getError().startsWith("Rolled back"));
    }

    @Test
    void duplicateIdsAreProcessedOnce() {
        BulkResponse r = service.bulkStatus(1L, status(null, 1L, 1L, 2L));
        assertEquals(2, r.getTotal());
    }

    @Test
    void invalidInputsRejected() {
        assertThrows(InvalidRequestException.class, () -> service.bulkStatus(1L, status(null)));
        List<Long> many = new ArrayList<>();
        for (long i = 1; i <= 101; i++) {
            many.add(i);
        }
        BulkStatusRequest big = status(null, 1L);
        big.setTaskIds(many);
        assertThrows(InvalidRequestException.class, () -> service.bulkStatus(1L, big));
        BulkStatusRequest withNull = status(null, 1L);
        withNull.getTaskIds().add(null);
        assertThrows(InvalidRequestException.class, () -> service.bulkStatus(1L, withNull));
        assertThrows(ResourceNotFoundException.class, () -> service.bulkStatus(2L, status(null, 1L)));
    }

    @Test
    void assignValidatesEmailAndAssigns() {
        BulkAssignRequest bad = new BulkAssignRequest();
        bad.setTaskIds(new ArrayList<>(Arrays.asList(1L)));
        bad.setEmail("nope");
        assertThrows(InvalidRequestException.class, () -> service.bulkAssign(1L, bad));
        BulkAssignRequest ok = new BulkAssignRequest();
        ok.setTaskIds(new ArrayList<>(Arrays.asList(1L, 9L)));
        ok.setEmail("a@x.com");
        BulkResponse r = service.bulkAssign(1L, ok);
        assertEquals(1, r.getSucceeded());
        assertEquals(1, r.getFailed());
        Mockito.verify(taskService).assign(1L, "a@x.com");
        Mockito.verify(taskService, Mockito.never()).assign(Mockito.eq(9L), Mockito.anyString());
    }

    @Test
    void labelRules() {
        BulkLabelRequest req = new BulkLabelRequest();
        req.setTaskIds(new ArrayList<>(Arrays.asList(1L, 2L)));
        req.setLabelId(7L);
        Mockito.when(labels.findById(7L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.bulkLabel(1L, req));
        Label foreign = new Label();
        foreign.setId(7L);
        foreign.setProjectId(5L);
        Mockito.when(labels.findById(7L)).thenReturn(Optional.of(foreign));
        assertThrows(ResourceNotFoundException.class, () -> service.bulkLabel(1L, req));
        Label label = new Label();
        label.setId(7L);
        label.setProjectId(1L);
        Mockito.when(labels.findById(7L)).thenReturn(Optional.of(label));
        Mockito.when(taskLabels.existsByTaskIdAndLabelId(2L, 7L)).thenReturn(true);
        BulkResponse r = service.bulkLabel(1L, req);
        assertEquals(1, r.getSucceeded());
        assertFalse(r.getResults().get(1).isSuccess());
        Mockito.verify(labelService).attach(1L, 7L);
        req.setMode(BulkMode.TRANSACTIONAL);
        Mockito.clearInvocations(labelService);
        BulkResponse t = service.bulkLabel(1L, req);
        assertFalse(t.isApplied());
        Mockito.verify(labelService, Mockito.never()).attach(Mockito.anyLong(), Mockito.anyLong());
    }
}
