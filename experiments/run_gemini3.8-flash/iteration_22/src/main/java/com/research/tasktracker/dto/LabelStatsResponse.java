package com.research.tasktracker.dto;

public class LabelStatsResponse {

    private Long labelId;
    private String labelName;
    private String color;
    private int taskCount;
    private int completedTaskCount;
    private int openTaskCount;

    public LabelStatsResponse() {
    }

    public LabelStatsResponse(Long labelId, String labelName, String color, int taskCount, int completedTaskCount, int openTaskCount) {
        this.labelId = labelId;
        this.labelName = labelName;
        this.color = color;
        this.taskCount = taskCount;
        this.completedTaskCount = completedTaskCount;
        this.openTaskCount = openTaskCount;
    }

    public Long getId() {
        return labelId;
    }

    public void setId(Long id) {
        this.labelId = id;
    }

    public Long getLabelId() {
        return labelId;
    }

    public void setLabelId(Long labelId) {
        this.labelId = labelId;
    }

    public String getName() {
        return labelName;
    }

    public void setName(String name) {
        this.labelName = name;
    }

    public String getLabelName() {
        return labelName;
    }

    public void setLabelName(String labelName) {
        this.labelName = labelName;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public int getTaskCount() {
        return taskCount;
    }

    public void setTaskCount(int taskCount) {
        this.taskCount = taskCount;
    }

    public int getCompletedTaskCount() {
        return completedTaskCount;
    }

    public void setCompletedTaskCount(int completedTaskCount) {
        this.completedTaskCount = completedTaskCount;
    }

    public int getOpenTaskCount() {
        return openTaskCount;
    }

    public void setOpenTaskCount(int openTaskCount) {
        this.openTaskCount = openTaskCount;
    }
}
