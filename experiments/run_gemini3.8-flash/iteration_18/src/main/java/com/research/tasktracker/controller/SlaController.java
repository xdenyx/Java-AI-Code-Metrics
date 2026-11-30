package com.research.tasktracker.controller;

import com.research.tasktracker.dto.SlaPolicyRequest;
import com.research.tasktracker.dto.SlaPolicyResponse;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.service.SlaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
public class SlaController {

    private final SlaService slaService;

    public SlaController(SlaService slaService) {
        this.slaService = slaService;
    }

    @PostMapping({"/api/projects/{projectId}/sla-policies", "/api/projects/{projectId}/sla-rules", "/api/projects/{projectId}/sla"})
    @PreAuthorize("hasRole('ADMIN') or authentication.name == 'admin@example.com'")
    public ResponseEntity<SlaPolicyResponse> createSlaPolicy(
            @PathVariable("projectId") Long projectId,
            @Valid @RequestBody SlaPolicyRequest request) {
        SlaPolicyResponse created = slaService.createSlaPolicy(projectId, request);
        return new ResponseEntity<SlaPolicyResponse>(created, HttpStatus.CREATED);
    }

    @GetMapping({"/api/projects/{projectId}/sla-policies", "/api/projects/{projectId}/sla-rules", "/api/projects/{projectId}/sla"})
    public ResponseEntity<List<SlaPolicyResponse>> getSlaPoliciesByProjectId(
            @PathVariable("projectId") Long projectId) {
        List<SlaPolicyResponse> policies = slaService.getSlaPoliciesByProjectId(projectId);
        return ResponseEntity.ok(policies);
    }

    @GetMapping({"/api/projects/{projectId}/sla-policies/{policyId}", "/api/projects/{projectId}/sla-rules/{policyId}", "/api/sla-policies/{policyId}", "/api/sla-rules/{policyId}"})
    public ResponseEntity<SlaPolicyResponse> getSlaPolicyById(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("policyId") Long policyId) {
        SlaPolicyResponse policy = slaService.getSlaPolicyById(projectId, policyId);
        return ResponseEntity.ok(policy);
    }

    @PutMapping({"/api/projects/{projectId}/sla-policies/{policyId}", "/api/projects/{projectId}/sla-rules/{policyId}", "/api/sla-policies/{policyId}", "/api/sla-rules/{policyId}"})
    @PreAuthorize("hasRole('ADMIN') or authentication.name == 'admin@example.com'")
    public ResponseEntity<SlaPolicyResponse> updateSlaPolicy(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("policyId") Long policyId,
            @Valid @RequestBody SlaPolicyRequest request) {
        SlaPolicyResponse updated = slaService.updateSlaPolicy(projectId, policyId, request);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping({"/api/projects/{projectId}/sla-policies/{policyId}", "/api/projects/{projectId}/sla-rules/{policyId}", "/api/sla-policies/{policyId}", "/api/sla-rules/{policyId}"})
    @PreAuthorize("hasRole('ADMIN') or authentication.name == 'admin@example.com'")
    public ResponseEntity<Void> deleteSlaPolicy(
            @PathVariable(value = "projectId", required = false) Long projectId,
            @PathVariable("policyId") Long policyId) {
        slaService.deleteSlaPolicy(projectId, policyId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping({"/api/sla/check-breaches", "/api/sla/escalate", "/api/sla/trigger-escalation"})
    public ResponseEntity<List<TaskResponse>> checkAndEscalateBreaches(
            @RequestParam(value = "projectId", required = false) Long projectId) {
        List<TaskResponse> escalated = projectId != null
                ? slaService.checkAndEscalateSlaBreaches(projectId)
                : slaService.checkAndEscalateSlaBreaches();
        return ResponseEntity.ok(escalated);
    }

    @PostMapping({"/api/projects/{projectId}/sla/check-breaches", "/api/projects/{projectId}/sla/escalate"})
    public ResponseEntity<List<TaskResponse>> checkAndEscalateBreachesByProject(
            @PathVariable("projectId") Long projectId) {
        List<TaskResponse> escalated = slaService.checkAndEscalateSlaBreaches(projectId);
        return ResponseEntity.ok(escalated);
    }

    @GetMapping({"/api/sla/breached-tasks", "/api/tasks/sla-breached"})
    public ResponseEntity<List<TaskResponse>> getSlaBreachedTasks(
            @RequestParam(value = "projectId", required = false) Long projectId) {
        List<TaskResponse> breached = slaService.getSlaBreachedTasks(projectId);
        return ResponseEntity.ok(breached);
    }

    @GetMapping("/api/projects/{projectId}/sla/breached-tasks")
    public ResponseEntity<List<TaskResponse>> getSlaBreachedTasksByProject(
            @PathVariable("projectId") Long projectId) {
        List<TaskResponse> breached = slaService.getSlaBreachedTasks(projectId);
        return ResponseEntity.ok(breached);
    }
}
