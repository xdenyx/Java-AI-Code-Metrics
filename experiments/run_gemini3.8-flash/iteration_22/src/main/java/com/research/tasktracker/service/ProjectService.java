package com.research.tasktracker.service;

import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.RecurringTaskTemplate;
import com.research.tasktracker.model.SlaPolicy;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.User;
import com.research.tasktracker.model.WebhookSubscription;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final AuditLogService auditLogService;
    private final UserRepository userRepository;

    public ProjectService(ProjectRepository projectRepository,
                          AuditLogService auditLogService,
                          UserRepository userRepository) {
        this.projectRepository = projectRepository;
        this.auditLogService = auditLogService;
        this.userRepository = userRepository;
    }

    public ProjectResponse createProject(ProjectRequest request) {
        Project project = new Project();
        project.setName(request.getName());
        project.setDescription(request.getDescription());

        String owner = request.getOwnerEmail();
        if (owner == null || owner.trim().isEmpty()) {
            String principal = getCurrentPrincipal();
            if (principal.contains("@")) {
                owner = principal;
            } else {
                Optional<User> u = userRepository.findByUsername(principal);
                if (u.isPresent() && u.get().getEmail() != null && !u.get().getEmail().trim().isEmpty()) {
                    owner = u.get().getEmail();
                } else {
                    owner = "admin@example.com";
                }
            }
        }
        project.setOwnerEmail(owner.trim());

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
        if (request.getOwnerEmail() != null && !request.getOwnerEmail().trim().isEmpty()) {
            project.setOwnerEmail(request.getOwnerEmail().trim());
        }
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
            task.setRecurringTemplate(null);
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

        for (SlaPolicy policy : new ArrayList<SlaPolicy>(project.getSlaPolicies())) {
            project.removeSlaPolicy(policy);
        }

        for (RecurringTaskTemplate template : new ArrayList<RecurringTaskTemplate>(project.getRecurringTaskTemplates())) {
            project.removeRecurringTaskTemplate(template);
        }

        for (WebhookSubscription ws : new ArrayList<WebhookSubscription>(project.getWebhooks())) {
            project.removeWebhook(ws);
        }

        projectRepository.delete(project);
        auditLogService.log("Project", projectId, "DELETE", "Deleted project: " + projectName);
    }

    public Project findProjectEntity(Long id) {
        return projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + id));
    }

    private String getCurrentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getName();
        }
        return "SYSTEM";
    }

    public ProjectResponse mapToResponse(Project project) {
        int taskCount = project.getTasks() != null ? project.getTasks().size() : 0;
        ProjectResponse response = new ProjectResponse(
                project.getId(),
                project.getName(),
                project.getDescription(),
                project.getCreatedAt(),
                taskCount
        );
        response.setOwnerEmail(project.getOwnerEmail());
        return response;
    }
}
