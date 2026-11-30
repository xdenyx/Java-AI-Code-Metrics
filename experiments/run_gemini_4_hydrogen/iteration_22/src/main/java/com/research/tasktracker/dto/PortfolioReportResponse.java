package com.research.tasktracker.dto;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class PortfolioReportResponse {

    private LocalDate referenceDate;
    private boolean includeArchived;
    private int totalProjects;
    private int activeProjects;
    private int archivedProjects;
    private int totalTasks;
    private int completedTasks;
    private int activeTasks;
    private int overdueTasks;
    private int blockedTasks;
    private int slaBreachedTasks;
    private double overallCompletionRatePercentage;
    private double totalEstimatedHours;
    private double totalLoggedHours;
    private Map<String, Integer> tasksByStatus = new LinkedHashMap<>();
    private Map<String, Integer> tasksByPriority = new LinkedHashMap<>();
    private List<PortfolioProjectSummaryResponse> projects = new ArrayList<>();

    public PortfolioReportResponse() {
    }

    public PortfolioReportResponse(
            LocalDate referenceDate,
            boolean includeArchived,
            int totalProjects,
            int activeProjects,
            int archivedProjects,
            int totalTasks,
            int completedTasks,
            int activeTasks,
            int overdueTasks,
            int blockedTasks,
            int slaBreachedTasks,
            double overallCompletionRatePercentage,
            double totalEstimatedHours,
            double totalLoggedHours,
            Map<String, Integer> tasksByStatus,
            Map<String, Integer> tasksByPriority,
            List<PortfolioProjectSummaryResponse> projects) {
        this.referenceDate = referenceDate;
        this.includeArchived = includeArchived;
        this.totalProjects = totalProjects;
        this.activeProjects = activeProjects;
        this.archivedProjects = archivedProjects;
        this.totalTasks = totalTasks;
        this.completedTasks = completedTasks;
        this.activeTasks = activeTasks;
        this.overdueTasks = overdueTasks;
        this.blockedTasks = blockedTasks;
        this.slaBreachedTasks = slaBreachedTasks;
        this.overallCompletionRatePercentage = overallCompletionRatePercentage;
        this.totalEstimatedHours = totalEstimatedHours;
        this.totalLoggedHours = totalLoggedHours;
        this.tasksByStatus = tasksByStatus != null ? new LinkedHashMap<>(tasksByStatus) : new LinkedHashMap<>();
        this.tasksByPriority = tasksByPriority != null ? new LinkedHashMap<>(tasksByPriority) : new LinkedHashMap<>();
        this.projects = projects != null ? new ArrayList<>(projects) : new ArrayList<>();
    }

    public LocalDate getReferenceDate() {
        return referenceDate;
    }

    public void setReferenceDate(LocalDate referenceDate) {
        this.referenceDate = referenceDate;
    }

    public boolean isIncludeArchived() {
        return includeArchived;
    }

    public void setIncludeArchived(boolean includeArchived) {
        this.includeArchived = includeArchived;
    }

    public int getTotalProjects() {
        return totalProjects;
    }

    public void setTotalProjects(int totalProjects) {
        this.totalProjects = totalProjects;
    }

    public int getActiveProjects() {
        return activeProjects;
    }

    public void setActiveProjects(int activeProjects) {
        this.activeProjects = activeProjects;
    }

    public int getArchivedProjects() {
        return archivedProjects;
    }

    public void setArchivedProjects(int archivedProjects) {
        this.archivedProjects = archivedProjects;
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

    public int getActiveTasks() {
        return activeTasks;
    }

    public void setActiveTasks(int activeTasks) {
        this.activeTasks = activeTasks;
    }

    public int getOverdueTasks() {
        return overdueTasks;
    }

    public void setOverdueTasks(int overdueTasks) {
        this.overdueTasks = overdueTasks;
    }

    public int getBlockedTasks() {
        return blockedTasks;
    }

    public void setBlockedTasks(int blockedTasks) {
        this.blockedTasks = blockedTasks;
    }

    public int getSlaBreachedTasks() {
        return slaBreachedTasks;
    }

    public void setSlaBreachedTasks(int slaBreachedTasks) {
        this.slaBreachedTasks = slaBreachedTasks;
    }

    public double getOverallCompletionRatePercentage() {
        return overallCompletionRatePercentage;
    }

    public void setOverallCompletionRatePercentage(double overallCompletionRatePercentage) {
        this.overallCompletionRatePercentage = overallCompletionRatePercentage;
    }

    public double getTotalEstimatedHours() {
        return totalEstimatedHours;
    }

    public void setTotalEstimatedHours(double totalEstimatedHours) {
        this.totalEstimatedHours = totalEstimatedHours;
    }

    public double getTotalLoggedHours() {
        return totalLoggedHours;
    }

    public void setTotalLoggedHours(double totalLoggedHours) {
        this.totalLoggedHours = totalLoggedHours;
    }

    public Map<String, Integer> getTasksByStatus() {
        return tasksByStatus;
    }

    public void setTasksByStatus(Map<String, Integer> tasksByStatus) {
        this.tasksByStatus = tasksByStatus != null ? new LinkedHashMap<>(tasksByStatus) : new LinkedHashMap<>();
    }

    public Map<String, Integer> getTasksByPriority() {
        return tasksByPriority;
    }

    public void setTasksByPriority(Map<String, Integer> tasksByPriority) {
        this.tasksByPriority = tasksByPriority != null ? new LinkedHashMap<>(tasksByPriority) : new LinkedHashMap<>();
    }

    public List<PortfolioProjectSummaryResponse> getProjects() {
        return projects;
    }

    public void setProjects(List<PortfolioProjectSummaryResponse> projects) {
        this.projects = projects != null ? new ArrayList<>(projects) : new ArrayList<>();
    }
}
