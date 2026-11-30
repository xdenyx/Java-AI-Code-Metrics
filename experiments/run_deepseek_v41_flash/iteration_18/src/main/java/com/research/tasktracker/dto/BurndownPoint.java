package com.research.tasktracker.dto;

import java.time.LocalDate;

public class BurndownPoint {

    private LocalDate date;
    private int idealRemaining;
    private int actualRemaining;

    public BurndownPoint() {
    }

    public BurndownPoint(LocalDate date, int idealRemaining, int actualRemaining) {
        this.date = date;
        this.idealRemaining = idealRemaining;
        this.actualRemaining = actualRemaining;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public int getIdealRemaining() {
        return idealRemaining;
    }

    public void setIdealRemaining(int idealRemaining) {
        this.idealRemaining = idealRemaining;
    }

    public int getActualRemaining() {
        return actualRemaining;
    }

    public void setActualRemaining(int actualRemaining) {
        this.actualRemaining = actualRemaining;
    }
}
