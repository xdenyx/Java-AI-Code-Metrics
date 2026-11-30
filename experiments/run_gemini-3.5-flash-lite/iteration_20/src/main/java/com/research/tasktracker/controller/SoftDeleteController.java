package com.research.tasktracker.controller;

import com.research.tasktracker.service.SoftDeleteService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class SoftDeleteController {

    private final SoftDeleteService softDeleteService;

    public SoftDeleteController(SoftDeleteService softDeleteService) {
        this.softDeleteService = softDeleteService;
    }

    @PatchMapping("/projects/{id}/soft-delete")
    public ResponseEntity<?> softDeleteProject(@PathVariable Long id) {
        try {
            softDeleteService.softDeleteProject(id);
            return ResponseEntity.noContent().build();
        } catch (SecurityException e) {
            return ResponseEntity.status(403).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(404).body(e.getMessage());
        }
    }

    @PatchMapping("/projects/{id}/restore")
    public ResponseEntity<?> restoreProject(@PathVariable Long id) {
        try {
            softDeleteService.restoreProject(id);
            return ResponseEntity.noContent().build();
        } catch (SecurityException e) {
            return ResponseEntity.status(403).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(404).body(e.getMessage());
        }
    }

    @PatchMapping("/tasks/{id}/soft-delete")
    public ResponseEntity<?> softDeleteTask(@PathVariable Long id) {
        try {
            softDeleteService.softDeleteTask(id);
            return ResponseEntity.noContent().build();
        } catch (SecurityException e) {
            return ResponseEntity.status(403).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(404).body(e.getMessage());
        }
    }

    @PatchMapping("/tasks/{id}/restore")
    public ResponseEntity<?> restoreTask(@PathVariable Long id) {
        try {
            softDeleteService.restoreTask(id);
            return ResponseEntity.noContent().build();
        } catch (SecurityException e) {
            return ResponseEntity.status(403).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(404).body(e.getMessage());
        }
    }

    @PatchMapping("/comments/{id}/soft-delete")
    public ResponseEntity<?> softDeleteComment(@PathVariable Long id) {
        try {
            softDeleteService.softDeleteComment(id);
            return ResponseEntity.noContent().build();
        } catch (SecurityException e) {
            return ResponseEntity.status(403).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(404).body(e.getMessage());
        }
    }

    @PatchMapping("/comments/{id}/restore")
    public ResponseEntity<?> restoreComment(@PathVariable Long id) {
        try {
            softDeleteService.restoreComment(id);
            return ResponseEntity.noContent().build();
        } catch (SecurityException e) {
            return ResponseEntity.status(403).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(404).body(e.getMessage());
        }
    }
}
