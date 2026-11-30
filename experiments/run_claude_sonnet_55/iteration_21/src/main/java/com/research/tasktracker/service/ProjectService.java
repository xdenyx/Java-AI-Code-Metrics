package com.research.tasktracker.service;

import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SlaPolicyRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskTemplateRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final AuditService auditService;
    private MembershipService membershipService;
    private SprintRepository sprintRepository;
    private LabelService labelService;
    private SlaPolicyRepository slaPolicyRepository;
    private TaskTemplateRepository taskTemplateRepository;
    private WebhookService webhookService;

    public ProjectService(ProjectRepository projectRepository, AuditService auditService) {
        this.projectRepository = projectRepository;
        this.auditService = auditService;
    }

    @Autowired(required = false)
    public void setMembershipService(MembershipService membershipService) {
        this.membershipService = membershipService;
    }

    @Autowired(required = false)
    public void setSprintRepository(SprintRepository sprintRepository) {
        this.sprintRepository = sprintRepository;
    }

    @Autowired(required = false)
    public void setLabelService(LabelService labelService) {
        this.labelService = labelService;
    }

    @Autowired(required = false)
    public void setSlaPolicyRepository(SlaPolicyRepository slaPolicyRepository) {
        this.slaPolicyRepository = slaPolicyRepository;
    }

    @Autowired(required = false)
    public void setTaskTemplateRepository(TaskTemplateRepository taskTemplateRepository) {
        this.taskTemplateRepository = taskTemplateRepository;
    }

    @Autowired(required = false)
    public void setWebhookService(WebhookService webhookService) {
        this.webhookService = webhookService;
    }

    @Transactional
    public ProjectResponse create(ProjectRequest request) {
        Project project = new Project();
        project.setName(request.getName());
        project.setDescription(request.getDescription());
        Project saved = projectRepository.save(project);
        auditService.record("Project", saved.getId(), "CREATE", "name=" + saved.getName());
        if (membershipService != null) {
            membershipService.addOwner(saved.getId(), auditService.currentPrincipal());
        }
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> findAll() {
        return findAll(false);
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> findAll(boolean includeDeleted) {
        if (includeDeleted) {
            SecurityUtil.requireAdmin("Only admins can include deleted records");
        }
        boolean filter = membershipService != null && !membershipService.isAdmin();
        String user = filter ? auditService.currentPrincipal() : null;
        List<ProjectResponse> result = new ArrayList<>();
        for (Project project : projectRepository.findAll()) {
            if (!includeDeleted && project.getDeletedAt() != null) {
                continue;
            }
            if (filter && !membershipService.canAccess(project.getId(), user, false)) {
                continue;
            }
            result.add(toResponse(project));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public ProjectResponse findById(Long id) {
        return toResponse(getEntity(id));
    }

    @Transactional(readOnly = true)
    public ProjectResponse findById(Long id, boolean includeDeleted) {
        if (includeDeleted) {
            SecurityUtil.requireAdmin("Only admins can include deleted records");
            return toResponse(getEntityIncludingDeleted(id));
        }
        return findById(id);
    }

    @Transactional
    public ProjectResponse update(Long id, ProjectRequest request) {
        Project project = getEntity(id);
        project.setName(request.getName());
        project.setDescription(request.getDescription());
        Project saved = projectRepository.save(project);
        auditService.record("Project", saved.getId(), "UPDATE", "name=" + saved.getName());
        return toResponse(saved);
    }

    /**
     * Soft-deletes (archives) a project. Its tasks become invisible with it.
     */
    @Transactional
    public ProjectResponse archive(Long id) {
        Project project = getEntity(id);
        if (membershipService != null) {
            membershipService.requireOwnerOrAdmin(id);
        }
        project.setDeletedAt(LocalDateTime.now());
        Project saved = projectRepository.save(project);
        auditService.record("Project", id, "ARCHIVE", "name=" + saved.getName());
        return toResponse(saved);
    }

    @Transactional
    public ProjectResponse restore(Long id) {
        SecurityUtil.requireAdmin("Only admins can restore deleted records");
        Project project = getEntityIncludingDeleted(id);
        if (project.getDeletedAt() == null) {
            throw new InvalidRequestException("Project is not deleted");
        }
        project.setDeletedAt(null);
        Project saved = projectRepository.save(project);
        auditService.record("Project", id, "RESTORE", "name=" + saved.getName());
        return toResponse(saved);
    }

    @Transactional
    public void delete(Long id) {
        Project project = getEntityIncludingDeleted(id);
        String name = project.getName();
        projectRepository.delete(project);
        if (membershipService != null) {
            membershipService.removeAllForProject(id);
        }
        if (sprintRepository != null) {
            sprintRepository.deleteByProjectId(id);
        }
        if (labelService != null) {
            labelService.removeAllForProject(id);
        }
        if (slaPolicyRepository != null) {
            slaPolicyRepository.deleteByProjectId(id);
        }
        if (taskTemplateRepository != null) {
            taskTemplateRepository.deleteByProjectId(id);
        }
        if (webhookService != null) {
            webhookService.removeAllForProject(id);
        }
        auditService.record("Project", id, "DELETE", "name=" + name);
    }

    public Project getEntity(Long id) {
        Project project = getEntityIncludingDeleted(id);
        if (project.getDeletedAt() != null) {
            throw new ResourceNotFoundException("Project not found with id " + id);
        }
        return project;
    }

    public Project getEntityIncludingDeleted(Long id) {
        return projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id " + id));
    }

    private ProjectResponse toResponse(Project project) {
        ProjectResponse r = new ProjectResponse(project.getId(), project.getName(),
                project.getDescription(), project.getCreatedAt());
        r.setDeletedAt(project.getDeletedAt());
        return r;
    }
}
