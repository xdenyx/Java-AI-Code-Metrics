package com.research.tasktracker.service;

import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskComment;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskCommentRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class SoftDeleteService {

    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final TaskCommentRepository commentRepository;
    private final ProjectService projectService;
    private final AuditService auditService;

    public SoftDeleteService(ProjectRepository projectRepository, TaskRepository taskRepository,
                             TaskCommentRepository commentRepository, ProjectService projectService, AuditService auditService) {
        this.projectRepository = projectRepository;
        this.taskRepository = taskRepository;
        this.commentRepository = commentRepository;
        this.projectService = projectService;
        this.auditService = auditService;
    }

    @Transactional
    public void softDeleteProject(Long projectId) {
        Project project = projectRepository.findActiveById(projectId)
                .orElseThrow(() -> new RuntimeException("Project not found with id: " + projectId));

        if (!isCurrentUserAdmin() && !projectService.isUserOwner(projectId, getCurrentUserEmail())) {
            throw new SecurityException("Unauthorized to soft-delete this project");
        }

        project.setDeletedAt(LocalDateTime.now());
        projectRepository.save(project);
        auditService.log("SOFT_DELETE", "Project", projectId, "Soft-deleted project " + projectId);
    }

    @Transactional
    public void restoreProject(Long projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new RuntimeException("Project not found with id: " + projectId));

        if (!isCurrentUserAdmin()) {
            throw new SecurityException("Only ADMINs can restore soft-deleted entities");
        }

        project.setDeletedAt(null);
        projectRepository.save(project);
        auditService.log("RESTORE", "Project", projectId, "Restored project " + projectId);
    }

    @Transactional
    public void softDeleteTask(Long taskId) {
        Task task = taskRepository.findActiveById(taskId)
                .orElseThrow(() -> new RuntimeException("Task not found with id: " + taskId));

        Long projectId = task.getProject() != null ? task.getProject().getId() : null;
        if (projectId != null && !isCurrentUserAdmin() && !projectService.isUserMaintainerOrOwner(projectId, getCurrentUserEmail())) {
            throw new SecurityException(
                    "Unauthorized to soft-delete this task");
        }

        task.setDeletedAt(LocalDateTime.now());
        taskRepository.save(task);
        auditService.log("SOFT_DELETE", "Task", taskId, "Soft-deleted task " + taskId);
    }

    @Transactional
    public void restoreTask(Long taskId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("Task not found with id: " + taskId));

        if (!isCurrentUserAdmin()) {
            throw new SecurityException("Only ADMINs can restore soft-deleted entities");
        }

        task.setDeletedAt(null);
        taskRepository.save(task);
        auditService.log("RESTORE", "Task", taskId, "Restored task " + taskId);
    }

    @Transactional
    public void softDeleteComment(Long commentId) {
        TaskComment comment = commentRepository.findActiveById(commentId)
                .orElseThrow(() -> new RuntimeException("Comment not found with id: " + commentId));

        String currentUser = getCurrentUserEmail();
        boolean isAdmin = isCurrentUserAdmin();
        if (!comment.getAuthorEmail().equals(currentUser) && !isAdmin) {
            throw new SecurityException("Unauthorized to soft-delete this comment");
        }

        comment.setDeletedAt(LocalDateTime.now());
        commentRepository.save(comment);
        auditService.log("SOFT_DELETE", "TaskComment", commentId, "Soft-deleted comment " + commentId);
    }

    @Transactional
    public void restoreComment(Long commentId) {
        TaskComment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new RuntimeException("Comment not found with id: " + commentId));

        if (!isCurrentUserAdmin()) {
            throw new SecurityException("Only ADMINs can restore soft-deleted entities");
        }

        comment.setDeletedAt(null);
        commentRepository.save(comment);
        auditService.log("RESTORE", "TaskComment", commentId, "Restored comment " + commentId);
    }

    private boolean isCurrentUserAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getAuthorities() != null) {
            return auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ADMIN"));
        }
        return false;
    }

    private String getCurrentUserEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getName() != null && !auth.getName().equals("anonymousUser")) {
            return auth.getName();
        }
        return "system@research.com";
    }
}
