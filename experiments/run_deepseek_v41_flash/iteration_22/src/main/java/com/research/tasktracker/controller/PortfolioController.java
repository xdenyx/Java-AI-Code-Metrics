package com.research.tasktracker.controller;

import com.research.tasktracker.dto.PortfolioReportResponse;
import com.research.tasktracker.service.PortfolioService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/portfolio")
public class PortfolioController {

    private final PortfolioService portfolioService;

    public PortfolioController(PortfolioService portfolioService) {
        this.portfolioService = portfolioService;
    }

    @GetMapping("/report")
    public PortfolioReportResponse report() {
        return portfolioService.portfolioReport();
    }
}
