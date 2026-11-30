package com.research.tasktracker.dto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class SlaCheckResponse {

    private Long projectId;
    private LocalDateTime referenceTime;
    private int evaluatedTaskCount;
    private int breachedTaskCount;
    private List<SlaBreachItemResponse> breaches = new ArrayList<>();

    public SlaCheckResponse() {
    }

    public SlaCheckResponse(
            Long projectId,
            LocalDateTime referenceTime,
            int evaluatedTaskCount,
            int breachedTaskCount,
            List<SlaBreachItemResponse> breaches) {
        this.projectId = projectId;
        this.referenceTime = referenceTime;
        this.evaluatedTaskCount = evaluatedTaskCount;
        this.breachedTaskCount = breachedTaskCount;
        this.breaches = breaches != null ? new ArrayList<>(breaches) : new ArrayList<>();
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public LocalDateTime getReferenceTime() {
        return referenceTime;
    }

    public void setReferenceTime(LocalDateTime referenceTime) {
        this.referenceTime = referenceTime;
    }

    public int getEvaluatedTaskCount() {
        return evaluatedTaskCount;
    }

    public void setEvaluatedTaskCount(int evaluatedTaskCount) {
        this.evaluatedTaskCount = evaluatedTaskCount;
    }

    public int getBreachedTaskCount() {
        return breachedTaskCount;
    }

    public void setBreachedTaskCount(int breachedTaskCount) {
        this.breachedTaskCount = breachedTaskCount;
    }

    public List<SlaBreachItemResponse> getBreaches() {
        return breaches;
    }

    public void setBreaches(List<SlaBreachItemResponse> breaches) {
        this.breaches = breaches != null ? new ArrayList<>(breaches) : new ArrayList<>();
    }
}
