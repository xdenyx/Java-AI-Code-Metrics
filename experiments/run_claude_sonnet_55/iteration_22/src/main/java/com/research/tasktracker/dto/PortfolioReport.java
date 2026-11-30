package com.research.tasktracker.dto;

import java.util.ArrayList;
import java.util.List;

public class PortfolioReport {

    private int projectCount;
    private int totalTasks;
    private int openTasks;
    private int doneTasks;
    private int overdueTasks;
    private double completionRate;
    private List<ProjectEntry> projects = new ArrayList<>();

    public PortfolioReport() {
    }

    public int getProjectCount() {
        return projectCount;
    }

    public void setProjectCount(int projectCount) {
        this.projectCount = projectCount;
    }

    public int getTotalTasks() {
        return totalTasks;
    }

    public void setTotalTasks(int totalTasks) {
        this.totalTasks = totalTasks;
    }

    public int getOpenTasks() {
        return openTasks;
    }

    public void setOpenTasks(int openTasks) {
        this.openTasks = openTasks;
    }

    public int getDoneTasks() {
        return doneTasks;
    }

    public void setDoneTasks(int doneTasks) {
        this.doneTasks = doneTasks;
    }

    public int getOverdueTasks() {
        return overdueTasks;
    }

    public void setOverdueTasks(int overdueTasks) {
        this.overdueTasks = overdueTasks;
    }

    public double getCompletionRate() {
        return completionRate;
    }

    public void setCompletionRate(double completionRate) {
        this.completionRate = completionRate;
    }

    public List<ProjectEntry> getProjects() {
        return projects;
    }

    public void setProjects(List<ProjectEntry> projects) {
        this.projects = projects;
    }

    public static class ProjectEntry {
        private Long projectId;
        private String name;
        private int totalTasks;
        private int openTasks;
        private int doneTasks;
        private int overdueTasks;
        private double completionRate;
        private String activeSprint;

        public ProjectEntry() {
        }

        public Long getProjectId() {
            return projectId;
        }

        public void setProjectId(Long projectId) {
            this.projectId = projectId;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public int getTotalTasks() {
            return totalTasks;
        }

        public void setTotalTasks(int totalTasks) {
            this.totalTasks = totalTasks;
        }

        public int getOpenTasks() {
            return openTasks;
        }

        public void setOpenTasks(int openTasks) {
            this.openTasks = openTasks;
        }

        public int getDoneTasks() {
            return doneTasks;
        }

        public void setDoneTasks(int doneTasks) {
            this.doneTasks = doneTasks;
        }

        public int getOverdueTasks() {
            return overdueTasks;
        }

        public void setOverdueTasks(int overdueTasks) {
            this.overdueTasks = overdueTasks;
        }

        public double getCompletionRate() {
            return completionRate;
        }

        public void setCompletionRate(double completionRate) {
            this.completionRate = completionRate;
        }

        public String getActiveSprint() {
            return activeSprint;
        }

        public void setActiveSprint(String activeSprint) {
            this.activeSprint = activeSprint;
        }
    }
}
