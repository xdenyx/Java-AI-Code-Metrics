package com.research.tasktracker.service;

import com.research.tasktracker.dto.BulkOperationResponseDto;
import com.research.tasktracker.model.TaskStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskBulkServiceTest {

    @Mock
    private TaskService taskService;

    @Mock
    private LabelService labelService;

    @InjectMocks
    private TaskBulkService taskBulkService;

    @Test
    void testBulkStatusUpdateTransactionalAbortOnFailure() {
        when(taskService.transitionTask(eq(1L), eq(TaskStatus.DONE), any()))
                .thenReturn(null);
        when(taskService.transitionTask(eq(2L), eq(TaskStatus.DONE), any()))
                .thenThrow(new IllegalStateException("Invalid transition"));

        assertThrows(RuntimeException.class, () -> {
            taskBulkService.bulkStatusUpdate(Arrays.asList(1L, 2L), TaskStatus.DONE, null, false);
        });
    }

    @Test
    void testBulkStatusUpdateBestEffortPartialSuccess() {
        when(taskService.transitionTask(eq(1L), eq(TaskStatus.TODO), any()))
                .thenReturn(null);
        when(taskService.transitionTask(eq(2L), eq(TaskStatus.TODO), any()))
                .thenThrow(new IllegalStateException("Invalid transition"));

        BulkOperationResponseDto response = taskBulkService.bulkStatusUpdate(
                Arrays.asList(1L, 2L),
                TaskStatus.TODO,
                null,
                true
        );

        assertNotNull(response);
        assertEquals(2, response.getTotalProcessed());
        assertEquals(1, response.getSuccessCount());
        assertEquals(1, response.getFailureCount());
        assertTrue(response.getResults().get(0).isSuccess());
        assertFalse(response.getResults().get(1).isSuccess());
    }

    @Test
    void testBulkAssignSuccess() {
        when(taskService.assignTask(anyLong(), eq("member@research.com")))
                .thenReturn(null);

        BulkOperationResponseDto response = taskBulkService.bulkAssign(
                Arrays.asList(10L, 11L),
                "member@research.com",
                false
        );

        assertNotNull(response);
        assertEquals(2, response.getTotalProcessed());
        assertEquals(2, response.getSuccessCount());
        assertEquals(0, response.getFailureCount());
    }
}
