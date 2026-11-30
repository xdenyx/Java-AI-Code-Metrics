package com.research.tasktracker.dto;

public class LabelStatsResponse {

    private Long labelId;
    private String name;
    private String color;
    private long taskCount;
    private long openTaskCount;

    public LabelStatsResponse() {
    }

    public Long getLabelId() {
        return labelId;
    }

    public void setLabelId(Long labelId) {
        this.labelId = labelId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public long getTaskCount() {
        return taskCount;
    }

    public void setTaskCount(long taskCount) {
        this.taskCount = taskCount;
    }

    public long getOpenTaskCount() {
        return openTaskCount;
    }

    public void setOpenTaskCount(long openTaskCount) {
        this.openTaskCount = openTaskCount;
    }
}
