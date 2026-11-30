package com.research.tasktracker.controller;

import com.research.tasktracker.dto.SlaCheckResponse;
import com.research.tasktracker.dto.SlaPolicyRequest;
import com.research.tasktracker.dto.SlaPolicyResponse;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.service.SlaService;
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
@RequestMapping("/api/projects/{projectId}")
public class SlaController {

    private final SlaService slaService;

    public SlaController(SlaService slaService) {
        this.slaService = slaService;
    }

    @PutMapping("/sla-policies/{priority}")
    public SlaPolicyResponse upsert(@PathVariable Long projectId, @PathVariable TaskPriority priority,
                                    @Valid @RequestBody SlaPolicyRequest request) {
        return slaService.upsert(projectId, priority, request);
    }

    @GetMapping("/sla-policies")
    public List<SlaPolicyResponse> list(@PathVariable Long projectId) {
        return slaService.list(projectId);
    }

    @DeleteMapping("/sla-policies/{priority}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long projectId, @PathVariable TaskPriority priority) {
        slaService.delete(projectId, priority);
    }

    @PostMapping("/sla/check")
    public SlaCheckResponse check(@PathVariable Long projectId) {
        return slaService.check(projectId);
    }
}
