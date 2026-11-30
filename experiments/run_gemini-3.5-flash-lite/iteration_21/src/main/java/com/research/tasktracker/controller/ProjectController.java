package com.research.tasktracker.controller;

import com.research.tasktracker.dto.InviteMemberRequest;
import com.research.tasktracker.dto.ProjectDto;
import com.research.tasktracker.dto.ProjectMemberDto;
import com.research.tasktracker.model.InvitationStatus;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMember;
import com.research.tasktracker.service.ProjectService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @GetMapping
    public ResponseEntity<List<ProjectDto>> getAllProjects() {
        List<ProjectDto> projects = projectService.getAllProjects().stream()
                .map(ProjectDto::fromEntity)
                .collect(Collectors.toList());
        return ResponseEntity.ok(projects);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProjectDto> getProjectById(@PathVariable Long id) {
        try {
            return projectService.getProjectById(id)
                    .map(p -> ResponseEntity.ok(ProjectDto.fromEntity(p)))
                    .orElse(ResponseEntity.status(HttpStatus.NOT_FOUND).build());
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
    }

    @PostMapping
    public ResponseEntity<ProjectDto> createProject(@Valid @RequestBody ProjectDto projectDto) {
        Project project = new Project(projectDto.getName(), projectDto.getDescription());
        Project created = projectService.createProject(project);
        return ResponseEntity.status(HttpStatus.CREATED).body(ProjectDto.fromEntity(created));
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updateProject(@PathVariable Long id, @Valid @RequestBody ProjectDto projectDto) {
        try {
            Project projectDetails = new Project(projectDto.getName(), projectDto.getDescription());
            Project updated = projectService.updateProject(id, projectDetails);
            return ResponseEntity.ok(ProjectDto.fromEntity(updated));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteProject(@PathVariable Long id) {
        try {
            projectService.deleteProject(id);
            return ResponseEntity.noContent().build();
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @PostMapping("/{id}/members")
    public ResponseEntity<?> inviteMember(@PathVariable Long id, @Valid @RequestBody InviteMemberRequest request) {
        try {
            ProjectMember member = projectService.inviteMember(id, request.getUserEmail(), request.getRole());
            return ResponseEntity.status(HttpStatus.CREATED).body(ProjectMemberDto.fromEntity(member));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }

    @GetMapping("/{id}/members")
    public ResponseEntity<?> getProjectMembers(@PathVariable Long id) {
        try {
            List<ProjectMemberDto> members = projectService.getProjectMembers(id).stream()
                    .map(ProjectMemberDto::fromEntity)
                    .collect(Collectors.toList());
            return ResponseEntity.ok(members);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }

    @PatchMapping("/{id}/invitation")
    public ResponseEntity<?> respondToInvitation(@PathVariable Long id, @RequestParam InvitationStatus status) {
        try {
            ProjectMember updated = projectService.respondToInvitation(id, status);
            return ResponseEntity.ok(ProjectMemberDto.fromEntity(updated));
        } catch (IllegalStateException | IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }
}
