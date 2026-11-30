package com.research.tasktracker.controller;

import com.research.tasktracker.dto.EstimateRequest;
import com.research.tasktracker.dto.TimeSummaryResponse;
import com.research.tasktracker.dto.WorkLogRequest;
import com.research.tasktracker.dto.WorkLogResponse;
import com.research.tasktracker.service.WorkLogService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class WorkLogController {

    private final WorkLogService workLogService;

    public WorkLogController(WorkLogService workLogService) {
        this.workLogService = workLogService;
    }

    @PostMapping("/tasks/{taskId}/worklogs")
    @ResponseStatus(HttpStatus.CREATED)
    public WorkLogResponse create(@PathVariable Long taskId, @Valid @RequestBody WorkLogRequest request) {
        return workLogService.create(taskId, request);
    }

    @GetMapping("/tasks/{taskId}/worklogs")
    public List<WorkLogResponse> list(@PathVariable Long taskId) {
        return workLogService.list(taskId);
    }

    @PutMapping("/worklogs/{id}")
    public WorkLogResponse update(@PathVariable Long id, @Valid @RequestBody WorkLogRequest request) {
        return workLogService.update(id, request);
    }

    @DeleteMapping("/worklogs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        workLogService.delete(id);
    }

    @PutMapping("/tasks/{taskId}/estimate")
    public TimeSummaryResponse setEstimate(@PathVariable Long taskId,
                                           @Valid @RequestBody EstimateRequest request) {
        return workLogService.setEstimate(taskId, request.getEstimatedHours());
    }

    @GetMapping("/tasks/{taskId}/time-summary")
    public TimeSummaryResponse taskSummary(@PathVariable Long taskId) {
        return workLogService.taskSummary(taskId);
    }

    @GetMapping("/projects/{projectId}/time-summary")
    public TimeSummaryResponse projectSummary(@PathVariable Long projectId) {
        return workLogService.projectSummary(projectId);
    }
}
