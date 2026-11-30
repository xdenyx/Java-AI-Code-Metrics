package com.research.tasktracker.dto;

public class LabelUsageStatsResponse {

    private Long labelId;
    private String name;
    private String color;
    private int taskCount;
    private int todoCount;
    private int inProgressCount;
    private int doneCount;
    private int overdueCount;
    private double usagePercentage;

    public LabelUsageStatsResponse() {
    }

    public LabelUsageStatsResponse(
            Long labelId,
            String name,
            String color,
            int taskCount,
            int todoCount,
            int inProgressCount,
            int doneCount,
            int overdueCount,
            double usagePercentage) {
        this.labelId = labelId;
        this.name = name;
        this.color = color;
        this.taskCount = taskCount;
        this.todoCount = todoCount;
        this.inProgressCount = inProgressCount;
        this.doneCount = doneCount;
        this.overdueCount = overdueCount;
        this.usagePercentage = usagePercentage;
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

    public int getTaskCount() {
        return taskCount;
    }

    public void setTaskCount(int taskCount) {
        this.taskCount = taskCount;
    }

    public int getTodoCount() {
        return todoCount;
    }

    public void setTodoCount(int todoCount) {
        this.todoCount = todoCount;
    }

    public int getInProgressCount() {
        return inProgressCount;
    }

    public void setInProgressCount(int inProgressCount) {
        this.inProgressCount = inProgressCount;
    }

    public int getDoneCount() {
        return doneCount;
    }

    public void setDoneCount(int doneCount) {
        this.doneCount = doneCount;
    }

    public int getOverdueCount() {
        return overdueCount;
    }

    public void setOverdueCount(int overdueCount) {
        this.overdueCount = overdueCount;
    }

    public double getUsagePercentage() {
        return usagePercentage;
    }

    public void setUsagePercentage(double usagePercentage) {
        this.usagePercentage = usagePercentage;
    }
}
