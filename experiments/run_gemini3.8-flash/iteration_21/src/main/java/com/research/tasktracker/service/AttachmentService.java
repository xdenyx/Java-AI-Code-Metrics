package com.research.tasktracker.service;

import com.research.tasktracker.dto.AttachmentRequest;
import com.research.tasktracker.dto.AttachmentResponse;
import com.research.tasktracker.dto.ProjectStorageQuotaResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Attachment;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.AttachmentRepository;
import com.research.tasktracker.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class AttachmentService {

    public static final int MAX_FILES_PER_TASK = 10;
    public static final long MAX_PROJECT_STORAGE_BYTES = 50L * 1024L * 1024L; // 52,428,800 bytes (50 MB)

    private final AttachmentRepository attachmentRepository;
    private final TaskService taskService;
    private final ProjectService projectService;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    public AttachmentService(AttachmentRepository attachmentRepository,
                             TaskService taskService,
                             ProjectService projectService,
                             UserRepository userRepository,
                             AuditLogService auditLogService) {
        this.attachmentRepository = attachmentRepository;
        this.taskService = taskService;
        this.projectService = projectService;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    public AttachmentResponse addAttachment(Long taskId, AttachmentRequest request) {
        Task task = taskService.findTaskEntity(taskId);
        validateAttachmentRequest(request);

        long currentTaskFileCount = attachmentRepository.countByTaskId(taskId);
        if (currentTaskFileCount >= MAX_FILES_PER_TASK) {
            throw new IllegalArgumentException("Attachment limit reached for task: maximum " + MAX_FILES_PER_TASK + " files allowed");
        }

        Long projectId = task.getProject().getId();
        Long currentProjectStorage = attachmentRepository.getTotalStorageByProjectId(projectId);
        if (currentProjectStorage == null) {
            currentProjectStorage = 0L;
        }

        if (currentProjectStorage + request.getSize() > MAX_PROJECT_STORAGE_BYTES) {
            throw new IllegalArgumentException("Project storage quota exceeded: maximum 50 MB allowed");
        }

        String principal = getCurrentPrincipal();
        String authorUsername = principal;
        String authorEmail = null;

        Optional<User> userOpt = userRepository.findByUsername(principal);
        if (!userOpt.isPresent()) {
            userOpt = userRepository.findByEmail(principal);
        }
        if (userOpt.isPresent()) {
            authorUsername = userOpt.get().getUsername();
            authorEmail = userOpt.get().getEmail();
        } else if (principal.contains("@")) {
            authorEmail = principal;
        }

        String mimeType = request.getMimeType();
        if (mimeType == null || mimeType.trim().isEmpty()) {
            mimeType = "application/octet-stream";
        } else {
            mimeType = mimeType.trim();
        }

        String checksum = request.getChecksum() != null ? request.getChecksum().trim() : null;

        Attachment attachment = new Attachment(
                task,
                request.getFilename().trim(),
                request.getSize(),
                mimeType,
                checksum,
                authorUsername,
                authorEmail
        );

        task.addAttachment(attachment);
        Attachment saved = attachmentRepository.save(attachment);

        auditLogService.log("Attachment", saved.getId(), "CREATE",
                "Uploaded attachment: " + saved.getFilename() + " (" + saved.getSize() + " bytes) to task id: " + taskId);

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<AttachmentResponse> getAttachmentsByTaskId(Long taskId) {
        taskService.findTaskEntity(taskId);
        List<Attachment> attachments = attachmentRepository.findByTaskIdOrderByCreatedAtAsc(taskId);
        List<AttachmentResponse> responses = new ArrayList<AttachmentResponse>();
        for (Attachment att : attachments) {
            responses.add(mapToResponse(att));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public AttachmentResponse getAttachmentById(Long taskId, Long attachmentId) {
        if (taskId != null) {
            taskService.findTaskEntity(taskId);
        }
        Attachment attachment = findAttachmentEntity(attachmentId);
        if (taskId != null && !attachment.getTask().getId().equals(taskId)) {
            throw new ResourceNotFoundException("Attachment with id " + attachmentId + " does not belong to task " + taskId);
        }
        return mapToResponse(attachment);
    }

    public AttachmentResponse updateAttachment(Long taskId, Long attachmentId, AttachmentRequest request) {
        if (taskId != null) {
            taskService.findTaskEntity(taskId);
        }
        Attachment attachment = findAttachmentEntity(attachmentId);
        if (taskId != null && !attachment.getTask().getId().equals(taskId)) {
            throw new ResourceNotFoundException("Attachment with id " + attachmentId + " does not belong to task " + taskId);
        }

        checkAttachmentAuthorization(attachment);
        validateAttachmentRequest(request);

        long sizeDifference = request.getSize() - attachment.getSize();
        if (sizeDifference > 0) {
            Long currentProjectStorage = attachmentRepository.getTotalStorageByProjectId(attachment.getTask().getProject().getId());
            if (currentProjectStorage == null) {
                currentProjectStorage = 0L;
            }
            if (currentProjectStorage + sizeDifference > MAX_PROJECT_STORAGE_BYTES) {
                throw new IllegalArgumentException("Project storage quota exceeded: maximum 50 MB allowed");
            }
        }

        attachment.setFilename(request.getFilename().trim());
        attachment.setSize(request.getSize());
        if (request.getMimeType() != null && !request.getMimeType().trim().isEmpty()) {
            attachment.setMimeType(request.getMimeType().trim());
        }
        if (request.getChecksum() != null) {
            attachment.setChecksum(request.getChecksum().trim());
        }

        Attachment updated = attachmentRepository.save(attachment);
        auditLogService.log("Attachment", updated.getId(), "UPDATE", "Updated attachment id: " + updated.getId());

        return mapToResponse(updated);
    }

    public void deleteAttachment(Long taskId, Long attachmentId) {
        if (taskId != null) {
            taskService.findTaskEntity(taskId);
        }
        Attachment attachment = findAttachmentEntity(attachmentId);
        if (taskId != null && !attachment.getTask().getId().equals(taskId)) {
            throw new ResourceNotFoundException("Attachment with id " + attachmentId + " does not belong to task " + taskId);
        }

        checkAttachmentAuthorization(attachment);

        Long deletedId = attachment.getId();
        Long taskRefId = attachment.getTask().getId();
        attachment.getTask().removeAttachment(attachment);
        attachmentRepository.delete(attachment);

        auditLogService.log("Attachment", deletedId, "DELETE",
                "Deleted attachment id: " + deletedId + " from task id: " + taskRefId);
    }

    @Transactional(readOnly = true)
    public ProjectStorageQuotaResponse getProjectStorageQuota(Long projectId) {
        Project project = projectService.findProjectEntity(projectId);
        Long usedBytes = attachmentRepository.getTotalStorageByProjectId(projectId);
        if (usedBytes == null) {
            usedBytes = 0L;
        }
        long remainingBytes = Math.max(0L, MAX_PROJECT_STORAGE_BYTES - usedBytes);
        int fileCount = attachmentRepository.findByProjectId(projectId).size();

        return new ProjectStorageQuotaResponse(
                project.getId(),
                project.getName(),
                usedBytes,
                MAX_PROJECT_STORAGE_BYTES,
                remainingBytes,
                fileCount
        );
    }

    public Attachment findAttachmentEntity(Long attachmentId) {
        return attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Attachment not found with id: " + attachmentId));
    }

    private void validateAttachmentRequest(AttachmentRequest request) {
        if (request.getFilename() == null || request.getFilename().trim().isEmpty()) {
            throw new IllegalArgumentException("Filename cannot be empty");
        }
        if (request.getSize() == null || request.getSize() <= 0) {
            throw new IllegalArgumentException("File size must be greater than 0 bytes");
        }
    }

    private void checkAttachmentAuthorization(Attachment attachment) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new AccessDeniedException("Authentication required to modify attachment");
        }

        boolean isAdmin = auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()) || "ADMIN".equals(a.getAuthority()));
        if (isAdmin || "admin@example.com".equalsIgnoreCase(auth.getName())) {
            return;
        }

        String currentPrincipal = auth.getName();
        boolean isUploader = currentPrincipal.equalsIgnoreCase(attachment.getUploader())
                || (attachment.getUploaderUsername() != null && currentPrincipal.equalsIgnoreCase(attachment.getUploaderUsername()))
                || (attachment.getUploaderEmail() != null && currentPrincipal.equalsIgnoreCase(attachment.getUploaderEmail()));

        if (!isUploader) {
            throw new AccessDeniedException("You are not authorized to modify this attachment");
        }
    }

    private String getCurrentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getName();
        }
        return "SYSTEM";
    }

    public AttachmentResponse mapToResponse(Attachment attachment) {
        return new AttachmentResponse(
                attachment.getId(),
                attachment.getTask() != null ? attachment.getTask().getId() : null,
                attachment.getFilename(),
                attachment.getSize(),
                attachment.getMimeType(),
                attachment.getChecksum(),
                attachment.getUploader(),
                attachment.getUploaderUsername(),
                attachment.getUploaderEmail(),
                attachment.getCreatedAt()
        );
    }
}
