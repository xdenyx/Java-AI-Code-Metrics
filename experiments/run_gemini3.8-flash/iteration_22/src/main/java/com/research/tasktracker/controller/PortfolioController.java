package com.research.tasktracker.controller;

import com.research.tasktracker.dto.PortfolioReportResponse;
import com.research.tasktracker.service.PortfolioReportService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
public class PortfolioController {

    private final PortfolioReportService portfolioReportService;

    public PortfolioController(PortfolioReportService portfolioReportService) {
        this.portfolioReportService = portfolioReportService;
    }

    @GetMapping({"/api/portfolio", "/api/portfolio/report", "/api/portfolio/summary", "/api/reports/portfolio", "/api/analytics/portfolio"})
    public ResponseEntity<PortfolioReportResponse> getPortfolioReport(
            @RequestParam(value = "projectIds", required = false) List<Long> projectIds,
            @RequestParam(value = "ownerEmail", required = false) String ownerEmail) {
        PortfolioReportResponse report = portfolioReportService.getPortfolioReport(projectIds, ownerEmail);
        return ResponseEntity.ok(report);
    }
}
