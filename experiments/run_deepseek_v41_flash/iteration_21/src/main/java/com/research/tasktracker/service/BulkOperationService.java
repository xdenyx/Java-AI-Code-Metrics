package com.research.tasktracker.service;

import com.research.tasktracker.dto.AssigneeRequest;
import com.research.tasktracker.dto.BulkItemResult;
import com.research.tasktracker.dto.BulkLabelRequest;
import com.research.tasktracker.dto.BulkOperationResponse;
import com.research.tasktracker.dto.BulkReassignRequest;
import com.research.tasktracker.dto.BulkStatusUpdateRequest;
import com.research.tasktracker.dto.StatusTransitionRequest;
import com.research.tasktracker.exception.ForbiddenOperationException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.BulkMode;
import com.research.tasktracker.model.TaskStatus;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Consumer;

@Service
public class BulkOperationService {

    public static final String ERROR_NOT_FOUND = "NOT_FOUND";
    public static final String ERROR_FORBIDDEN = "FORBIDDEN";
    public static final String ERROR_VALIDATION = "VALIDATION_ERROR";
    public static final String ERROR_UNEXPECTED = "ERROR";

    private final TaskService taskService;
    private final LabelService labelService;
    private final BulkTransactionalProcessor transactionalProcessor;

    public BulkOperationService(TaskService taskService,
                                LabelService labelService,
                                BulkTransactionalProcessor transactionalProcessor) {
        this.taskService = taskService;
        this.labelService = labelService;
        this.transactionalProcessor = transactionalProcessor;
    }

    public BulkOperationResponse bulkStatusUpdate(BulkStatusUpdateRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Bulk status update request must not be null");
        }
        if (request.getStatus() == null) {
            throw new IllegalArgumentException("Target status must not be null");
        }
        List<Long> taskIds = normalizeTaskIds(request.getTaskIds());
        BulkMode mode = resolveMode(request.getMode());
        TaskStatus status = request.getStatus();
        String resolutionComment = request.getResolutionComment();

        if (mode == BulkMode.TRANSACTIONAL) {
            transactionalProcessor.applyStatusUpdates(taskIds, status, resolutionComment);
            return successResponse(mode, taskIds);
        }

        return executeBestEffort(mode, taskIds, taskId ->
                taskService.transitionStatus(taskId, new StatusTransitionRequest(status, resolutionComment)));
    }

    public BulkOperationResponse bulkReassign(BulkReassignRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Bulk reassignment request must not be null");
        }
        String assigneeEmail = request.getAssigneeEmail();
        if (assigneeEmail == null || assigneeEmail.trim().isEmpty()) {
            throw new IllegalArgumentException("Assignee email must not be blank");
        }
        List<Long> taskIds = normalizeTaskIds(request.getTaskIds());
        BulkMode mode = resolveMode(request.getMode());

        if (mode == BulkMode.TRANSACTIONAL) {
            transactionalProcessor.applyReassignments(taskIds, assigneeEmail);
            return successResponse(mode, taskIds);
        }

        return executeBestEffort(mode, taskIds, taskId ->
                taskService.assignTask(taskId, new AssigneeRequest(assigneeEmail)));
    }

    public BulkOperationResponse bulkApplyLabel(BulkLabelRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Bulk label request must not be null");
        }
        Long labelId = request.getLabelId();
        if (labelId == null) {
            throw new IllegalArgumentException("Label id must not be null");
        }
        List<Long> taskIds = normalizeTaskIds(request.getTaskIds());
        BulkMode mode = resolveMode(request.getMode());

        if (mode == BulkMode.TRANSACTIONAL) {
            transactionalProcessor.applyLabels(taskIds, labelId);
            return successResponse(mode, taskIds);
        }

        return executeBestEffort(mode, taskIds, taskId -> labelService.addLabelToTask(taskId, labelId));
    }

    private List<Long> normalizeTaskIds(List<Long> taskIds) {
        if (taskIds == null || taskIds.isEmpty()) {
            throw new IllegalArgumentException("taskIds must not be empty");
        }
        LinkedHashSet<Long> unique = new LinkedHashSet<>();
        for (Long taskId : taskIds) {
            if (taskId == null) {
                throw new IllegalArgumentException("taskIds must not contain null entries");
            }
            unique.add(taskId);
        }
        return new ArrayList<>(unique);
    }

    private BulkMode resolveMode(BulkMode mode) {
        return mode == null ? BulkMode.BEST_EFFORT : mode;
    }

    private BulkOperationResponse successResponse(BulkMode mode, List<Long> taskIds) {
        List<BulkItemResult> results = new ArrayList<>();
        for (Long taskId : taskIds) {
            results.add(BulkItemResult.success(taskId));
        }
        return buildResponse(mode, taskIds.size(), taskIds.size(), results);
    }

    private BulkOperationResponse executeBestEffort(BulkMode mode, List<Long> taskIds, Consumer<Long> action) {
        List<BulkItemResult> results = new ArrayList<>();
        int successCount = 0;
        for (Long taskId : taskIds) {
            try {
                action.accept(taskId);
                results.add(BulkItemResult.success(taskId));
                successCount++;
            } catch (RuntimeException ex) {
                results.add(BulkItemResult.failure(taskId, errorCodeFor(ex), ex.getMessage()));
            }
        }
        return buildResponse(mode, taskIds.size(), successCount, results);
    }

    private BulkOperationResponse buildResponse(BulkMode mode, int totalItems, int successCount, List<BulkItemResult> results) {
        BulkOperationResponse response = new BulkOperationResponse();
        response.setMode(mode);
        response.setTotalItems(totalItems);
        response.setSuccessCount(successCount);
        response.setFailureCount(totalItems - successCount);
        response.setResults(results);
        return response;
    }

    private String errorCodeFor(RuntimeException ex) {
        if (ex instanceof ResourceNotFoundException) {
            return ERROR_NOT_FOUND;
        }
        if (ex instanceof ForbiddenOperationException) {
            return ERROR_FORBIDDEN;
        }
        if (ex instanceof IllegalArgumentException) {
            return ERROR_VALIDATION;
        }
        return ERROR_UNEXPECTED;
    }
}
