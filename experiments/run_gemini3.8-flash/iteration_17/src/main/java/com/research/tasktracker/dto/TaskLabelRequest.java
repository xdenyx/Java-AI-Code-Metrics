package com.research.tasktracker.dto;

public class TaskLabelRequest {

    private Long labelId;
    private String labelName;

    public TaskLabelRequest() {
    }

    public TaskLabelRequest(Long labelId) {
        this.labelId = labelId;
    }

    public TaskLabelRequest(Long labelId, String labelName) {
        this.labelId = labelId;
        this.labelName = labelName;
    }

    public Long getLabelId() {
        return labelId;
    }

    public void setLabelId(Long labelId) {
        this.labelId = labelId;
    }

    public String getLabelName() {
        return labelName;
    }

    public void setLabelName(String labelName) {
        this.labelName = labelName;
    }
}
