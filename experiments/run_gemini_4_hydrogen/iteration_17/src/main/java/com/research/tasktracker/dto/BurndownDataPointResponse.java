package com.research.tasktracker.dto;

import java.time.LocalDate;

public class BurndownDataPointResponse {

    private LocalDate date;
    private double idealRemainingTasks;
    private Integer actualRemainingTasks;
    private double idealRemainingHours;
    private Double actualRemainingHours;
    private int completedTasksOnDate;
    private double completedHoursOnDate;

    public BurndownDataPointResponse() {
    }

    public BurndownDataPointResponse(
            LocalDate date,
            double idealRemainingTasks,
            Integer actualRemainingTasks,
            double idealRemainingHours,
            Double actualRemainingHours,
            int completedTasksOnDate,
            double completedHoursOnDate) {
        this.date = date;
        this.idealRemainingTasks = idealRemainingTasks;
        this.actualRemainingTasks = actualRemainingTasks;
        this.idealRemainingHours = idealRemainingHours;
        this.actualRemainingHours = actualRemainingHours;
        this.completedTasksOnDate = completedTasksOnDate;
        this.completedHoursOnDate = completedHoursOnDate;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public double getIdealRemainingTasks() {
        return idealRemainingTasks;
    }

    public void setIdealRemainingTasks(double idealRemainingTasks) {
        this.idealRemainingTasks = idealRemainingTasks;
    }

    public Integer getActualRemainingTasks() {
        return actualRemainingTasks;
    }

    public void setActualRemainingTasks(Integer actualRemainingTasks) {
        this.actualRemainingTasks = actualRemainingTasks;
    }

    public double getIdealRemainingHours() {
        return idealRemainingHours;
    }

    public void setIdealRemainingHours(double idealRemainingHours) {
        this.idealRemainingHours = idealRemainingHours;
    }

    public Double getActualRemainingHours() {
        return actualRemainingHours;
    }

    public void setActualRemainingHours(Double actualRemainingHours) {
        this.actualRemainingHours = actualRemainingHours;
    }

    public int getCompletedTasksOnDate() {
        return completedTasksOnDate;
    }

    public void setCompletedTasksOnDate(int completedTasksOnDate) {
        this.completedTasksOnDate = completedTasksOnDate;
    }

    public double getCompletedHoursOnDate() {
        return completedHoursOnDate;
    }

    public void setCompletedHoursOnDate(double completedHoursOnDate) {
        this.completedHoursOnDate = completedHoursOnDate;
    }
}