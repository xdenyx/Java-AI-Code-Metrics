package com.research.tasktracker.dto;

import com.research.tasktracker.model.BulkItemStatus;

public class BulkTaskItemResult {

    private Long taskId;
    private BulkItemStatus itemStatus;
    private boolean success;
    private Integer httpStatus;
    private String errorType;
    private String message;
    private TaskResponse task;

    public BulkTaskItemResult() {
    }

    public BulkTaskItemResult(
            Long taskId,
            BulkItemStatus itemStatus,
            boolean success,
            Integer httpStatus,
            String errorType,
            String message,
            TaskResponse task) {
        this.taskId = taskId;
        this.itemStatus = itemStatus;
        this.success = success;
        this.httpStatus = httpStatus;
        this.errorType = errorType;
        this.message = message;
        this.task = task;
    }

    public static BulkTaskItemResult succeeded(Long taskId, String message, TaskResponse task) {
        return new BulkTaskItemResult(taskId, BulkItemStatus.SUCCEEDED, true, 200, null, message, task);
    }

    public static BulkTaskItemResult failed(Long taskId, int httpStatus, String errorType, String message) {
        return new BulkTaskItemResult(taskId, BulkItemStatus.FAILED, false, httpStatus, errorType, message, null);
    }

    public static BulkTaskItemResult rolledBack(Long taskId) {
        return new BulkTaskItemResult(
                taskId,
                BulkItemStatus.ROLLED_BACK,
                false,
                400,
                "RolledBack",
                "Operation rolled back due to failure in transactional bulk batch",
                null
        );
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public BulkItemStatus getItemStatus() {
        return itemStatus;
    }

    public void setItemStatus(BulkItemStatus itemStatus) {
        this.itemStatus = itemStatus;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public Integer getHttpStatus() {
        return httpStatus;
    }

    public void setHttpStatus(Integer httpStatus) {
        this.httpStatus = httpStatus;
    }

    public String getErrorType() {
        return errorType;
    }

    public void setErrorType(String errorType) {
        this.errorType = errorType;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public TaskResponse getTask() {
        return task;
    }

    public void setTask(TaskResponse task) {
        this.task = task;
    }
}
