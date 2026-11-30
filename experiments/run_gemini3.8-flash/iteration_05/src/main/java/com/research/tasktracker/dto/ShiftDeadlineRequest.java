package com.research.tasktracker.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public class ShiftDeadlineRequest {

    @NotNull(message = "Due date is required")
    private LocalDate dueDate;

    public ShiftDeadlineRequest() {
    }

    public ShiftDeadlineRequest(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }
}
