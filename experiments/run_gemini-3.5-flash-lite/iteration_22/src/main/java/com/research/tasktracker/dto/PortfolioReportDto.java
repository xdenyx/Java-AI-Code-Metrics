package com.research.tasktracker.dto;

import java.util.List;

public class PortfolioReportDto {

    private int totalProjects;
    private int activeProjects;
    private long totalTasks;
    private long completedTasks;
    private double totalEstimatedHours;
    private double totalLoggedHours;
    private List<ProjectSummaryDto> projects;

    public PortfolioReportDto() {
    }

    public PortfolioReportDto(int totalProjects, int activeProjects, long totalTasks, long completedTasks,
                              double totalEstimatedHours, double totalLoggedHours, List<ProjectSummaryDto> projects) {
        this.totalProjects = totalProjects;
        this.activeProjects = activeProjects;
        this.totalTasks = totalTasks;
        this.completedTasks = completedTasks;
        this.totalEstimatedHours = totalEstimatedHours;
        this.totalLoggedHours = totalLoggedHours;
        this.projects = projects;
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

    public long getTotalTasks() {
        return totalTasks;
    }

    public void setTotalTasks(long totalTasks) {
        this.totalTasks = totalTasks;
    }

    public long getCompletedTasks() {
        return completedTasks;
    }

    public void setCompletedTasks(long completedTasks) {
        this.completedTasks = completedTasks;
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

    public List<ProjectSummaryDto> getProjects() {
        return projects;
    }

    public void setProjects(List<ProjectSummaryDto> projects) {
        this.projects = projects;
    }

    public static class ProjectSummaryDto {
        private Long id;
        private String name;
        private String description;
        private long taskCount;
        private long completedTaskCount;
        private double totalEstimatedHours;
        private double totalLoggedHours;

        public ProjectSummaryDto() {}

        public ProjectSummaryDto(Long id, String name, String description, long taskCount, long completedTaskCount,
                                 double totalEstimatedHours, double totalLoggedHours) {
            this.id = id;
            this.name = name;
            this.description = description;
            this.taskCount = taskCount;
            this.completedTaskCount = completedTaskCount;
            this.totalEstimatedHours = totalEstimatedHours;
            this.totalLoggedHours = totalLoggedHours;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public long getTaskCount() { return taskCount; }
        public void setTaskCount(long taskCount) { this.taskCount = taskCount; }
        public long getCompletedTaskCount() { return completedTaskCount; }
        public void setCompletedTaskCount(long completedTaskCount) { this.completedTaskCount = completedTaskCount; }
        public double getTotalEstimatedHours() { return totalEstimatedHours; }
        public void setTotalEstimatedHours(double totalEstimatedHours) { this.totalEstimatedHours = totalEstimatedHours; }
        public double getTotalLoggedHours() { return totalLoggedHours; }
        public void setTotalLoggedHours(double totalLoggedHours) { this.totalLoggedHours = totalLoggedHours; }
    }
}
