package com.research.tasktracker.dto;

import java.time.LocalDate;

public class AnalyticsBurndownPointDto {

    private LocalDate date;
    private double idealRemainingHours;
    private double actualRemainingHours;

    public AnalyticsBurndownPointDto() {
    }

    public AnalyticsBurndownPointDto(LocalDate date, double idealRemainingHours, double actualRemainingHours) {
        this.date = date;
        this.idealRemainingHours = idealRemainingHours;
        this.actualRemainingHours = actualRemainingHours;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public double getIdealRemainingHours() {
        return idealRemainingHours;
    }

    public void setIdealRemainingHours(double idealRemainingHours) {
        this.idealRemainingHours = idealRemainingHours;
    }

    public double getActualRemainingHours() {
        return actualRemainingHours;
    }

    public void setActualRemainingHours(double actualRemainingHours) {
        this.actualRemainingHours = actualRemainingHours;
    }
}
