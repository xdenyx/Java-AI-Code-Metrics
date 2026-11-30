package com.research.tasktracker.dto;

public class BulkItemResult {

    private Long taskId;
    private boolean success;
    private String errorCode;
    private String errorMessage;

    public BulkItemResult() {
    }

    public BulkItemResult(Long taskId, boolean success, String errorCode, String errorMessage) {
        this.taskId = taskId;
        this.success = success;
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
    }

    public static BulkItemResult success(Long taskId) {
        return new BulkItemResult(taskId, true, null, null);
    }

    public static BulkItemResult failure(Long taskId, String errorCode, String errorMessage) {
        return new BulkItemResult(taskId, false, errorCode, errorMessage);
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

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public void setErrorCode(String errorCode) {
        this.errorCode = errorCode;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }
}
