package com.research.tasktracker.service;

import com.research.tasktracker.dto.ProjectStorageSummaryResponse;
import com.research.tasktracker.dto.TaskAttachmentRequest;
import com.research.tasktracker.dto.TaskAttachmentResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.exception.StorageQuotaExceededException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskAttachment;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.TaskAttachmentRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TaskAttachmentService {

    public static final int MAX_ATTACHMENTS_PER_TASK = 10;
    public static final long MAX_PROJECT_STORAGE_BYTES = 50L * 1024L * 1024L;

    private final TaskAttachmentRepository taskAttachmentRepository;
    private final TaskRepository taskRepository;
    private final ProjectService projectService;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    @Autowired
    public TaskAttachmentService(
            TaskAttachmentRepository taskAttachmentRepository,
            TaskRepository taskRepository,
            ProjectService projectService,
            UserRepository userRepository,
            AuditLogService auditLogService) {
        this.taskAttachmentRepository = taskAttachmentRepository;
        this.taskRepository = taskRepository;
        this.projectService = projectService;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    public TaskAttachmentResponse addAttachment(Long taskId, TaskAttachmentRequest request, String uploader) {
        if (uploader == null || uploader.trim().isEmpty()) {
            throw new IllegalArgumentException("Uploader is required");
        }
        validateAttachmentRequest(request);

        Task task = findTaskById(taskId);
        Long projectId = task.getProject() != null ? task.getProject().getId() : null;
        if (projectId == null) {
            throw new IllegalStateException("Task must belong to a project");
        }

        long currentTaskCount = taskAttachmentRepository.countByTaskId(taskId);
        if (currentTaskCount >= MAX_ATTACHMENTS_PER_TASK) {
            throw new StorageQuotaExceededException(
                    "Task " + taskId + " has reached the maximum attachment limit of "
                            + MAX_ATTACHMENTS_PER_TASK + " files"
            );
        }

        Long currentUsedObj = taskAttachmentRepository.sumSizeByProjectId(projectId);
        long currentProjectBytes = currentUsedObj != null ? currentUsedObj : 0L;
        long requestedSize = request.getSize();
        if (requestedSize > MAX_PROJECT_STORAGE_BYTES - currentProjectBytes) {
            throw new StorageQuotaExceededException(
                    "Project " + projectId + " storage quota of "
                            + MAX_PROJECT_STORAGE_BYTES + " bytes (50 MB) exceeded"
            );
        }

        String normalizedUploader = uploader.trim();
        String uploaderName = resolveUploaderName(normalizedUploader);

        TaskAttachment attachment = new TaskAttachment(
                task,
                request.getFilename().trim(),
                requestedSize,
                request.getMimeType().trim(),
                request.getChecksum().trim(),
                normalizedUploader,
                uploaderName
        );
        TaskAttachment saved = taskAttachmentRepository.save(attachment);
        if (task.getAttachments() != null) {
            task.getAttachments().add(saved);
        }

        if (auditLogService != null) {
            auditLogService.record(
                    "TaskAttachment",
                    saved.getId(),
                    AuditAction.CREATE,
                    "Added attachment '" + saved.getFilename() + "' (" + saved.getSize()
                            + " bytes, mimeType=" + saved.getMimeType() + ") on taskId=" + task.getId()
                            + " by '" + saved.getUploader() + "'"
            );
        }

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<TaskAttachmentResponse> getAttachmentsByTaskId(Long taskId) {
        findTaskById(taskId);
        List<TaskAttachment> attachments = taskAttachmentRepository.findByTaskIdOrderByUploadedAtDescIdDesc(taskId);
        List<TaskAttachmentResponse> responses = new ArrayList<>();
        for (TaskAttachment attachment : attachments) {
            responses.add(mapToResponse(attachment));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public TaskAttachmentResponse getAttachmentById(Long taskId, Long attachmentId) {
        findTaskById(taskId);
        TaskAttachment attachment = findAttachmentByIdAndTaskId(attachmentId, taskId);
        return mapToResponse(attachment);
    }

    @Transactional(readOnly = true)
    public List<TaskAttachmentResponse> getAttachmentsByProjectId(Long projectId) {
        projectService.findProjectEntityById(projectId);
        List<TaskAttachment> attachments = taskAttachmentRepository.findByTaskProjectIdOrderByUploadedAtDescIdDesc(projectId);
        List<TaskAttachmentResponse> responses = new ArrayList<>();
        for (TaskAttachment attachment : attachments) {
            responses.add(mapToResponse(attachment));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public ProjectStorageSummaryResponse getProjectStorageSummary(Long projectId) {
        Project project = projectService.findProjectEntityById(projectId);
        long totalCount = taskAttachmentRepository.countByTaskProjectId(projectId);
        Long usedObj = taskAttachmentRepository.sumSizeByProjectId(projectId);
        long totalUsedBytes = usedObj != null ? usedObj : 0L;
        long remainingBytes = Math.max(0L, MAX_PROJECT_STORAGE_BYTES - totalUsedBytes);
        return new ProjectStorageSummaryResponse(
                project.getId(),
                project.getName(),
                totalCount,
                totalUsedBytes,
                MAX_PROJECT_STORAGE_BYTES,
                remainingBytes,
                MAX_ATTACHMENTS_PER_TASK
        );
    }

    public void deleteAttachment(Long taskId, Long attachmentId, String requesterEmail, boolean isAdmin) {
        Task task = findTaskById(taskId);
        TaskAttachment attachment = findAttachmentByIdAndTaskId(attachmentId, taskId);

        if (!isAdmin && (requesterEmail == null || !attachment.getUploader().equalsIgnoreCase(requesterEmail.trim()))) {
            throw new AccessDeniedException("Access denied");
        }

        if (task.getAttachments() != null) {
            task.getAttachments().removeIf(a -> Objects.equals(a.getId(), attachmentId));
        }
        String filename = attachment.getFilename();
        taskAttachmentRepository.delete(attachment);

        if (auditLogService != null) {
            auditLogService.record(
                    "TaskAttachment",
                    attachmentId,
                    AuditAction.DELETE,
                    "Deleted attachment id=" + attachmentId + " filename='" + filename
                            + "' on taskId=" + task.getId()
            );
        }
    }

    private void validateAttachmentRequest(TaskAttachmentRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Attachment request is required");
        }
        if (request.getFilename() == null || request.getFilename().trim().isEmpty()) {
            throw new IllegalArgumentException("Filename is required");
        }
        if (request.getFilename().trim().length() > 255) {
            throw new IllegalArgumentException("Filename must not exceed 255 characters");
        }
        if (request.getSize() == null || request.getSize() <= 0L) {
            throw new IllegalArgumentException("File size must be greater than 0");
        }
        if (request.getMimeType() == null || request.getMimeType().trim().isEmpty()) {
            throw new IllegalArgumentException("MIME type is required");
        }
        if (request.getMimeType().trim().length() > 150) {
            throw new IllegalArgumentException("MIME type must not exceed 150 characters");
        }
        if (request.getChecksum() == null || request.getChecksum().trim().isEmpty()) {
            throw new IllegalArgumentException("Checksum is required");
        }
        if (request.getChecksum().trim().length() > 128) {
            throw new IllegalArgumentException("Checksum must not exceed 128 characters");
        }
    }

    private String resolveUploaderName(String uploaderEmail) {
        if (userRepository == null) {
            return uploaderEmail;
        }
        return userRepository.findByEmailIgnoreCase(uploaderEmail)
                .map(User::getName)
                .filter(name -> name != null && !name.trim().isEmpty())
                .orElse(uploaderEmail);
    }

    private Task findTaskById(Long taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));
    }

    private TaskAttachment findAttachmentByIdAndTaskId(Long attachmentId, Long taskId) {
        return taskAttachmentRepository.findByIdAndTaskId(attachmentId, taskId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Attachment not found with id: " + attachmentId + " for task id: " + taskId));
    }

    private TaskAttachmentResponse mapToResponse(TaskAttachment attachment) {
        Long taskId = attachment.getTask() != null ? attachment.getTask().getId() : null;
        Long projectId = (attachment.getTask() != null && attachment.getTask().getProject() != null)
                ? attachment.getTask().getProject().getId()
                : null;
        return new TaskAttachmentResponse(
                attachment.getId(),
                taskId,
                projectId,
                attachment.getFilename(),
                attachment.getSize(),
                attachment.getMimeType(),
                attachment.getChecksum(),
                attachment.getUploader(),
                attachment.getUploaderName(),
                attachment.getUploadedAt()
        );
    }
}
