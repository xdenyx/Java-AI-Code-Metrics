package com.research.tasktracker.service;

import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskAttachment;
import com.research.tasktracker.repository.TaskAttachmentRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class TaskAttachmentService {

    private final TaskAttachmentRepository attachmentRepository;
    private final TaskRepository taskRepository;
    private final ProjectService projectService;
    private final AuditService auditService;

    private static final int MAX_FILES_PER_TASK = 10;
    private static final long MAX_PROJECT_STORAGE_BYTES = 50L * 1024L * 1024L; // 50 MB

    public TaskAttachmentService(TaskAttachmentRepository attachmentRepository, TaskRepository taskRepository,
                                 ProjectService projectService, AuditService auditService) {
        this.attachmentRepository = attachmentRepository;
        this.taskRepository = taskRepository;
        this.projectService = projectService;
        this.auditService = auditService;
    }

    public List<TaskAttachment> getAttachmentsByTaskId(Long taskId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("Task not found with id: " + taskId));
        if (task.getProject() != null) {
            validateProjectMembership(task.getProject().getId());
        }
        return attachmentRepository.findByTaskId(taskId);
    }

    public TaskAttachment addAttachment(Long taskId, String filename, long fileSize, String mimeType, String checksum) {
        if (fileSize <= 0) {
            throw new IllegalArgumentException("File size must be greater than zero");
        }

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("Task not found with id: " + taskId));

        Project project = task.getProject();
        if (project != null) {
            validateProjectMembership(project.getId());

            // Check per-task limit (max 10 files)
            List<TaskAttachment> taskAttachments = attachmentRepository.findByTaskId(taskId);
            if (taskAttachments.size() >= MAX_FILES_PER_TASK) {
                throw new IllegalStateException("Task has reached the maximum limit of " + MAX_FILES_PER_TASK + " attachments");
            }

            // Check per-project storage quota (max 50 MB)
            long currentProjectStorage = 0;
            List<Task> projectTasks = project.getTasks();
            if (projectTasks != null) {
                for (Task pt : projectTasks) {
                    List<TaskAttachment> ptAttachments = attachmentRepository.findByTaskId(pt.getId());
                    for (TaskAttachment att : ptAttachments) {
                        currentProjectStorage += att.getFileSize();
                    }
                }
            }

            if (currentProjectStorage + fileSize > MAX_PROJECT_STORAGE_BYTES) {
                throw new IllegalStateException("Project has reached its 50 MB storage quota limit");
            }
        }

        String uploaderEmail = getCurrentUserEmail();
        TaskAttachment attachment = new TaskAttachment(task, filename, fileSize, mimeType, checksum, uploaderEmail);
        TaskAttachment saved = attachmentRepository.save(attachment);

        auditService.log("CREATE", "TaskAttachment", saved.getId(), "Added attachment " + filename + " to task " + taskId);
        return saved;
    }

    public void deleteAttachment(Long attachmentId) {
        TaskAttachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new RuntimeException("Attachment not found with id: " + attachmentId));

        if (attachment.getTask() != null && attachment.getTask().getProject() != null) {
            validateProjectMembership(attachment.getTask().getProject().getId());
        }

        String currentUser = getCurrentUserEmail();
        boolean isAdmin = isCurrentUserAdmin();
        boolean isUploader = attachment.getUploaderEmail().equals(currentUser);

        if (!isUploader && !isAdmin) {
            throw new SecurityException("Unauthorized to delete this attachment");
        }

        attachmentRepository.delete(attachment);
        auditService.log("DELETE", "TaskAttachment", attachmentId, "Deleted attachment with id: " + attachmentId);
    }

    private void validateProjectMembership(Long projectId) {
        if (isCurrentUserAdmin()) {
            return;
        }
        String email = getCurrentUserEmail();
        if (!projectService.isUserMemberOfProject(projectId, email)) {
            throw new SecurityException("User is not an accepted member of this project");
        }
    }

    private String getCurrentUserEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getName() != null && !auth.getName().equals("anonymousUser")) {
            return auth.getName();
        }
        return "system@research.com";
    }

    private boolean isCurrentUserAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getAuthorities() != null) {
            return auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ADMIN"));
        }
        return false;
    }
}
