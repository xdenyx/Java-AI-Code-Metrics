package com.research.tasktracker.controller;

import com.research.tasktracker.dto.SlaPolicyDto;
import com.research.tasktracker.model.SlaPolicy;
import com.research.tasktracker.service.SlaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
public class SlaController {

    private final SlaService slaService;

    public SlaController(SlaService slaService) {
        this.slaService = slaService;
    }

    @GetMapping("/projects/{projectId}/sla-policies")
    public ResponseEntity<List<SlaPolicyDto>> getPoliciesByProjectId(@PathVariable Long projectId) {
        try {
            List<SlaPolicyDto> policies = slaService.getPoliciesByProjectId(projectId).stream()
                    .map(SlaPolicyDto::fromEntity)
                    .collect(Collectors.toList());
            return ResponseEntity.ok(policies);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @PostMapping("/projects/{projectId}/sla-policies")
    public ResponseEntity<?> createOrUpdatePolicy(@PathVariable Long projectId, @Valid @RequestBody SlaPolicyDto dto) {
        try {
            SlaPolicy saved = slaService.createOrUpdatePolicy(projectId, dto.getPriority(), dto.getResponseHours(), dto.getResolutionHours());
            return ResponseEntity.status(HttpStatus.CREATED).body(SlaPolicyDto.fromEntity(saved));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @DeleteMapping("/sla-policies/{policyId}")
    public ResponseEntity<?> deletePolicy(@PathVariable Long policyId) {
        try {
            slaService.deletePolicy(policyId);
            return ResponseEntity.noContent().build();
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @PostMapping("/projects/{projectId}/sla-escalate")
    public ResponseEntity<?> checkAndEscalate(@PathVariable Long projectId) {
        try {
            int escalatedCount = slaService.checkAndEscalateSlaBreaches(projectId);
            return ResponseEntity.ok(Map.of("escalatedTasksCount", escalatedCount));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }
}
