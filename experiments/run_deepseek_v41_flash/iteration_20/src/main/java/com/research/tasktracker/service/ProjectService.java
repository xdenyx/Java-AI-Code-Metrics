package com.research.tasktracker.service;

import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.exception.ForbiddenOperationException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.mapper.DtoMapper;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskComment;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskCommentRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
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

    private TaskRepository taskRepository;

    private TaskCommentRepository commentRepository;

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

    @Autowired(required = false)
    public void setTaskRepository(TaskRepository taskRepository) {
        this.taskRepository = taskRepository;
    }

    @Autowired(required = false)
    public void setCommentRepository(TaskCommentRepository commentRepository) {
        this.commentRepository = commentRepository;
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> findAll() {
        return findAll(false);
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> findAll(boolean includeDeleted) {
        if (includeDeleted) {
            requireAdmin();
            return DtoMapper.toProjectResponses(projectRepository.findAllIncludingDeleted());
        }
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
        if (taskRepository != null) {
            List<Task> tasks = taskRepository.findByProjectId(id);
            for (Task task : tasks) {
                if (commentRepository != null) {
                    List<TaskComment> comments =
                            commentRepository.findByTaskIdOrderByCreatedAtAsc(task.getId());
                    for (TaskComment comment : comments) {
                        commentRepository.delete(comment);
                    }
                }
                taskRepository.delete(task);
            }
            // Ensure the soft-deletes for tasks and their comments are actually
            // executed against the database before the parent project is removed.
            taskRepository.flush();
        }
        projectRepository.delete(project);
        recordAudit(id, AuditAction.DELETE, "Project deleted: " + project.getName());
    }

    public ProjectResponse restore(Long id) {
        requireAdmin();
        projectRepository.findByIdIncludingDeleted(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + id));
        projectRepository.restoreById(id);
        Project restored = projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + id));
        recordAudit(id, AuditAction.UPDATE, "Project restored: " + restored.getName());
        return DtoMapper.toProjectResponse(restored);
    }

    @Transactional(readOnly = true)
    public Project getProjectOrThrow(Long id) {
        return projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + id));
    }

    private void requireAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            throw new ForbiddenOperationException("Authentication is required");
        }
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            if ("ROLE_ADMIN".equals(authority.getAuthority())) {
                return;
            }
        }
        throw new ForbiddenOperationException("Only ADMINs may perform this operation");
    }

    private void recordAudit(Long entityId, AuditAction action, String details) {
        if (auditLogService != null) {
            auditLogService.record(AUDIT_ENTITY_TYPE, entityId, action, details);
        }
    }
}
