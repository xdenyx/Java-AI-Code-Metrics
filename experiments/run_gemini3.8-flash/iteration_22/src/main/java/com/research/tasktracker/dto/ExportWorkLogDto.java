package com.research.tasktracker.dto;

import java.time.LocalDate;

public class ExportWorkLogDto {

    private Double hoursSpent;
    private LocalDate workDate;
    private String description;
    private String userUsername;
    private String userEmail;

    public ExportWorkLogDto() {
    }

    public ExportWorkLogDto(Double hoursSpent, LocalDate workDate, String description, String userUsername, String userEmail) {
        this.hoursSpent = hoursSpent;
        this.workDate = workDate;
        this.description = description;
        this.userUsername = userUsername;
        this.userEmail = userEmail;
    }

    public Double getHoursSpent() {
        return hoursSpent;
    }

    public void setHoursSpent(Double hoursSpent) {
        this.hoursSpent = hoursSpent;
    }

    public LocalDate getWorkDate() {
        return workDate;
    }

    public void setWorkDate(LocalDate workDate) {
        this.workDate = workDate;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getUserUsername() {
        return userUsername;
    }

    public void setUserUsername(String userUsername) {
        this.userUsername = userUsername;
    }

    public String getUserEmail() {
        return userEmail;
    }

    public void setUserEmail(String userEmail) {
        this.userEmail = userEmail;
    }
}
