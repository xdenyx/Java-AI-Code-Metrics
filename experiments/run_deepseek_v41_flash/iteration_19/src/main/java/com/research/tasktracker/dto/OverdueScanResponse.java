package com.research.tasktracker.dto;

public class OverdueScanResponse {

    private int published;

    public OverdueScanResponse() {
    }

    public OverdueScanResponse(int published) {
        this.published = published;
    }

    public int getPublished() {
        return published;
    }

    public void setPublished(int published) {
        this.published = published;
    }
}
