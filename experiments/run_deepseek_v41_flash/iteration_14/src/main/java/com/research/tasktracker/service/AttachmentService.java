package com.research.tasktracker.service;

import com.research.tasktracker.dto.AttachmentRequest;
import com.research.tasktracker.dto.AttachmentResponse;
import com.research.tasktracker.dto.AttachmentUsageResponse;
import com.research.tasktracker.exception.ForbiddenOperationException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Attachment;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.repository.AttachmentRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class AttachmentService {

    public static final int MAX_FILES_PER_TASK = 10;
    public static final long MAX_PROJECT_STORAGE_BYTES = 50L * 1024L * 1024L;

    private final AttachmentRepository attachmentRepository;
    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;

    public AttachmentService(AttachmentRepository attachmentRepository,
                             TaskRepository taskRepository,
                             ProjectRepository projectRepository) {
        this.attachmentRepository = attachmentRepository;
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
    }

    @Transactional
    public AttachmentResponse create(Long taskId, AttachmentRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Attachment request must not be null");
        }
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found: " + taskId));
        if (task.getProject() == null || task.getProject().getId() == null) {
            throw new ResourceNotFoundException("Project not found for task: " + taskId);
        }
        Long projectId = task.getProject().getId();
        String uploader = currentUserEmail();
        if (uploader == null || uploader.isBlank()) {
            throw new ForbiddenOperationException("Authentication required to upload attachments");
        }
        if (request.getSizeBytes() <= 0) {
            throw new IllegalArgumentException("Attachment size must be positive");
        }
        long existingCount = attachmentRepository.countByTaskId(taskId);
        if (existingCount >= MAX_FILES_PER_TASK) {
            throw new IllegalArgumentException("Task attachment limit reached (max " + MAX_FILES_PER_TASK + " files)");
        }
        Long used = attachmentRepository.sumSizeBytesByProjectId(projectId);
        long usedBytes = used == null ? 0L : used;
        if (usedBytes + request.getSizeBytes() > MAX_PROJECT_STORAGE_BYTES) {
            throw new IllegalArgumentException("Project storage quota exceeded (max 50 MB)");
        }
        Attachment attachment = new Attachment();
        attachment.setTaskId(taskId);
        attachment.setProjectId(projectId);
        attachment.setFilename(request.getFilename());
        attachment.setSizeBytes(request.getSizeBytes());
        attachment.setMimeType(request.getMimeType());
        attachment.setChecksum(request.getChecksum());
        attachment.setUploaderEmail(uploader);
        attachment.setCreatedAt(LocalDateTime.now());
        Attachment saved = attachmentRepository.save(attachment);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<AttachmentResponse> findByTask(Long taskId) {
        taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found: " + taskId));
        return attachmentRepository.findByTaskIdOrderByIdAsc(taskId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<AttachmentResponse> findByProject(Long projectId) {
        projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));
        return attachmentRepository.findByProjectIdOrderByIdAsc(projectId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public AttachmentResponse findById(Long id) {
        return toResponse(getAttachment(id));
    }

    @Transactional(readOnly = true)
    public AttachmentUsageResponse projectUsage(Long projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));
        Long used = attachmentRepository.sumSizeBytesByProjectId(project.getId());
        long usedBytes = used == null ? 0L : used;
        long remaining = MAX_PROJECT_STORAGE_BYTES - usedBytes;
        if (remaining < 0L) {
            remaining = 0L;
        }
        return new AttachmentUsageResponse(project.getId(), usedBytes, MAX_PROJECT_STORAGE_BYTES, remaining);
    }

    @Transactional
    public void delete(Long id) {
        Attachment attachment = getAttachment(id);
        String user = currentUserEmail();
        if (user == null || user.isBlank()) {
            throw new ForbiddenOperationException("Authentication required to delete attachments");
        }
        if (!user.equals(attachment.getUploaderEmail()) && !isAdmin()) {
            throw new ForbiddenOperationException("Only the uploader or an administrator can delete this attachment");
        }
        attachmentRepository.delete(attachment);
    }

    private Attachment getAttachment(Long id) {
        return attachmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Attachment not found: " + id));
    }

    private String currentUserEmail() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return authentication.getName();
    }

    private boolean isAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return false;
        }
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            if ("ROLE_ADMIN".equals(authority.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    private AttachmentResponse toResponse(Attachment attachment) {
        return new AttachmentResponse(
                attachment.getId(),
                attachment.getTaskId(),
                attachment.getProjectId(),
                attachment.getFilename(),
                attachment.getSizeBytes(),
                attachment.getMimeType(),
                attachment.getChecksum(),
                attachment.getUploaderEmail(),
                attachment.getCreatedAt()
        );
    }
}
