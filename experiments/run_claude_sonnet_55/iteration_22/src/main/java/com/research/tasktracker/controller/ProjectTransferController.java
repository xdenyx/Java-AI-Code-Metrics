package com.research.tasktracker.controller;

import com.research.tasktracker.dto.ImportResultResponse;
import com.research.tasktracker.dto.ImportStrategy;
import com.research.tasktracker.dto.ProjectSnapshot;
import com.research.tasktracker.service.ProjectTransferService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects")
public class ProjectTransferController {

    private final ProjectTransferService service;

    public ProjectTransferController(ProjectTransferService service) {
        this.service = service;
    }

    @GetMapping("/{id}/export")
    public ProjectSnapshot export(@PathVariable Long id) {
        return service.export(id);
    }

    @PostMapping("/import")
    public ImportResultResponse importProject(
            @RequestParam(defaultValue = "SKIP") ImportStrategy strategy,
            @RequestBody ProjectSnapshot snapshot) {
        return service.importProject(snapshot, strategy);
    }
}
