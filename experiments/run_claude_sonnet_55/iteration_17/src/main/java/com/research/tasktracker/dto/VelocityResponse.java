package com.research.tasktracker.dto;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class VelocityResponse {

    private Long projectId;
    private int completedSprintCount;
    private double averageVelocity;
    private List<SprintEntry> sprints = new ArrayList<>();

    public VelocityResponse() {
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public int getCompletedSprintCount() {
        return completedSprintCount;
    }

    public void setCompletedSprintCount(int completedSprintCount) {
        this.completedSprintCount = completedSprintCount;
    }

    public double getAverageVelocity() {
        return averageVelocity;
    }

    public void setAverageVelocity(double averageVelocity) {
        this.averageVelocity = averageVelocity;
    }

    public List<SprintEntry> getSprints() {
        return sprints;
    }

    public void setSprints(List<SprintEntry> sprints) {
        this.sprints = sprints;
    }

    public static class SprintEntry {
        private Long sprintId;
        private String name;
        private LocalDate startDate;
        private LocalDate endDate;
        private int completedTasks;
        private int totalTasks;

        public SprintEntry() {
        }

        public Long getSprintId() {
            return sprintId;
        }

        public void setSprintId(Long sprintId) {
            this.sprintId = sprintId;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public LocalDate getStartDate() {
            return startDate;
        }

        public void setStartDate(LocalDate startDate) {
            this.startDate = startDate;
        }

        public LocalDate getEndDate() {
            return endDate;
        }

        public void setEndDate(LocalDate endDate) {
            this.endDate = endDate;
        }

        public int getCompletedTasks() {
            return completedTasks;
        }

        public void setCompletedTasks(int completedTasks) {
            this.completedTasks = completedTasks;
        }

        public int getTotalTasks() {
            return totalTasks;
        }

        public void setTotalTasks(int totalTasks) {
            this.totalTasks = totalTasks;
        }
    }
}