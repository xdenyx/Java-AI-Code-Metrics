package com.research.tasktracker.dto;

public class BulkItemResult {

    private Long taskId;
    private boolean success;
    private String error;

    public BulkItemResult() {
    }

    public BulkItemResult(Long taskId, boolean success, String error) {
        this.taskId = taskId;
        this.success = success;
        this.error = error;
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

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }
}
