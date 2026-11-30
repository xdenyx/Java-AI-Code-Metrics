package com.research.tasktracker.dto;

import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.TaskStatus;
import java.util.ArrayList;
import java.util.List;

public class TaskWorkflowResponse {

    private Long taskId;
    private TaskStatus currentStatus;
    private Role userRole;
    private List<AllowedTransitionResponse> allowedTransitions = new ArrayList<>();

    public TaskWorkflowResponse() {
    }

    public TaskWorkflowResponse(
            Long taskId,
            TaskStatus currentStatus,
            Role userRole,
            List<AllowedTransitionResponse> allowedTransitions) {
        this.taskId = taskId;
        this.currentStatus = currentStatus;
        this.userRole = userRole;
        this.allowedTransitions = allowedTransitions != null ? new ArrayList<>(allowedTransitions) : new ArrayList<>();
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public TaskStatus getCurrentStatus() {
        return currentStatus;
    }

    public void setCurrentStatus(TaskStatus currentStatus) {
        this.currentStatus = currentStatus;
    }

    public Role getUserRole() {
        return userRole;
    }

    public void setUserRole(Role userRole) {
        this.userRole = userRole;
    }

    public List<AllowedTransitionResponse> getAllowedTransitions() {
        return allowedTransitions;
    }

    public void setAllowedTransitions(List<AllowedTransitionResponse> allowedTransitions) {
        this.allowedTransitions = allowedTransitions != null ? new ArrayList<>(allowedTransitions) : new ArrayList<>();
    }
}