package com.research.tasktracker.controller;

import com.research.tasktracker.dto.PortfolioReport;
import com.research.tasktracker.service.PortfolioService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/portfolio")
public class PortfolioController {

    private final PortfolioService service;

    public PortfolioController(PortfolioService service) {
        this.service = service;
    }

    @GetMapping("/report")
    public PortfolioReport report() {
        return service.report();
    }
}
