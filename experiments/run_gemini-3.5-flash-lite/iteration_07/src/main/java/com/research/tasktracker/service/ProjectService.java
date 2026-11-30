package com.research.tasktracker.service;

import com.research.tasktracker.model.Project;
import com.research.tasktracker.repository.ProjectRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final AuditService auditService;

    public ProjectService(ProjectRepository projectRepository, AuditService auditService) {
        this.projectRepository = projectRepository;
        this.auditService = auditService;
    }

    public List<Project> getAllProjects() {
        return projectRepository.findAll();
    }

    public Optional<Project> getProjectById(Long id) {
        return projectRepository.findById(id);
    }

    public Project createProject(Project project) {
        Project saved = projectRepository.save(project);
        auditService.log("CREATE", "Project", saved.getId(), "Created project: " + saved.getName());
        return saved;
    }

    public Project updateProject(Long id, Project projectDetails) {
        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Project not found with id: " + id));
        project.setName(projectDetails.getName());
        project.setDescription(projectDetails.getDescription());
        Project updated = projectRepository.save(project);
        auditService.log("UPDATE", "Project", updated.getId(), "Updated project: " + updated.getName());
        return updated;
    }

    public void deleteProject(Long id) {
        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Project not found with id: " + id));
        projectRepository.delete(project);
        auditService.log("DELETE", "Project", id, "Deleted project with id: " + id);
    }
}
