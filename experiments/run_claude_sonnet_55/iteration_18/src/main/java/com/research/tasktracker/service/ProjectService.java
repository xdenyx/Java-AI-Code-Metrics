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
        boolean filter = membershipService != null && !membershipService.isAdmin();
        String user = filter ? auditService.currentPrincipal() : null;
        List<ProjectResponse> result = new ArrayList<>();
        for (Project project : projectRepository.findAll()) {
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

    @Transactional
    public ProjectResponse update(Long id, ProjectRequest request) {
        Project project = getEntity(id);
        project.setName(request.getName());
        project.setDescription(request.getDescription());
        Project saved = projectRepository.save(project);
        auditService.record("Project", saved.getId(), "UPDATE", "name=" + saved.getName());
        return toResponse(saved);
    }

    @Transactional
    public void delete(Long id) {
        Project project = getEntity(id);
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
        auditService.record("Project", id, "DELETE", "name=" + name);
    }

    public Project getEntity(Long id) {
        return projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id " + id));
    }

    private ProjectResponse toResponse(Project project) {
        return new ProjectResponse(project.getId(), project.getName(),
                project.getDescription(), project.getCreatedAt());
    }
}
