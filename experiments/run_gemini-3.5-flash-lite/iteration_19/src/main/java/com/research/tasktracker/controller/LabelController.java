package com.research.tasktracker.controller;

import com.research.tasktracker.dto.LabelDto;
import com.research.tasktracker.dto.LabelStatsDto;
import com.research.tasktracker.dto.TaskDto;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.service.LabelService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
public class LabelController {

    private final LabelService labelService;

    public LabelController(LabelService labelService) {
        this.labelService = labelService;
    }

    @GetMapping("/projects/{projectId}/labels")
    public ResponseEntity<List<LabelDto>> getLabelsByProjectId(@PathVariable Long projectId) {
        try {
            List<LabelDto> labels = labelService.getLabelsByProjectId(projectId).stream()
                    .map(LabelDto::fromEntity)
                    .collect(Collectors.toList());
            return ResponseEntity.ok(labels);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @PostMapping("/projects/{projectId}/labels")
    public ResponseEntity<?> createLabel(@PathVariable Long projectId, @Valid @RequestBody LabelDto labelDto) {
        try {
            Label label = new Label(null, labelDto.getName(), labelDto.getHexColor());
            Label created = labelService.createLabel(projectId, label);
            return ResponseEntity.status(HttpStatus.CREATED).body(LabelDto.fromEntity(created));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @PutMapping("/labels/{labelId}")
    public ResponseEntity<?> updateLabel(@PathVariable Long labelId, @Valid @RequestBody LabelDto labelDto) {
        try {
            Label labelDetails = new Label(null, labelDto.getName(), labelDto.getHexColor());
            Label updated = labelService.updateLabel(labelId, labelDetails);
            return ResponseEntity.ok(LabelDto.fromEntity(updated));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @DeleteMapping("/labels/{labelId}")
    public ResponseEntity<?> deleteLabel(@PathVariable Long labelId) {
        try {
            labelService.deleteLabel(labelId);
            return ResponseEntity.noContent().build();
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @PostMapping("/tasks/{taskId}/labels/{labelId}")
    public ResponseEntity<?> addLabelToTask(@PathVariable Long taskId, @PathVariable Long labelId) {
        try {
            Task task = labelService.addLabelToTask(taskId, labelId);
            return ResponseEntity.ok(TaskDto.fromEntity(task));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @DeleteMapping("/tasks/{taskId}/labels/{labelId}")
    public ResponseEntity<?> removeLabelFromTask(@PathVariable Long taskId, @PathVariable Long labelId) {
        try {
            Task task = labelService.removeLabelFromTask(taskId, labelId);
            return ResponseEntity.ok(TaskDto.fromEntity(task));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @GetMapping("/projects/{projectId}/labels/stats")
    public ResponseEntity<List<LabelStatsDto>> getLabelStats(@PathVariable Long projectId) {
        try {
            List<LabelStatsDto> stats = labelService.getLabelStats(projectId);
            return ResponseEntity.ok(stats);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }
}
