package com.research.tasktracker.controller;

import com.research.tasktracker.dto.WorkLogDto;
import com.research.tasktracker.model.WorkLog;
import com.research.tasktracker.service.WorkLogService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
public class WorkLogController {

    private final WorkLogService workLogService;

    public WorkLogController(WorkLogService workLogService) {
        this.workLogService = workLogService;
    }

    @GetMapping("/tasks/{taskId}/worklogs")
    public ResponseEntity<List<WorkLogDto>> getWorkLogsByTaskId(@PathVariable Long taskId) {
        try {
            List<WorkLogDto> workLogs = workLogService.getWorkLogsByTaskId(taskId).stream()
                    .map(WorkLogDto::fromEntity)
                    .collect(Collectors.toList());
            return ResponseEntity.ok(workLogs);
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @PostMapping("/tasks/{taskId}/worklogs")
    public ResponseEntity<?> addWorkLog(@PathVariable Long taskId, @Valid @RequestBody WorkLogDto workLogDto) {
        try {
            WorkLog created = workLogService.addWorkLog(
                    taskId,
                    workLogDto.getHoursSpent() != null ? workLogDto.getHoursSpent() : 0.0,
                    workLogDto.getWorkDate(),
                    workLogDto.getDescription()
            );
            return ResponseEntity.status(HttpStatus.CREATED).body(WorkLogDto.fromEntity(created));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }

    @PutMapping("/worklogs/{workLogId}")
    public ResponseEntity<?> updateWorkLog(@PathVariable Long workLogId, @Valid @RequestBody WorkLogDto workLogDto) {
        try {
            WorkLog updated = workLogService.updateWorkLog(
                    workLogId,
                    workLogDto.getHoursSpent() != null ? workLogDto.getHoursSpent() : 0.0,
                    workLogDto.getWorkDate(),
                    workLogDto.getDescription()
            );
            return ResponseEntity.ok(WorkLogDto.fromEntity(updated));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }

    @DeleteMapping("/worklogs/{workLogId}")
    public ResponseEntity<?> deleteWorkLog(@PathVariable Long workLogId) {
        try {
            workLogService.deleteWorkLog(workLogId);
            return ResponseEntity.noContent().build();
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }
}
