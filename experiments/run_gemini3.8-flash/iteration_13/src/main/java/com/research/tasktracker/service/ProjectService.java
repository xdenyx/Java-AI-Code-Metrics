package com.research.tasktracker.service;

import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.repository.ProjectRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final AuditLogService auditLogService;

    public ProjectService(ProjectRepository projectRepository, AuditLogService auditLogService) {
        this.projectRepository = projectRepository;
        this.auditLogService = auditLogService;
    }

    public ProjectResponse createProject(ProjectRequest request) {
        Project project = new Project();
        project.setName(request.getName());
        project.setDescription(request.getDescription());
        Project saved = projectRepository.save(project);
        auditLogService.log("Project", saved.getId(), "CREATE", "Created project: " + saved.getName());
        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> getAllProjects() {
        List<Project> projects = projectRepository.findAll();
        List<ProjectResponse> responses = new ArrayList<ProjectResponse>();
        for (Project project : projects) {
            responses.add(mapToResponse(project));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public ProjectResponse getProjectById(Long id) {
        Project project = findProjectEntity(id);
        return mapToResponse(project);
    }

    public ProjectResponse updateProject(Long id, ProjectRequest request) {
        Project project = findProjectEntity(id);
        project.setName(request.getName());
        project.setDescription(request.getDescription());
        Project updated = projectRepository.save(project);
        auditLogService.log("Project", updated.getId(), "UPDATE", "Updated project: " + updated.getName());
        return mapToResponse(updated);
    }

    public void deleteProject(Long id) {
        Project project = findProjectEntity(id);
        Long projectId = project.getId();
        String projectName = project.getName();

        for (Task task : project.getTasks()) {
            task.setSprint(null);
            for (Label label : new ArrayList<Label>(task.getLabels())) {
                task.removeLabel(label);
            }
            for (Task blocker : new ArrayList<Task>(task.getBlockers())) {
                task.removeBlocker(blocker);
            }
            for (Task blocked : new ArrayList<Task>(task.getBlockedTasks())) {
                blocked.removeBlocker(task);
            }
        }

        for (Label label : new ArrayList<Label>(project.getLabels())) {
            for (Task task : new ArrayList<Task>(label.getTasks())) {
                task.removeLabel(label);
            }
        }

        projectRepository.delete(project);
        auditLogService.log("Project", projectId, "DELETE", "Deleted project: " + projectName);
    }

    public Project findProjectEntity(Long id) {
        return projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + id));
    }

    public ProjectResponse mapToResponse(Project project) {
        int taskCount = project.getTasks() != null ? project.getTasks().size() : 0;
        return new ProjectResponse(
                project.getId(),
                project.getName(),
                project.getDescription(),
                project.getCreatedAt(),
                taskCount
        );
    }
}
