package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskPriority;

public class PriorityLeadTimeResponse {

    private TaskPriority priority;
    private int completedTaskCount;
    private double averageLeadTimeHours;
    private double averageCycleTimeHours;

    public PriorityLeadTimeResponse() {
    }

    public PriorityLeadTimeResponse(
            TaskPriority priority,
            int completedTaskCount,
            double averageLeadTimeHours,
            double averageCycleTimeHours) {
        this.priority = priority;
        this.completedTaskCount = completedTaskCount;
        this.averageLeadTimeHours = averageLeadTimeHours;
        this.averageCycleTimeHours = averageCycleTimeHours;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public void setPriority(TaskPriority priority) {
        this.priority = priority;
    }

    public int getCompletedTaskCount() {
        return completedTaskCount;
    }

    public void setCompletedTaskCount(int completedTaskCount) {
        this.completedTaskCount = completedTaskCount;
    }

    public double getAverageLeadTimeHours() {
        return averageLeadTimeHours;
    }

    public void setAverageLeadTimeHours(double averageLeadTimeHours) {
        this.averageLeadTimeHours = averageLeadTimeHours;
    }

    public double getAverageCycleTimeHours() {
        return averageCycleTimeHours;
    }

    public void setAverageCycleTimeHours(double averageCycleTimeHours) {
        this.averageCycleTimeHours = averageCycleTimeHours;
    }
}