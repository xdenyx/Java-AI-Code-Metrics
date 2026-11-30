package com.research.tasktracker.service;

import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.mapper.DtoMapper;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.repository.ProjectRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class ProjectService {

    public static final String AUDIT_ENTITY_TYPE = "PROJECT";

    private final ProjectRepository projectRepository;

    private AuditLogService auditLogService;

    private MembershipService membershipService;

    public ProjectService(ProjectRepository projectRepository) {
        this.projectRepository = projectRepository;
    }

    @Autowired(required = false)
    public void setAuditLogService(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @Autowired(required = false)
    public void setMembershipService(MembershipService membershipService) {
        this.membershipService = membershipService;
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> findAll() {
        return DtoMapper.toProjectResponses(projectRepository.findAll());
    }

    @Transactional(readOnly = true)
    public ProjectResponse findById(Long id) {
        Project project = getProjectOrThrow(id);
        return DtoMapper.toProjectResponse(project);
    }

    public ProjectResponse create(ProjectRequest request) {
        Project project = new Project();
        project.setName(request.getName());
        project.setDescription(request.getDescription());
        Project saved = projectRepository.save(project);
        if (membershipService != null) {
            String creator = membershipService.currentUser();
            if (creator != null) {
                membershipService.addMember(saved, creator, ProjectRole.OWNER);
            }
        }
        recordAudit(saved.getId(), AuditAction.CREATE, "Project created: " + saved.getName());
        return DtoMapper.toProjectResponse(saved);
    }

    public ProjectResponse update(Long id, ProjectRequest request) {
        Project project = getProjectOrThrow(id);
        project.setName(request.getName());
        project.setDescription(request.getDescription());
        Project saved = projectRepository.save(project);
        recordAudit(saved.getId(), AuditAction.UPDATE, "Project updated: " + saved.getName());
        return DtoMapper.toProjectResponse(saved);
    }

    public void delete(Long id) {
        Project project = getProjectOrThrow(id);
        projectRepository.delete(project);
        recordAudit(id, AuditAction.DELETE, "Project deleted: " + project.getName());
    }

    @Transactional(readOnly = true)
    public Project getProjectOrThrow(Long id) {
        return projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + id));
    }

    private void recordAudit(Long entityId, AuditAction action, String details) {
        if (auditLogService != null) {
            auditLogService.record(AUDIT_ENTITY_TYPE, entityId, action, details);
        }
    }
}
