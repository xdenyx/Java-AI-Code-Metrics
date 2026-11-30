package com.research.tasktracker.controller;

import com.research.tasktracker.dto.PortfolioReportDto;
import com.research.tasktracker.dto.ProjectSnapshotDto;
import com.research.tasktracker.service.PortfolioService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/portfolio")
public class PortfolioController {

    private final PortfolioService portfolioService;

    public PortfolioController(PortfolioService portfolioService) {
        this.portfolioService = portfolioService;
    }

    @GetMapping("/reports")
    public ResponseEntity<PortfolioReportDto> getPortfolioReport() {
        try {
            PortfolioReportDto report = portfolioService.getPortfolioReport();
            return ResponseEntity.ok(report);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/projects/{projectId}/export")
    public ResponseEntity<ProjectSnapshotDto> exportProject(@PathVariable Long projectId) {
        try {
            ProjectSnapshotDto snapshot = portfolioService.exportProject(projectId);
            return ResponseEntity.ok(snapshot);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @PostMapping("/projects/import")
    public ResponseEntity<?> importProject(
            @Valid @RequestBody ProjectSnapshotDto snapshot,
            @RequestParam(defaultValue = "SKIP") String conflictStrategy) {
        try {
            ProjectSnapshotDto imported = portfolioService.importProject(snapshot, conflictStrategy);
            return ResponseEntity.status(HttpStatus.CREATED).body(imported);
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(e.getMessage());
        }
    }
}
