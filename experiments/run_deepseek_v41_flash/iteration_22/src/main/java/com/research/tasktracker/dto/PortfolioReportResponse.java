package com.research.tasktracker.dto;

import java.util.ArrayList;
import java.util.List;

public class PortfolioReportResponse {

    private int totalProjects;
    private int totalTasks;
    private int completedTasks;
    private int openTasks;
    private int overdueTasks;
    private double estimatedHours;
    private double loggedHours;
    private List<PortfolioEntryResponse> projects = new ArrayList<>();

    public PortfolioReportResponse() {
    }

    public int getTotalProjects() {
        return totalProjects;
    }

    public void setTotalProjects(int totalProjects) {
        this.totalProjects = totalProjects;
    }

    public int getTotalTasks() {
        return totalTasks;
    }

    public void setTotalTasks(int totalTasks) {
        this.totalTasks = totalTasks;
    }

    public int getCompletedTasks() {
        return completedTasks;
    }

    public void setCompletedTasks(int completedTasks) {
        this.completedTasks = completedTasks;
    }

    public int getOpenTasks() {
        return openTasks;
    }

    public void setOpenTasks(int openTasks) {
        this.openTasks = openTasks;
    }

    public int getOverdueTasks() {
        return overdueTasks;
    }

    public void setOverdueTasks(int overdueTasks) {
        this.overdueTasks = overdueTasks;
    }

    public double getEstimatedHours() {
        return estimatedHours;
    }

    public void setEstimatedHours(double estimatedHours) {
        this.estimatedHours = estimatedHours;
    }

    public double getLoggedHours() {
        return loggedHours;
    }

    public void setLoggedHours(double loggedHours) {
        this.loggedHours = loggedHours;
    }

    public List<PortfolioEntryResponse> getProjects() {
        return projects;
    }

    public void setProjects(List<PortfolioEntryResponse> projects) {
        this.projects = projects == null ? new ArrayList<>() : projects;
    }
}
