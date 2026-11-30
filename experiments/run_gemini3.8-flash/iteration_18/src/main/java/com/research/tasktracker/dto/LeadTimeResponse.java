package com.research.tasktracker.dto;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class LeadTimeResponse {

    private Long projectId;
    private String projectName;
    private int completedTaskCount;
    private Double averageLeadTimeHours;
    private Double averageLeadTimeDays;
    private Double averageCycleTimeHours;
    private Double averageCycleTimeDays;
    private Map<String, Double> leadTimeByPriority = new LinkedHashMap<String, Double>();
    private List<TaskLeadTimeResponse> taskLeadTimes = new ArrayList<TaskLeadTimeResponse>();

    public LeadTimeResponse() {
    }

    public LeadTimeResponse(Long projectId, String projectName, int completedTaskCount, Double averageLeadTimeHours, Double averageLeadTimeDays, Double averageCycleTimeHours, Double averageCycleTimeDays, Map<String, Double> leadTimeByPriority, List<TaskLeadTimeResponse> taskLeadTimes) {
        this.projectId = projectId;
        this.projectName = projectName;
        this.completedTaskCount = completedTaskCount;
        this.averageLeadTimeHours = averageLeadTimeHours;
        this.averageLeadTimeDays = averageLeadTimeDays;
        this.averageCycleTimeHours = averageCycleTimeHours;
        this.averageCycleTimeDays = averageCycleTimeDays;
        if (leadTimeByPriority != null) {
            this.leadTimeByPriority = leadTimeByPriority;
        }
        if (taskLeadTimes != null) {
            this.taskLeadTimes = taskLeadTimes;
        }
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

    public int getCompletedTaskCount() {
        return completedTaskCount;
    }

    public void setCompletedTaskCount(int completedTaskCount) {
        this.completedTaskCount = completedTaskCount;
    }

    public Double getAverageLeadTimeHours() {
        return averageLeadTimeHours;
    }

    public void setAverageLeadTimeHours(Double averageLeadTimeHours) {
        this.averageLeadTimeHours = averageLeadTimeHours;
    }

    public Double getAverageLeadTimeDays() {
        return averageLeadTimeDays;
    }

    public void setAverageLeadTimeDays(Double averageLeadTimeDays) {
        this.averageLeadTimeDays = averageLeadTimeDays;
    }

    public Double getAverageCycleTimeHours() {
        return averageCycleTimeHours;
    }

    public void setAverageCycleTimeHours(Double averageCycleTimeHours) {
        this.averageCycleTimeHours = averageCycleTimeHours;
    }

    public Double getAverageCycleTimeDays() {
        return averageCycleTimeDays;
    }

    public void setAverageCycleTimeDays(Double averageCycleTimeDays) {
        this.averageCycleTimeDays = averageCycleTimeDays;
    }

    public Map<String, Double> getLeadTimeByPriority() {
        return leadTimeByPriority;
    }

    public void setLeadTimeByPriority(Map<String, Double> leadTimeByPriority) {
        this.leadTimeByPriority = leadTimeByPriority != null ? leadTimeByPriority : new LinkedHashMap<String, Double>();
    }

    public List<TaskLeadTimeResponse> getTaskLeadTimes() {
        return taskLeadTimes;
    }

    public void setTaskLeadTimes(List<TaskLeadTimeResponse> taskLeadTimes) {
        this.taskLeadTimes = taskLeadTimes != null ? taskLeadTimes : new ArrayList<TaskLeadTimeResponse>();
    }
}
