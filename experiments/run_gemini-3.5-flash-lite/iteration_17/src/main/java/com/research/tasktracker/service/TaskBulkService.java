package com.research.tasktracker.service;

import com.research.tasktracker.dto.BulkItemResultDto;
import com.research.tasktracker.dto.BulkOperationResponseDto;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class TaskBulkService {

    private final TaskService taskService;
    private final LabelService labelService;

    public TaskBulkService(TaskService taskService, LabelService labelService) {
        this.taskService = taskService;
        this.labelService = labelService;
    }

    @Transactional
    public BulkOperationResponseDto bulkStatusUpdate(List<Long> taskIds, TaskStatus targetStatus, String resolutionComment, boolean bestEffort) {
        List<BulkItemResultDto> results = new ArrayList<>();
        int successCount = 0;
        int failureCount = 0;

        for (Long taskId : taskIds) {
            try {
                taskService.transitionTask(taskId, targetStatus, resolutionComment);
                results.add(new BulkItemResultDto(taskId, true, "Successfully transitioned task to " + targetStatus));
                successCount++;
            } catch (Exception e) {
                if (!bestEffort) {
                    throw new RuntimeException("Bulk operation aborted on task " + taskId + ": " + e.getMessage(), e);
                }
                results.add(new BulkItemResultDto(taskId, false, e.getMessage()));
                failureCount++;
            }
        }

        return new BulkOperationResponseDto(taskIds.size(), successCount, failureCount, results);
    }

    @Transactional
    public BulkOperationResponseDto bulkAssign(List<Long> taskIds, String assigneeEmail, boolean bestEffort) {
        List<BulkItemResultDto> results = new ArrayList<>();
        int successCount = 0;
        int failureCount = 0;

        for (Long taskId : taskIds) {
            try {
                taskService.assignTask(taskId, assigneeEmail);
                results.add(new BulkItemResultDto(taskId, true, "Successfully assigned task to " + assigneeEmail));
                successCount++;
            } catch (Exception e) {
                if (!bestEffort) {
                    throw new RuntimeException("Bulk operation aborted on task " + taskId + ": " + e.getMessage(), e);
                }
                results.add(new BulkItemResultDto(taskId, false, e.getMessage()));
                failureCount++;
            }
        }

        return new BulkOperationResponseDto(taskIds.size(), successCount, failureCount, results);
    }

    @Transactional
    public BulkOperationResponseDto bulkAddLabel(List<Long> taskIds, Long labelId, boolean bestEffort) {
        List<BulkItemResultDto> results = new ArrayList<>();
        int successCount = 0;
        int failureCount = 0;

        for (Long taskId : taskIds) {
            try {
                labelService.addLabelToTask(taskId, labelId);
                results.add(new BulkItemResultDto(taskId, true, "Successfully added label to task"));
                successCount++;
            } catch (Exception e) {
                if (!bestEffort) {
                    throw new RuntimeException("Bulk operation aborted on task " + taskId + ": " + e.getMessage(), e);
                }
                results.add(new BulkItemResultDto(taskId, false, e.getMessage()));
                failureCount++;
            }
        }

        return new BulkOperationResponseDto(taskIds.size(), successCount, failureCount, results);
    }

    @Transactional
    public BulkOperationResponseDto bulkRemoveLabel(List<Long> taskIds, Long labelId, boolean bestEffort) {
        List<BulkItemResultDto> results = new ArrayList<>();
        int successCount = 0;
        int failureCount = 0;

        for (Long taskId : taskIds) {
            try {
                labelService.removeLabelFromTask(taskId, labelId);
                results.add(new BulkItemResultDto(taskId, true, "Successfully removed label from task"));
                successCount++;
            } catch (Exception e) {
                if (!bestEffort) {
                    throw new RuntimeException("Bulk operation aborted on task " + taskId + ": " + e.getMessage(), e);
                }
                results.add(new BulkItemResultDto(taskId, false, e.getMessage()));
                failureCount++;
            }
        }

        return new BulkOperationResponseDto(taskIds.size(), successCount, failureCount, results);
    }
}
