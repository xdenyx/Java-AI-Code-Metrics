package com.research.tasktracker.dto;

import java.time.LocalDate;

public class OverdueCheckResponse {

    private LocalDate referenceDate;
    private int overdueTasksFound;

    public OverdueCheckResponse() {
    }

    public OverdueCheckResponse(LocalDate referenceDate, int overdueTasksFound) {
        this.referenceDate = referenceDate;
        this.overdueTasksFound = overdueTasksFound;
    }

    public LocalDate getReferenceDate() {
        return referenceDate;
    }

    public void setReferenceDate(LocalDate referenceDate) {
        this.referenceDate = referenceDate;
    }

    public int getOverdueTasksFound() {
        return overdueTasksFound;
    }

    public void setOverdueTasksFound(int overdueTasksFound) {
        this.overdueTasksFound = overdueTasksFound;
    }
}
