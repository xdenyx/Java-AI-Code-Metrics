package com.research.tasktracker.service;

import com.research.tasktracker.dto.AssigneeRequest;
import com.research.tasktracker.dto.StatusTransitionRequest;
import com.research.tasktracker.model.TaskStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class BulkTransactionalProcessor {

    private final TaskService taskService;
    private final LabelService labelService;

    public BulkTransactionalProcessor(TaskService taskService, LabelService labelService) {
        this.taskService = taskService;
        this.labelService = labelService;
    }

    @Transactional(rollbackFor = Exception.class)
    public void applyStatusUpdates(List<Long> taskIds, TaskStatus status, String resolutionComment) {
        if (taskIds == null) {
            return;
        }
        for (Long taskId : taskIds) {
            StatusTransitionRequest request = new StatusTransitionRequest(status, resolutionComment);
            taskService.transitionStatus(taskId, request);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void applyReassignments(List<Long> taskIds, String assigneeEmail) {
        if (taskIds == null) {
            return;
        }
        for (Long taskId : taskIds) {
            taskService.assignTask(taskId, new AssigneeRequest(assigneeEmail));
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void applyLabels(List<Long> taskIds, Long labelId) {
        if (taskIds == null) {
            return;
        }
        for (Long taskId : taskIds) {
            labelService.addLabelToTask(taskId, labelId);
        }
    }
}
