package com.research.tasktracker.controller;

import com.research.tasktracker.dto.SlaCheckResponse;
import com.research.tasktracker.dto.SlaPolicyRequest;
import com.research.tasktracker.dto.SlaPolicyResponse;
import com.research.tasktracker.service.SlaPolicyService;
import jakarta.validation.Valid;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class SlaPolicyController {

    private final SlaPolicyService slaPolicyService;

    public SlaPolicyController(SlaPolicyService slaPolicyService) {
        this.slaPolicyService = slaPolicyService;
    }

    @PostMapping("/projects/{projectId}/sla-policies")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SlaPolicyResponse> createSlaPolicy(
            @PathVariable Long projectId,
            @Valid @RequestBody SlaPolicyRequest request) {
        SlaPolicyResponse created = slaPolicyService.createSlaPolicy(projectId, request);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    @GetMapping("/projects/{projectId}/sla-policies")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<List<SlaPolicyResponse>> getSlaPoliciesByProject(@PathVariable Long projectId) {
        return ResponseEntity.ok(slaPolicyService.getSlaPoliciesByProjectId(projectId));
    }

    @GetMapping("/projects/{projectId}/sla-policies/{policyId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
    public ResponseEntity<SlaPolicyResponse> getSlaPolicyById(
            @PathVariable Long projectId,
            @PathVariable Long policyId) {
        return ResponseEntity.ok(slaPolicyService.getSlaPolicyById(projectId, policyId));
    }

    @PutMapping("/projects/{projectId}/sla-policies/{policyId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SlaPolicyResponse> updateSlaPolicy(
            @PathVariable Long projectId,
            @PathVariable Long policyId,
            @Valid @RequestBody SlaPolicyRequest request) {
        return ResponseEntity.ok(slaPolicyService.updateSlaPolicy(projectId, policyId, request));
    }

    @DeleteMapping("/projects/{projectId}/sla-policies/{policyId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteSlaPolicy(
            @PathVariable Long projectId,
            @PathVariable Long policyId) {
        slaPolicyService.deleteSlaPolicy(projectId, policyId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/projects/{projectId}/sla-policies/check")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SlaCheckResponse> checkProjectSlaBreaches(
            @PathVariable Long projectId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime referenceTime) {
        return ResponseEntity.ok(slaPolicyService.detectAndEscalateSlaBreaches(projectId, referenceTime));
    }

    @PostMapping("/sla-policies/check")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SlaCheckResponse> checkAllSlaBreaches(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime referenceTime) {
        return ResponseEntity.ok(slaPolicyService.detectAndEscalateSlaBreaches(null, referenceTime));
    }
}
