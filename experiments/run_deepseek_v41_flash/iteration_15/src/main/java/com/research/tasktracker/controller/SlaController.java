package com.research.tasktracker.controller;

import com.research.tasktracker.dto.SlaBreachResponse;
import com.research.tasktracker.dto.SlaPolicyRequest;
import com.research.tasktracker.dto.SlaPolicyResponse;
import com.research.tasktracker.dto.SlaScanResultResponse;
import com.research.tasktracker.service.SlaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class SlaController {

    private final SlaService slaService;

    public SlaController(SlaService slaService) {
        this.slaService = slaService;
    }

    @GetMapping("/api/projects/{projectId}/sla-policies")
    public List<SlaPolicyResponse> listPolicies(@PathVariable Long projectId) {
        return slaService.listPolicies(projectId);
    }

    @PostMapping("/api/projects/{projectId}/sla-policies")
    public ResponseEntity<SlaPolicyResponse> createPolicy(@PathVariable Long projectId,
                                                          @Valid @RequestBody SlaPolicyRequest request) {
        SlaPolicyResponse created = slaService.createPolicy(projectId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/api/sla-policies/{id}")
    public SlaPolicyResponse getPolicy(@PathVariable Long id) {
        return slaService.findById(id);
    }

    @PutMapping("/api/sla-policies/{id}")
    public SlaPolicyResponse updatePolicy(@PathVariable Long id,
                                          @Valid @RequestBody SlaPolicyRequest request) {
        return slaService.updatePolicy(id, request);
    }

    @DeleteMapping("/api/sla-policies/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePolicy(@PathVariable Long id) {
        slaService.deletePolicy(id);
    }

    @PostMapping("/api/projects/{projectId}/sla-scan")
    public SlaScanResultResponse scan(@PathVariable Long projectId) {
        return slaService.scanProject(projectId);
    }

    @GetMapping("/api/projects/{projectId}/sla-breaches")
    public List<SlaBreachResponse> listBreaches(@PathVariable Long projectId) {
        return slaService.listBreaches(projectId);
    }
}
