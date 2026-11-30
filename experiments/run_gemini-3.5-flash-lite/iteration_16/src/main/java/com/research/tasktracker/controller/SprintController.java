package com.research.tasktracker.controller;

import com.research.tasktracker.dto.SprintDto;
import com.research.tasktracker.dto.TaskDto;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.service.SprintService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
public class SprintController {

    private final SprintService sprintService;

    public SprintController(SprintService sprintService) {
        this.sprintService = sprintService;
    }

    @GetMapping("/projects/{projectId}/sprints")
    public ResponseEntity<List<SprintDto>> getSprintsByProjectId(@PathVariable Long projectId) {
        try {
            List<SprintDto> sprints = sprintService.getSprintsByProjectId(projectId).stream()
                    .map(SprintDto::fromEntity)
                    .collect(Collectors.toList());
            return ResponseEntity.ok(sprints);
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @PostMapping("/projects/{projectId}/sprints")
    public ResponseEntity<?> createSprint(@PathVariable Long projectId, @Valid @RequestBody SprintDto sprintDto) {
        try {
            Sprint sprint = new Sprint(null, sprintDto.getName(), sprintDto.getDescription(), sprintDto.getStatus(), sprintDto.getStartDate(), sprintDto.getEndDate());
            Sprint created = sprintService.createSprint(projectId, sprint);
            return ResponseEntity.status(HttpStatus.CREATED).body(SprintDto.fromEntity(created));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @GetMapping("/sprints/{id}")
    public ResponseEntity<SprintDto> getSprintById(@PathVariable Long id) {
        return sprintService.getSprintById(id)
                .map(s -> ResponseEntity.ok(SprintDto.fromEntity(s)))
                .orElse(ResponseEntity.status(HttpStatus.NOT_FOUND).build());
    }

    @PutMapping("/sprints/{id}")
    public ResponseEntity<?> updateSprint(@PathVariable Long id, @Valid @RequestBody SprintDto sprintDto) {
        try {
            Sprint sprintDetails = new Sprint(null, sprintDto.getName(), sprintDto.getDescription(), sprintDto.getStatus(), sprintDto.getStartDate(), sprintDto.getEndDate());
            Sprint updated = sprintService.updateSprint(id, sprintDetails);
            return ResponseEntity.ok(SprintDto.fromEntity(updated));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @DeleteMapping("/sprints/{id}")
    public ResponseEntity<Void> deleteSprint(@PathVariable Long id) {
        try {
            sprintService.deleteSprint(id);
            return ResponseEntity.noContent().build();
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @PostMapping("/sprints/{sprintId}/tasks/{taskId}")
    public ResponseEntity<?> assignTaskToSprint(@PathVariable Long sprintId, @PathVariable Long taskId) {
        try {
            Task task = sprintService.assignTaskToSprint(sprintId, taskId);
            return ResponseEntity.ok(TaskDto.fromEntity(task));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @DeleteMapping("/sprints/tasks/{taskId}")
    public ResponseEntity<?> removeTaskFromSprint(@PathVariable Long taskId) {
        try {
            Task task = sprintService.removeTaskFromSprint(taskId);
            return ResponseEntity.ok(TaskDto.fromEntity(task));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }
}
