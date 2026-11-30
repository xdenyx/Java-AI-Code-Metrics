package com.research.tasktracker.dto;

public class BulkItemResult {

    private Long taskId;
    private boolean success;
    private String status;
    private int statusCode;
    private String message;
    private String errorMessage;
    private TaskResponse task;

    public BulkItemResult() {
    }

    public BulkItemResult(Long taskId, boolean success, String status, int statusCode, String message, TaskResponse task) {
        this.taskId = taskId;
        this.success = success;
        this.status = status;
        this.statusCode = statusCode;
        this.message = message;
        this.errorMessage = success ? null : message;
        this.task = task;
    }

    public static BulkItemResult success(Long taskId, TaskResponse task) {
        return new BulkItemResult(taskId, true, "SUCCESS", 200, "Operation completed successfully", task);
    }

    public static BulkItemResult failure(Long taskId, int statusCode, String message) {
        return new BulkItemResult(taskId, false, "FAILED", statusCode, message, null);
    }

    public static BulkItemResult rolledBack(Long taskId, String message) {
        return new BulkItemResult(taskId, false, "ROLLED_BACK", 409, message, null);
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public boolean isSuccess() {
        return success;
    }

    public boolean getSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getStatusCode() {
        return statusCode;
    }

    public void setStatusCode(int statusCode) {
        this.statusCode = statusCode;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getErrorMessage() {
        return errorMessage != null ? errorMessage : (!success ? message : null);
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public TaskResponse getTask() {
        return task;
    }

    public void setTask(TaskResponse task) {
        this.task = task;
    }

    public TaskResponse getData() {
        return task;
    }

    public void setData(TaskResponse data) {
        this.task = data;
    }
}
