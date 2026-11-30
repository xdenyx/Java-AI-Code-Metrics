package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskPriority;
import java.util.ArrayList;
import java.util.List;

public class LeadTimeAnalyticsResponse {

    private Long projectId;
    private String projectName;
    private Long sprintId;
    private TaskPriority priorityFilter;
    private int totalTasks;
    private int completedTaskCount;
    private double averageLeadTimeHours;
    private double averageLeadTimeDays;
    private double minLeadTimeHours;
    private double maxLeadTimeHours;
    private double averageCycleTimeHours;
    private List<PriorityLeadTimeResponse> byPriority = new ArrayList<>();

    public LeadTimeAnalyticsResponse() {
    }

    public LeadTimeAnalyticsResponse(
            Long projectId,
            String projectName,
            Long sprintId,
            TaskPriority priorityFilter,
            int totalTasks,
            int completedTaskCount,
            double averageLeadTimeHours,
            double averageLeadTimeDays,
            double minLeadTimeHours,
            double maxLeadTimeHours,
            double averageCycleTimeHours,
            List<PriorityLeadTimeResponse> byPriority) {
        this.projectId = projectId;
        this.projectName = projectName;
        this.sprintId = sprintId;
        this.priorityFilter = priorityFilter;
        this.totalTasks = totalTasks;
        this.completedTaskCount = completedTaskCount;
        this.averageLeadTimeHours = averageLeadTimeHours;
        this.averageLeadTimeDays = averageLeadTimeDays;
        this.minLeadTimeHours = minLeadTimeHours;
        this.maxLeadTimeHours = maxLeadTimeHours;
        this.averageCycleTimeHours = averageCycleTimeHours;
        this.byPriority = byPriority != null ? new ArrayList<>(byPriority) : new ArrayList<>();
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public String getProjectName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
    }

    public Long getSprintId() {
        return sprintId;
    }

    public void setSprintId(Long sprintId) {
        this.sprintId = sprintId;
    }

    public TaskPriority getPriorityFilter() {
        return priorityFilter;
    }

    public void setPriorityFilter(TaskPriority priorityFilter) {
        this.priorityFilter = priorityFilter;
    }

    public int getTotalTasks() {
        return totalTasks;
    }

    public void setTotalTasks(int totalTasks) {
        this.totalTasks = totalTasks;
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

    public double getAverageLeadTimeDays() {
        return averageLeadTimeDays;
    }

    public void setAverageLeadTimeDays(double averageLeadTimeDays) {
        this.averageLeadTimeDays = averageLeadTimeDays;
    }

    public double getMinLeadTimeHours() {
        return minLeadTimeHours;
    }

    public void setMinLeadTimeHours(double minLeadTimeHours) {
        this.minLeadTimeHours = minLeadTimeHours;
    }

    public double getMaxLeadTimeHours() {
        return maxLeadTimeHours;
    }

    public void setMaxLeadTimeHours(double maxLeadTimeHours) {
        this.maxLeadTimeHours = maxLeadTimeHours;
    }

    public double getAverageCycleTimeHours() {
        return averageCycleTimeHours;
    }

    public void setAverageCycleTimeHours(double averageCycleTimeHours) {
        this.averageCycleTimeHours = averageCycleTimeHours;
    }

    public List<PriorityLeadTimeResponse> getByPriority() {
        return byPriority;
    }

    public void setByPriority(List<PriorityLeadTimeResponse> byPriority) {
        this.byPriority = byPriority != null ? new ArrayList<>(byPriority) : new ArrayList<>();
    }
}