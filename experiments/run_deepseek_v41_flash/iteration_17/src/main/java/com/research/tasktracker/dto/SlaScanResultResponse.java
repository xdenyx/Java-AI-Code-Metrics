package com.research.tasktracker.dto;

import java.util.ArrayList;
import java.util.List;

public class SlaScanResultResponse {

    private Long projectId;
    private int breachesDetected;
    private List<SlaBreachResponse> breaches = new ArrayList<>();

    public SlaScanResultResponse() {
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public int getBreachesDetected() {
        return breachesDetected;
    }

    public void setBreachesDetected(int breachesDetected) {
        this.breachesDetected = breachesDetected;
    }

    public List<SlaBreachResponse> getBreaches() {
        return breaches;
    }

    public void setBreaches(List<SlaBreachResponse> breaches) {
        this.breaches = breaches == null ? new ArrayList<>() : breaches;
    }
}
