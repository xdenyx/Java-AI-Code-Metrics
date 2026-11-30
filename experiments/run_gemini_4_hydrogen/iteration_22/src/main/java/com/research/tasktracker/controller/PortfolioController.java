package com.research.tasktracker.controller;

import com.research.tasktracker.dto.PortfolioReportResponse;
import com.research.tasktracker.service.PortfolioReportService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/portfolio")
@PreAuthorize("hasAnyRole('ADMIN', 'MEMBER')")
public class PortfolioController {

    private final PortfolioReportService portfolioReportService;

    public PortfolioController(PortfolioReportService portfolioReportService) {
        this.portfolioReportService = portfolioReportService;
    }

    @GetMapping("/report")
    public ResponseEntity<PortfolioReportResponse> getPortfolioReport(
            @RequestParam(required = false, defaultValue = "false") Boolean includeArchived,
            @RequestParam(required = false) List<Long> projectIds,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate referenceDate) {
        return ResponseEntity.ok(
                portfolioReportService.getPortfolioReport(includeArchived, projectIds, referenceDate)
        );
    }
}
