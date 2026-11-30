package com.research.tasktracker.controller;

import com.research.tasktracker.dto.LabelRequest;
import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.dto.LabelStatsResponse;
import com.research.tasktracker.dto.TaskLabelRequest;
import com.research.tasktracker.service.LabelService;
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
public class LabelController {

    private final LabelService labelService;

    public LabelController(LabelService labelService) {
        this.labelService = labelService;
    }

    @PostMapping("/projects/{projectId}/labels")
    @ResponseStatus(HttpStatus.CREATED)
    public LabelResponse create(@PathVariable Long projectId, @Valid @RequestBody LabelRequest request) {
        return labelService.create(projectId, request);
    }

    @GetMapping("/projects/{projectId}/labels")
    public List<LabelResponse> list(@PathVariable Long projectId) {
        return labelService.list(projectId);
    }

    @GetMapping("/projects/{projectId}/labels/stats")
    public List<LabelStatsResponse> stats(@PathVariable Long projectId) {
        return labelService.stats(projectId);
    }

    @PutMapping("/projects/{projectId}/labels/{labelId}")
    public LabelResponse update(@PathVariable Long projectId, @PathVariable Long labelId,
                                @Valid @RequestBody LabelRequest request) {
        return labelService.update(projectId, labelId, request);
    }

    @DeleteMapping("/projects/{projectId}/labels/{labelId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long projectId, @PathVariable Long labelId) {
        labelService.delete(projectId, labelId);
    }

    @PostMapping("/tasks/{taskId}/labels")
    @ResponseStatus(HttpStatus.CREATED)
    public List<LabelResponse> attach(@PathVariable Long taskId,
                                      @Valid @RequestBody TaskLabelRequest request) {
        return labelService.attach(taskId, request.getLabelId());
    }

    @GetMapping("/tasks/{taskId}/labels")
    public List<LabelResponse> taskLabels(@PathVariable Long taskId) {
        return labelService.taskLabelResponses(taskId);
    }

    @DeleteMapping("/tasks/{taskId}/labels/{labelId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void detach(@PathVariable Long taskId, @PathVariable Long labelId) {
        labelService.detach(taskId, labelId);
    }
}
