package com.research.tasktracker.service;

import com.research.tasktracker.dto.AssigneeRequest;
import com.research.tasktracker.dto.BulkItemResult;
import com.research.tasktracker.dto.BulkLabelRequest;
import com.research.tasktracker.dto.BulkOperationResponse;
import com.research.tasktracker.dto.BulkReassignRequest;
import com.research.tasktracker.dto.BulkStatusUpdateRequest;
import com.research.tasktracker.dto.StatusTransitionRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ForbiddenOperationException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.BulkMode;
import com.research.tasktracker.model.TaskStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BulkOperationServiceTest {

    @Mock
    private TaskService taskService;

    @Mock
    private LabelService labelService;

    @Mock
    private BulkTransactionalProcessor transactionalProcessor;

    @InjectMocks
    private BulkOperationService bulkOperationService;

    private BulkStatusUpdateRequest statusRequest(List<Long> taskIds, TaskStatus status, BulkMode mode) {
        BulkStatusUpdateRequest request = new BulkStatusUpdateRequest();
        request.setTaskIds(taskIds);
        request.setStatus(status);
        request.setMode(mode);
        return request;
    }

    private BulkReassignRequest reassignRequest(List<Long> taskIds, String email, BulkMode mode) {
        BulkReassignRequest request = new BulkReassignRequest();
        request.setTaskIds(taskIds);
        request.setAssigneeEmail(email);
        request.setMode(mode);
        return request;
    }

    private BulkLabelRequest labelRequest(List<Long> taskIds, Long labelId, BulkMode mode) {
        BulkLabelRequest request = new BulkLabelRequest();
        request.setTaskIds(taskIds);
        request.setLabelId(labelId);
        request.setMode(mode);
        return request;
    }

    @Test
    void bestEffortStatusReportsPartialFailure() {
        when(taskService.transitionStatus(eq(1L), any(StatusTransitionRequest.class))).thenReturn(new TaskResponse());
        when(taskService.transitionStatus(eq(2L), any(StatusTransitionRequest.class)))
                .thenThrow(new IllegalArgumentException("Invalid status transition"));

        BulkOperationResponse response = bulkOperationService.bulkStatusUpdate(
                statusRequest(Arrays.asList(1L, 2L), TaskStatus.IN_PROGRESS, BulkMode.BEST_EFFORT));

        assertEquals(BulkMode.BEST_EFFORT, response.getMode());
        assertEquals(2, response.getTotalItems());
        assertEquals(1, response.getSuccessCount());
        assertEquals(1, response.getFailureCount());
        assertEquals(2, response.getResults().size());

        BulkItemResult first = response.getResults().get(0);
        assertTrue(first.isSuccess());
        assertEquals(1L, first.getTaskId());
        assertNull(first.getErrorCode());

        BulkItemResult second = response.getResults().get(1);
        assertFalse(second.isSuccess());
        assertEquals(2L, second.getTaskId());
        assertEquals(BulkOperationService.ERROR_VALIDATION, second.getErrorCode());
        assertEquals("Invalid status transition", second.getErrorMessage());

        verify(transactionalProcessor, never()).applyStatusUpdates(anyList(), any(), any());
    }

    @Test
    void bestEffortStatusAllSucceed() {
        when(taskService.transitionStatus(anyLong(), any(StatusTransitionRequest.class))).thenReturn(new TaskResponse());

        BulkOperationResponse response = bulkOperationService.bulkStatusUpdate(
                statusRequest(Arrays.asList(1L, 2L, 3L), TaskStatus.DONE, BulkMode.BEST_EFFORT));

        assertEquals(3, response.getSuccessCount());
        assertEquals(0, response.getFailureCount());
        verify(taskService, times(3)).transitionStatus(anyLong(), any(StatusTransitionRequest.class));
    }

    @Test
    void bestEffortReassignReportsForbidden() {
        when(taskService.assignTask(eq(1L), any(AssigneeRequest.class))).thenReturn(new TaskResponse());
        when(taskService.assignTask(eq(2L), any(AssigneeRequest.class)))
                .thenThrow(new ForbiddenOperationException("Not allowed"));

        BulkOperationResponse response = bulkOperationService.bulkReassign(
                reassignRequest(Arrays.asList(1L, 2L), "x@example.com", BulkMode.BEST_EFFORT));

        assertEquals(1, response.getSuccessCount());
        assertEquals(1, response.getFailureCount());
        assertEquals(BulkOperationService.ERROR_FORBIDDEN, response.getResults().get(1).getErrorCode());
    }

    @Test
    void bestEffortReassignReportsNotFound() {
        when(taskService.assignTask(anyLong(), any(AssigneeRequest.class)))
                .thenThrow(new ResourceNotFoundException("Task not found: 99"));

        BulkOperationResponse response = bulkOperationService.bulkReassign(
                reassignRequest(Collections.singletonList(99L), "x@example.com", BulkMode.BEST_EFFORT));

        assertEquals(1, response.getFailureCount());
        assertEquals(BulkOperationService.ERROR_NOT_FOUND, response.getResults().get(0).getErrorCode());
    }

    @Test
    void bestEffortApplyLabelsReportsMixedResults() {
        when(labelService.addLabelToTask(eq(1L), eq(10L))).thenReturn(new TaskResponse());
        when(labelService.addLabelToTask(eq(2L), eq(10L)))
                .thenThrow(new IllegalArgumentException("Label does not belong to project"));

        BulkOperationResponse response = bulkOperationService.bulkApplyLabel(
                labelRequest(Arrays.asList(1L, 2L), 10L, BulkMode.BEST_EFFORT));

        assertEquals(1, response.getSuccessCount());
        assertEquals(1, response.getFailureCount());
        assertEquals(BulkOperationService.ERROR_VALIDATION, response.getResults().get(1).getErrorCode());
    }

    @Test
    void transactionalStatusDelegatesToProcessor() {
        BulkOperationResponse response = bulkOperationService.bulkStatusUpdate(
                statusRequest(Arrays.asList(10L, 20L), TaskStatus.DONE, BulkMode.TRANSACTIONAL));

        verify(transactionalProcessor).applyStatusUpdates(
                eq(Arrays.asList(10L, 20L)), eq(TaskStatus.DONE), any());
        verify(taskService, never()).transitionStatus(anyLong(), any(StatusTransitionRequest.class));
        assertEquals(BulkMode.TRANSACTIONAL, response.getMode());
        assertEquals(2, response.getSuccessCount());
        assertEquals(0, response.getFailureCount());
    }

    @Test
    void transactionalStatusPropagatesFailure() {
        doThrow(new IllegalArgumentException("boom")).when(transactionalProcessor)
                .applyStatusUpdates(anyList(), any(), any());

        assertThrows(IllegalArgumentException.class, () -> bulkOperationService.bulkStatusUpdate(
                statusRequest(Arrays.asList(1L, 2L), TaskStatus.IN_PROGRESS, BulkMode.TRANSACTIONAL)));

        verify(taskService, never()).transitionStatus(anyLong(), any(StatusTransitionRequest.class));
    }

    @Test
    void transactionalReassignDelegatesToProcessor() {
        BulkOperationResponse response = bulkOperationService.bulkReassign(
                reassignRequest(Arrays.asList(5L), "y@example.com", BulkMode.TRANSACTIONAL));

        verify(transactionalProcessor).applyReassignments(eq(Collections.singletonList(5L)), eq("y@example.com"));
        verify(taskService, never()).assignTask(anyLong(), any(AssigneeRequest.class));
        assertEquals(1, response.getSuccessCount());
    }

    @Test
    void transactionalLabelsDelegatesToProcessor() {
        BulkOperationResponse response = bulkOperationService.bulkApplyLabel(
                labelRequest(Arrays.asList(7L), 77L, BulkMode.TRANSACTIONAL));

        verify(transactionalProcessor).applyLabels(eq(Collections.singletonList(7L)), eq(77L));
        verify(labelService, never()).addLabelToTask(anyLong(), anyLong());
        assertEquals(1, response.getSuccessCount());
    }

    @Test
    void emptyTaskIdsThrowsValidationError() {
        assertThrows(IllegalArgumentException.class, () -> bulkOperationService.bulkStatusUpdate(
                statusRequest(Collections.emptyList(), TaskStatus.TODO, null)));
    }

    @Test
    void nullStatusThrowsValidationError() {
        assertThrows(IllegalArgumentException.class, () -> bulkOperationService.bulkStatusUpdate(
                statusRequest(Collections.singletonList(1L), null, null)));
    }

    @Test
    void missingAssigneeEmailThrowsValidationError() {
        BulkReassignRequest request = new BulkReassignRequest();
        request.setTaskIds(Collections.singletonList(1L));
        request.setMode(BulkMode.BEST_EFFORT);

        assertThrows(IllegalArgumentException.class, () -> bulkOperationService.bulkReassign(request));
    }

    @Test
    void missingLabelIdThrowsValidationError() {
        BulkLabelRequest request = new BulkLabelRequest();
        request.setTaskIds(Collections.singletonList(1L));
        request.setMode(BulkMode.BEST_EFFORT);

        assertThrows(IllegalArgumentException.class, () -> bulkOperationService.bulkApplyLabel(request));
    }

    @Test
    void modeDefaultsToBestEffortWhenOmitted() {
        when(taskService.transitionStatus(anyLong(), any(StatusTransitionRequest.class))).thenReturn(new TaskResponse());

        BulkOperationResponse response = bulkOperationService.bulkStatusUpdate(
                statusRequest(Collections.singletonList(1L), TaskStatus.TODO, null));

        assertEquals(BulkMode.BEST_EFFORT, response.getMode());
    }

    @Test
    void duplicateTaskIdsAreDeduplicated() {
        when(taskService.transitionStatus(anyLong(), any(StatusTransitionRequest.class))).thenReturn(new TaskResponse());

        BulkOperationResponse response = bulkOperationService.bulkStatusUpdate(
                statusRequest(Arrays.asList(1L, 1L, 2L, 2L), TaskStatus.TODO, BulkMode.BEST_EFFORT));

        assertEquals(2, response.getTotalItems());
        verify(taskService, times(1)).transitionStatus(eq(1L), any(StatusTransitionRequest.class));
        verify(taskService, times(1)).transitionStatus(eq(2L), any(StatusTransitionRequest.class));
    }
}
