package com.research.tasktracker.dto;

public class BulkItemResultDto {

    private Long taskId;
    private boolean success;
    private String message;

    public BulkItemResultDto() {
    }

    public BulkItemResultDto(Long taskId, boolean success, String message) {
        this.taskId = taskId;
        this.success = success;
        this.message = message;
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

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
