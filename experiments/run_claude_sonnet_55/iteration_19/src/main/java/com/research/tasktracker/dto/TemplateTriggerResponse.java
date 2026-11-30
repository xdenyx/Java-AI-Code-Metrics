package com.research.tasktracker.dto;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class TemplateTriggerResponse {

    private Long templateId;
    private Long taskId;
    private List<Long> checklistTaskIds = new ArrayList<>();
    private LocalDate nextRunDate;

    public TemplateTriggerResponse() {
    }

    public Long getTemplateId() {
        return templateId;
    }

    public void setTemplateId(Long templateId) {
        this.templateId = templateId;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public List<Long> getChecklistTaskIds() {
        return checklistTaskIds;
    }

    public void setChecklistTaskIds(List<Long> checklistTaskIds) {
        this.checklistTaskIds = checklistTaskIds;
    }

    public LocalDate getNextRunDate() {
        return nextRunDate;
    }

    public void setNextRunDate(LocalDate nextRunDate) {
        this.nextRunDate = nextRunDate;
    }
}
