package com.research.tasktracker.service;

import com.research.tasktracker.dto.BulkOperationResponse;
import com.research.tasktracker.dto.BulkTaskAssignRequest;
import com.research.tasktracker.dto.BulkTaskLabelRequest;
import com.research.tasktracker.dto.BulkTaskStatusUpdateRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.InvalidWorkflowTransitionException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.exception.TaskBlockedException;
import com.research.tasktracker.model.BulkExecutionMode;
import com.research.tasktracker.model.BulkItemStatus;
import com.research.tasktracker.model.BulkLabelAction;
import com.research.tasktracker.model.BulkOperationType;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.LabelRepository;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BulkTaskServiceTest {

    @Mock
    private TaskService taskService;

    @Mock
    private LabelRepository labelRepository;

    @Mock
    private PlatformTransactionManager transactionManager;

    private BulkTaskService bulkTaskService;
    private List<SimpleTransactionStatus> createdStatuses;

    @BeforeEach
    void setUp() {
        createdStatuses = new ArrayList<>();
        bulkTaskService = new BulkTaskService(taskService, labelRepository, transactionManager);
    }

    private void stubTransactionManager() {
        when(transactionManager.getTransaction(any())).thenAnswer(invocation -> {
            SimpleTransactionStatus status = new SimpleTransactionStatus();
            createdStatuses.add(status);
            return status;
        });
    }

    @Test
    void bulkUpdateStatus_transactionalAllSuccess_shouldCommitAndReturnSucceededReport() {
        stubTransactionManager();
        TaskResponse r1 = new TaskResponse(1L, 10L, "Task 1", null, TaskStatus.IN_PROGRESS, TaskPriority.HIGH, null, null, false);
        TaskResponse r2 = new TaskResponse(2L, 10L, "Task 2", null, TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, null, null, false);

        when(taskService.updateTaskStatus(1L, TaskStatus.IN_PROGRESS, null)).thenReturn(r1);
        when(taskService.updateTaskStatus(2L, TaskStatus.IN_PROGRESS, null)).thenReturn(r2);

        BulkOperationResponse response = bulkTaskService.bulkUpdateStatus(
                new BulkTaskStatusUpdateRequest(Arrays.asList(1L, 2L), TaskStatus.IN_PROGRESS, null, BulkExecutionMode.TRANSACTIONAL)
        );

        assertEquals(BulkOperationType.STATUS_UPDATE, response.getOperationType());
        assertEquals(BulkExecutionMode.TRANSACTIONAL, response.getMode());
        assertFalse(response.isRolledBack());
        assertEquals(2, response.getTotalRequested());
        assertEquals(2, response.getSucceededCount());
        assertEquals(0, response.getFailedCount());
        assertEquals(0, response.getRolledBackCount());
        assertTrue(response.getResults().get(0).isSuccess());
        assertEquals(BulkItemStatus.SUCCEEDED, response.getResults().get(0).getItemStatus());
        assertEquals(1, createdStatuses.size());
        assertFalse(createdStatuses.get(0).isRollbackOnly());
        verify(transactionManager).commit(createdStatuses.get(0));
    }

    @Test
    void bulkUpdateStatus_transactionalPartialFailure_shouldSetRollbackOnlyAndMarkSuccessesRolledBack() {
        stubTransactionManager();
        TaskResponse r1 = new TaskResponse(1L, 10L, "Task 1", null, TaskStatus.DONE, TaskPriority.HIGH, null, null, false);

        when(taskService.updateTaskStatus(1L, TaskStatus.DONE, null)).thenReturn(r1);
        when(taskService.updateTaskStatus(2L, TaskStatus.DONE, null))
                .thenThrow(new TaskBlockedException("Cannot move task to DONE while blocker tasks are not DONE: [9]"));
        when(taskService.updateTaskStatus(3L, TaskStatus.DONE, null))
                .thenThrow(new AccessDeniedException("Role MEMBER is not allowed"));

        BulkOperationResponse response = bulkTaskService.bulkUpdateStatus(
                new BulkTaskStatusUpdateRequest(Arrays.asList(1L, 2L, 3L), TaskStatus.DONE, null, null)
        );

        assertEquals(BulkExecutionMode.TRANSACTIONAL, response.getMode());
        assertTrue(response.isRolledBack());
        assertEquals(3, response.getTotalRequested());
        assertEquals(0, response.getSucceededCount());
        assertEquals(2, response.getFailedCount());
        assertEquals(1, response.getRolledBackCount());

        assertEquals(BulkItemStatus.ROLLED_BACK, response.getResults().get(0).getItemStatus());
        assertFalse(response.getResults().get(0).isSuccess());
        assertNull(response.getResults().get(0).getTask());

        assertEquals(BulkItemStatus.FAILED, response.getResults().get(1).getItemStatus());
        assertEquals(400, response.getResults().get(1).getHttpStatus());
        assertEquals("TaskBlockedException", response.getResults().get(1).getErrorType());

        assertEquals(BulkItemStatus.FAILED, response.getResults().get(2).getItemStatus());
        assertEquals(403, response.getResults().get(2).getHttpStatus());

        assertEquals(1, createdStatuses.size());
        assertTrue(createdStatuses.get(0).isRollbackOnly());
    }

    @Test
    void bulkAssignTasks_bestEffortPartialFailure_shouldUseRequiresNewTransactionsAndReportPerItem() {
        stubTransactionManager();
        TaskResponse r1 = new TaskResponse(1L, 10L, "Task 1", null, TaskStatus.TODO, TaskPriority.HIGH, null, "alice@team.com", false);
        TaskResponse r3 = new TaskResponse(3L, 10L, "Task 3", null, TaskStatus.IN_PROGRESS, TaskPriority.LOW, null, "alice@team.com", false);

        when(taskService.assignTask(1L, "alice@team.com")).thenReturn(r1);
        when(taskService.assignTask(2L, "alice@team.com")).thenThrow(new ResourceNotFoundException("Task not found with id: 2"));
        when(taskService.assignTask(3L, "alice@team.com")).thenReturn(r3);

        BulkOperationResponse response = bulkTaskService.bulkAssignTasks(
                new BulkTaskAssignRequest(Arrays.asList(1L, 2L, 3L), "  alice@team.com  ", BulkExecutionMode.BEST_EFFORT)
        );

        assertEquals(BulkOperationType.REASSIGNMENT, response.getOperationType());
        assertEquals(BulkExecutionMode.BEST_EFFORT, response.getMode());
        assertFalse(response.isRolledBack());
        assertEquals(3, response.getTotalRequested());
        assertEquals(2, response.getSucceededCount());
        assertEquals(1, response.getFailedCount());
        assertEquals(0, response.getRolledBackCount());

        assertTrue(response.getResults().get(0).isSuccess());
        assertNotNull(response.getResults().get(0).getTask());
        assertFalse(response.getResults().get(1).isSuccess());
        assertEquals(404, response.getResults().get(1).getHttpStatus());
        assertTrue(response.getResults().get(2).isSuccess());

        ArgumentCaptor<TransactionDefinition> defCaptor = ArgumentCaptor.forClass(TransactionDefinition.class);
        verify(transactionManager, times(3)).getTransaction(defCaptor.capture());
        for (TransactionDefinition def : defCaptor.getAllValues()) {
            assertEquals(TransactionDefinition.PROPAGATION_REQUIRES_NEW, def.getPropagationBehavior());
        }
        assertFalse(createdStatuses.get(0).isRollbackOnly());
        assertTrue(createdStatuses.get(1).isRollbackOnly());
        assertFalse(createdStatuses.get(2).isRollbackOnly());
    }

    @Test
    void bulkApplyLabels_shouldValidateLabelExistenceAndSupportPartialFailure() {
        stubTransactionManager();
        Project proj = new Project("Alpha", "Desc");
        proj.setId(10L);
        Label label = new Label(proj, "Bug", "#FF0000");
        label.setId(5L);

        when(labelRepository.findById(5L)).thenReturn(Optional.of(label));
        when(labelRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> bulkTaskService.bulkApplyLabels(
                new BulkTaskLabelRequest(Collections.singletonList(1L), Collections.singletonList(999L), BulkLabelAction.ADD, BulkExecutionMode.BEST_EFFORT)
        ));
        verify(taskService, never()).applyLabelsToTask(any(), any(), any());

        TaskResponse r1 = new TaskResponse(1L, 10L, "Task 1", null, TaskStatus.TODO, TaskPriority.MEDIUM, null, null, false);
        when(taskService.applyLabelsToTask(1L, Collections.singletonList(5L), BulkLabelAction.ADD)).thenReturn(r1);
        when(taskService.applyLabelsToTask(2L, Collections.singletonList(5L), BulkLabelAction.ADD))
                .thenThrow(new IllegalArgumentException("Label must belong to the same project as the task"));

        BulkOperationResponse response = bulkTaskService.bulkApplyLabels(
                new BulkTaskLabelRequest(Arrays.asList(1L, 2L), Arrays.asList(5L, 5L), null, BulkExecutionMode.BEST_EFFORT)
        );

        assertEquals(BulkOperationType.LABEL_APPLICATION, response.getOperationType());
        assertEquals(1, response.getSucceededCount());
        assertEquals(1, response.getFailedCount());
        assertEquals(400, response.getResults().get(1).getHttpStatus());
        verify(labelRepository, atLeastOnce()).findById(5L);
    }

    @Test
    void bulkValidation_whenEmptyDuplicateNullOrOversizedTaskIds_shouldThrowIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> bulkTaskService.bulkUpdateStatus(
                new BulkTaskStatusUpdateRequest(Collections.emptyList(), TaskStatus.TODO, null, BulkExecutionMode.TRANSACTIONAL)
        ));
        assertThrows(IllegalArgumentException.class, () -> bulkTaskService.bulkUpdateStatus(
                new BulkTaskStatusUpdateRequest(Arrays.asList(1L, null), TaskStatus.TODO, null, BulkExecutionMode.TRANSACTIONAL)
        ));
        assertThrows(IllegalArgumentException.class, () -> bulkTaskService.bulkAssignTasks(
                new BulkTaskAssignRequest(Arrays.asList(1L, 1L), "a@b.com", BulkExecutionMode.BEST_EFFORT)
        ));

        List<Long> oversized = new ArrayList<>();
        for (long i = 1; i <= BulkTaskService.MAX_BULK_BATCH_SIZE + 1; i++) {
            oversized.add(i);
        }
        assertThrows(IllegalArgumentException.class, () -> bulkTaskService.bulkAssignTasks(
                new BulkTaskAssignRequest(oversized, "a@b.com", BulkExecutionMode.BEST_EFFORT)
        ));

        assertThrows(IllegalArgumentException.class, () -> bulkTaskService.bulkApplyLabels(
                new BulkTaskLabelRequest(Collections.singletonList(1L), Arrays.asList(1L, null), BulkLabelAction.ADD, BulkExecutionMode.BEST_EFFORT)
        ));
        assertThrows(IllegalArgumentException.class, () -> bulkTaskService.bulkUpdateStatus(
                new BulkTaskStatusUpdateRequest(Collections.singletonList(1L), null, null, BulkExecutionMode.TRANSACTIONAL)
        ));
        assertThrows(IllegalArgumentException.class, () -> bulkTaskService.bulkAssignTasks(
                new BulkTaskAssignRequest(Collections.singletonList(1L), "  ", BulkExecutionMode.TRANSACTIONAL)
        ));
    }

    @Test
    void bulkUpdateStatus_whenWorkflowInvalidWithoutTxManager_shouldStillBuildReport() {
        BulkTaskService noTxService = new BulkTaskService(taskService, labelRepository);
        when(taskService.updateTaskStatus(1L, TaskStatus.DONE, null))
                .thenThrow(new InvalidWorkflowTransitionException("Transition from BACKLOG to DONE is not allowed"));

        BulkOperationResponse response = noTxService.bulkUpdateStatus(
                new BulkTaskStatusUpdateRequest(Collections.singletonList(1L), TaskStatus.DONE, null, BulkExecutionMode.TRANSACTIONAL)
        );

        assertTrue(response.isRolledBack());
        assertEquals(1, response.getFailedCount());
        assertEquals(400, response.getResults().get(0).getHttpStatus());
    }
}
