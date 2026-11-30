package com.research.tasktracker.service;

import com.research.tasktracker.dto.BulkOperationResponse;
import com.research.tasktracker.dto.BulkTaskAssignRequest;
import com.research.tasktracker.dto.BulkTaskItemResult;
import com.research.tasktracker.dto.BulkTaskLabelRequest;
import com.research.tasktracker.dto.BulkTaskStatusUpdateRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.DuplicateResourceException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.BulkExecutionMode;
import com.research.tasktracker.model.BulkItemStatus;
import com.research.tasktracker.model.BulkLabelAction;
import com.research.tasktracker.model.BulkOperationType;
import com.research.tasktracker.repository.LabelRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class BulkTaskService {

    public static final int MAX_BULK_BATCH_SIZE = 100;

    private final TaskService taskService;
    private final LabelRepository labelRepository;
    private final PlatformTransactionManager transactionManager;

    public BulkTaskService(TaskService taskService, LabelRepository labelRepository) {
        this(taskService, labelRepository, null);
    }

    @Autowired
    public BulkTaskService(
            TaskService taskService,
            LabelRepository labelRepository,
            PlatformTransactionManager transactionManager) {
        this.taskService = taskService;
        this.labelRepository = labelRepository;
        this.transactionManager = transactionManager;
    }

    public BulkOperationResponse bulkUpdateStatus(BulkTaskStatusUpdateRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Bulk status update request is required");
        }
        validateTaskIds(request.getTaskIds());
        if (request.getStatus() == null) {
            throw new IllegalArgumentException("Target status is required");
        }
        BulkExecutionMode mode = resolveMode(request.getMode());
        List<Long> taskIds = new ArrayList<>(request.getTaskIds());

        return executeBulk(BulkOperationType.STATUS_UPDATE, mode, taskIds, taskId -> {
            TaskResponse updated = taskService.updateTaskStatus(
                    taskId,
                    request.getStatus(),
                    request.getResolutionComment()
            );
            return BulkTaskItemResult.succeeded(
                    taskId,
                    "Task status updated to " + updated.getStatus(),
                    updated
            );
        });
    }

    public BulkOperationResponse bulkAssignTasks(BulkTaskAssignRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Bulk assignment request is required");
        }
        validateTaskIds(request.getTaskIds());
        if (request.getAssigneeEmail() == null || request.getAssigneeEmail().trim().isEmpty()) {
            throw new IllegalArgumentException("Assignee email is required");
        }
        BulkExecutionMode mode = resolveMode(request.getMode());
        List<Long> taskIds = new ArrayList<>(request.getTaskIds());
        String normalizedAssignee = request.getAssigneeEmail().trim();

        return executeBulk(BulkOperationType.REASSIGNMENT, mode, taskIds, taskId -> {
            TaskResponse updated = taskService.assignTask(taskId, normalizedAssignee);
            return BulkTaskItemResult.succeeded(
                    taskId,
                    "Task assigned to " + updated.getAssigneeEmail(),
                    updated
            );
        });
    }

    public BulkOperationResponse bulkApplyLabels(BulkTaskLabelRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Bulk label request is required");
        }
        validateTaskIds(request.getTaskIds());
        List<Long> normalizedLabelIds = validateAndNormalizeLabelIds(request.getLabelIds());
        if (labelRepository != null) {
            for (Long labelId : normalizedLabelIds) {
                labelRepository.findById(labelId)
                        .orElseThrow(() -> new ResourceNotFoundException("Label not found with id: " + labelId));
            }
        }
        BulkLabelAction action = request.getAction() != null ? request.getAction() : BulkLabelAction.ADD;
        BulkExecutionMode mode = resolveMode(request.getMode());
        List<Long> taskIds = new ArrayList<>(request.getTaskIds());

        return executeBulk(BulkOperationType.LABEL_APPLICATION, mode, taskIds, taskId -> {
            TaskResponse updated = taskService.applyLabelsToTask(taskId, normalizedLabelIds, action);
            return BulkTaskItemResult.succeeded(
                    taskId,
                    "Labels " + action.name() + " applied successfully",
                    updated
            );
        });
    }

    private BulkOperationResponse executeBulk(
            BulkOperationType operationType,
            BulkExecutionMode mode,
            List<Long> taskIds,
            TaskItemAction action) {
        if (mode == BulkExecutionMode.BEST_EFFORT) {
            return executeBestEffort(operationType, taskIds, action);
        }
        return executeTransactional(operationType, taskIds, action);
    }

    private BulkOperationResponse executeBestEffort(
            BulkOperationType operationType,
            List<Long> taskIds,
            TaskItemAction action) {
        List<BulkTaskItemResult> results = new ArrayList<>();
        for (Long taskId : taskIds) {
            BulkTaskItemResult itemResult;
            if (transactionManager != null) {
                TransactionTemplate newTx = new TransactionTemplate(transactionManager);
                newTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
                itemResult = newTx.execute(status -> {
                    try {
                        return action.execute(taskId);
                    } catch (RuntimeException ex) {
                        status.setRollbackOnly();
                        return mapExceptionToItemResult(taskId, ex);
                    }
                });
            } else {
                try {
                    itemResult = action.execute(taskId);
                } catch (RuntimeException ex) {
                    itemResult = mapExceptionToItemResult(taskId, ex);
                }
            }
            results.add(itemResult);
        }
        return buildResponse(operationType, BulkExecutionMode.BEST_EFFORT, false, results);
    }

    private BulkOperationResponse executeTransactional(
            BulkOperationType operationType,
            List<Long> taskIds,
            TaskItemAction action) {
        if (transactionManager != null) {
            TransactionTemplate tx = new TransactionTemplate(transactionManager);
            tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
            return tx.execute(status -> {
                List<BulkTaskItemResult> results = new ArrayList<>();
                boolean anyFailed = false;
                for (Long taskId : taskIds) {
                    try {
                        results.add(action.execute(taskId));
                    } catch (RuntimeException ex) {
                        anyFailed = true;
                        results.add(mapExceptionToItemResult(taskId, ex));
                    }
                }
                if (anyFailed) {
                    status.setRollbackOnly();
                    return buildResponse(operationType, BulkExecutionMode.TRANSACTIONAL, true, markSuccessesAsRolledBack(results));
                }
                return buildResponse(operationType, BulkExecutionMode.TRANSACTIONAL, false, results);
            });
        }

        List<BulkTaskItemResult> results = new ArrayList<>();
        boolean anyFailed = false;
        for (Long taskId : taskIds) {
            try {
                results.add(action.execute(taskId));
            } catch (RuntimeException ex) {
                anyFailed = true;
                results.add(mapExceptionToItemResult(taskId, ex));
            }
        }
        if (anyFailed) {
            return buildResponse(operationType, BulkExecutionMode.TRANSACTIONAL, true, markSuccessesAsRolledBack(results));
        }
        return buildResponse(operationType, BulkExecutionMode.TRANSACTIONAL, false, results);
    }

    private List<BulkTaskItemResult> markSuccessesAsRolledBack(List<BulkTaskItemResult> results) {
        List<BulkTaskItemResult> updated = new ArrayList<>(results.size());
        for (BulkTaskItemResult item : results) {
            if (item.getItemStatus() == BulkItemStatus.SUCCEEDED) {
                updated.add(BulkTaskItemResult.rolledBack(item.getTaskId()));
            } else {
                updated.add(item);
            }
        }
        return updated;
    }

    private BulkOperationResponse buildResponse(
            BulkOperationType operationType,
            BulkExecutionMode mode,
            boolean rolledBack,
            List<BulkTaskItemResult> results) {
        int succeeded = 0;
        int failed = 0;
        int rolledBackCount = 0;
        for (BulkTaskItemResult item : results) {
            if (item.getItemStatus() == BulkItemStatus.SUCCEEDED) {
                succeeded++;
            } else if (item.getItemStatus() == BulkItemStatus.FAILED) {
                failed++;
            } else if (item.getItemStatus() == BulkItemStatus.ROLLED_BACK) {
                rolledBackCount++;
            }
        }
        return new BulkOperationResponse(
                operationType,
                mode,
                rolledBack,
                results.size(),
                succeeded,
                failed,
                rolledBackCount,
                LocalDateTime.now(),
                results
        );
    }

    private BulkTaskItemResult mapExceptionToItemResult(Long taskId, RuntimeException ex) {
        int httpStatus;
        if (ex instanceof ResourceNotFoundException) {
            httpStatus = 404;
        } else if (ex instanceof AccessDeniedException) {
            httpStatus = 403;
        } else if (ex instanceof DuplicateResourceException) {
            httpStatus = 409;
        } else if (ex instanceof IllegalArgumentException) {
            httpStatus = 400;
        } else {
            httpStatus = 500;
        }
        String message = (ex.getMessage() != null && !ex.getMessage().trim().isEmpty())
                ? ex.getMessage()
                : ex.getClass().getSimpleName();
        return BulkTaskItemResult.failed(taskId, httpStatus, ex.getClass().getSimpleName(), message);
    }

    private BulkExecutionMode resolveMode(BulkExecutionMode mode) {
        return mode != null ? mode : BulkExecutionMode.TRANSACTIONAL;
    }

    private void validateTaskIds(List<Long> taskIds) {
        if (taskIds == null || taskIds.isEmpty()) {
            throw new IllegalArgumentException("Task IDs list is required");
        }
        if (taskIds.size() > MAX_BULK_BATCH_SIZE) {
            throw new IllegalArgumentException("Bulk operation cannot exceed " + MAX_BULK_BATCH_SIZE + " tasks");
        }
        Set<Long> seen = new HashSet<>();
        for (Long taskId : taskIds) {
            if (taskId == null) {
                throw new IllegalArgumentException("Task IDs must not contain null");
            }
            if (!seen.add(taskId)) {
                throw new IllegalArgumentException("Task IDs must not contain duplicate IDs: " + taskId);
            }
        }
    }

    private List<Long> validateAndNormalizeLabelIds(List<Long> labelIds) {
        if (labelIds == null || labelIds.isEmpty()) {
            throw new IllegalArgumentException("Label IDs list is required");
        }
        List<Long> normalized = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (Long labelId : labelIds) {
            if (labelId == null) {
                throw new IllegalArgumentException("Label IDs must not contain null");
            }
            if (seen.add(labelId)) {
                normalized.add(labelId);
            }
        }
        return normalized;
    }

    @FunctionalInterface
    private interface TaskItemAction {
        BulkTaskItemResult execute(Long taskId);
    }
}
