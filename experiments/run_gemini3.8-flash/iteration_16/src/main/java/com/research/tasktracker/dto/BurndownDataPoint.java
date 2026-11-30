package com.research.tasktracker.dto;

import java.time.LocalDate;

public class BurndownDataPoint {

    private LocalDate date;
    private Double idealRemainingHours;
    private Double actualRemainingHours;
    private Double idealRemainingTasks;
    private int actualRemainingTasks;
    private int completedTasks;
    private Double completedHours;
    private Double loggedHours;

    public BurndownDataPoint() {
    }

    public BurndownDataPoint(LocalDate date, Double idealRemainingHours, Double actualRemainingHours, Double idealRemainingTasks, int actualRemainingTasks, int completedTasks, Double completedHours, Double loggedHours) {
        this.date = date;
        this.idealRemainingHours = idealRemainingHours;
        this.actualRemainingHours = actualRemainingHours;
        this.idealRemainingTasks = idealRemainingTasks;
        this.actualRemainingTasks = actualRemainingTasks;
        this.completedTasks = completedTasks;
        this.completedHours = completedHours;
        this.loggedHours = loggedHours;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public Double getIdealRemainingHours() {
        return idealRemainingHours;
    }

    public void setIdealRemainingHours(Double idealRemainingHours) {
        this.idealRemainingHours = idealRemainingHours;
    }

    public Double getActualRemainingHours() {
        return actualRemainingHours;
    }

    public void setActualRemainingHours(Double actualRemainingHours) {
        this.actualRemainingHours = actualRemainingHours;
    }

    public Double getIdealRemainingTasks() {
        return idealRemainingTasks;
    }

    public void setIdealRemainingTasks(Double idealRemainingTasks) {
        this.idealRemainingTasks = idealRemainingTasks;
    }

    public int getActualRemainingTasks() {
        return actualRemainingTasks;
    }

    public void setActualRemainingTasks(int actualRemainingTasks) {
        this.actualRemainingTasks = actualRemainingTasks;
    }

    public int getCompletedTasks() {
        return completedTasks;
    }

    public void setCompletedTasks(int completedTasks) {
        this.completedTasks = completedTasks;
    }

    public Double getCompletedHours() {
        return completedHours;
    }

    public void setCompletedHours(Double completedHours) {
        this.completedHours = completedHours;
    }

    public Double getLoggedHours() {
        return loggedHours;
    }

    public void setLoggedHours(Double loggedHours) {
        this.loggedHours = loggedHours;
    }
}
