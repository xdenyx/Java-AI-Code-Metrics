package com.research.tasktracker.dto;

public class LabelStatsDto {

    private Long labelId;
    private String labelName;
    private String hexColor;
    private long taskCount;

    public LabelStatsDto() {
    }

    public LabelStatsDto(Long labelId, String labelName, String hexColor, long taskCount) {
        this.labelId = labelId;
        this.labelName = labelName;
        this.hexColor = hexColor;
        this.taskCount = taskCount;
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

    public String getHexColor() {
        return hexColor;
    }

    public void setHexColor(String hexColor) {
        this.hexColor = hexColor;
    }

    public long getTaskCount() {
        return taskCount;
    }

    public void setTaskCount(long taskCount) {
        this.taskCount = taskCount;
    }
}
