package com.research.tasktracker.controller;

import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.dto.TransitionRequest;
import com.research.tasktracker.dto.TransitionResponse;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.service.WorkflowService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/tasks/{id}")
public class WorkflowController {

    private final WorkflowService workflowService;

    public WorkflowController(WorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    @PostMapping("/transition")
    public TaskResponse transition(@PathVariable Long id, @Valid @RequestBody TransitionRequest request) {
        return workflowService.transition(id, request);
    }

    @GetMapping("/transitions")
    public List<TransitionResponse> history(@PathVariable Long id) {
        return workflowService.history(id);
    }

    @GetMapping("/allowed-transitions")
    public List<TaskStatus> allowed(@PathVariable Long id) {
        return workflowService.allowed(id);
    }
}
