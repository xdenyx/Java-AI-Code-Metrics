package com.research.tasktracker.service;

import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.repository.ProjectRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final AuditLogService auditLogService;

    @Autowired
    public ProjectService(ProjectRepository projectRepository, AuditLogService auditLogService) {
        this.projectRepository = projectRepository;
        this.auditLogService = auditLogService;
    }

    public ProjectResponse createProject(ProjectRequest request) {
        Project project = new Project(request.getName(), request.getDescription());
        Project saved = projectRepository.save(project);
        if (auditLogService != null) {
            auditLogService.record(
                    "Project",
                    saved.getId(),
                    AuditAction.CREATE,
                    "Created project name='" + saved.getName() + "'"
            );
        }
        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> getAllProjects() {
        List<Project> projects = projectRepository.findAll();
        List<ProjectResponse> responses = new ArrayList<>();
        for (Project project : projects) {
            responses.add(mapToResponse(project));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public ProjectResponse getProjectById(Long id) {
        Project project = findProjectEntityById(id);
        return mapToResponse(project);
    }

    public ProjectResponse updateProject(Long id, ProjectRequest request) {
        Project project = findProjectEntityById(id);
        String oldName = project.getName();
        String oldDescription = project.getDescription();
        project.setName(request.getName());
        project.setDescription(request.getDescription());
        Project updated = projectRepository.save(project);
        if (auditLogService != null) {
            auditLogService.record(
                    "Project",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Updated project name from '" + oldName + "' to '" + updated.getName()
                            + "', description from '" + oldDescription + "' to '" + updated.getDescription() + "'"
            );
        }
        return mapToResponse(updated);
    }

    public void deleteProject(Long id) {
        Project project = findProjectEntityById(id);
        List<Task> tasksToDelete = project.getTasks() != null ? new ArrayList<>(project.getTasks()) : new ArrayList<>();
        String projectName = project.getName();
        projectRepository.delete(project);
        if (auditLogService != null) {
            for (Task task : tasksToDelete) {
                auditLogService.record(
                        "Task",
                        task.getId(),
                        AuditAction.DELETE,
                        "Deleted task title='" + task.getTitle() + "' via project deletion id=" + id
                );
            }
            auditLogService.record(
                    "Project",
                    id,
                    AuditAction.DELETE,
                    "Deleted project name='" + projectName + "'"
            );
        }
    }

    @Transactional(readOnly = true)
    public Project findProjectEntityById(Long id) {
        return projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + id));
    }

    private ProjectResponse mapToResponse(Project project) {
        List<TaskResponse> taskResponses = new ArrayList<>();
        if (project.getTasks() != null) {
            for (Task task : project.getTasks()) {
                taskResponses.add(new TaskResponse(
                        task.getId(),
                        project.getId(),
                        task.getTitle(),
                        task.getDescription(),
                        task.getStatus(),
                        task.getDueDate(),
                        task.getAssigneeEmail()
                ));
            }
        }
        return new ProjectResponse(
                project.getId(),
                project.getName(),
                project.getDescription(),
                project.getCreatedAt(),
                taskResponses
        );
    }
}
