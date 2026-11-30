package com.research.tasktracker.service;

import com.research.tasktracker.dto.AttachmentRequest;
import com.research.tasktracker.dto.AttachmentResponse;
import com.research.tasktracker.dto.AttachmentUsageResponse;
import com.research.tasktracker.model.Attachment;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.repository.AttachmentRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class AttachmentService {

    public static final int MAX_FILES_PER_TASK = 10;
    public static final long MAX_PROJECT_BYTES = 50L * 1024 * 1024;

    private final AttachmentRepository attachments;
    private final TaskRepository tasks;
    private final ProjectService projectService;
    private final AuditService auditService;

    public AttachmentService(AttachmentRepository attachments, TaskRepository tasks,
                             ProjectService projectService, AuditService auditService) {
        this.attachments = attachments;
        this.tasks = tasks;
        this.projectService = projectService;
        this.auditService = auditService;
    }

    @Transactional
    public AttachmentResponse create(Long taskId, AttachmentRequest request) {
        Task task = getTask(taskId);
        String filename = request.getFilename() == null ? "" : request.getFilename().trim();
        if (filename.isEmpty() || filename.length() > 255) {
            throw new InvalidRequestException("filename must be 1-255 characters");
        }
        if (filename.contains("/") || filename.contains("\\")) {
            throw new InvalidRequestException("filename must not contain path separators");
        }
        Long size = request.getSize();
        if (size == null || size < 1) {
            throw new InvalidRequestException("size must be at least 1 byte");
        }
        String mime = request.getMimeType() == null ? "" : request.getMimeType().trim();
        if (!mime.matches("^[A-Za-z0-9.+-]+/[A-Za-z0-9.+-]+$")) {
            throw new InvalidRequestException("mimeType must look like type/subtype");
        }
        String checksum = request.getChecksum() == null ? "" : request.getChecksum().trim();
        if (!checksum.matches("^[0-9a-fA-F]{64}$")) {
            throw new InvalidRequestException("checksum must be a 64 character hex SHA-256");
        }
        if (attachments.countByTaskId(taskId) >= MAX_FILES_PER_TASK) {
            throw new QuotaExceededException("Task already has the maximum of "
                    + MAX_FILES_PER_TASK + " attachments");
        }
        Long projectId = task.getProject().getId();
        long used = usedBytes(projectId);
        if (used + size > MAX_PROJECT_BYTES) {
            throw new QuotaExceededException("Project storage quota of " + MAX_PROJECT_BYTES
                    + " bytes would be exceeded");
        }
        Attachment a = new Attachment();
        a.setTask(task);
        a.setFilename(filename);
        a.setSizeBytes(size);
        a.setMimeType(mime.toLowerCase());
        a.setChecksum(checksum.toLowerCase());
        a.setUploader(auditService.currentPrincipal());
        a.setCreatedAt(LocalDateTime.now());
        Attachment saved = attachments.save(a);
        auditService.record("Attachment", saved.getId(), "CREATE",
                "taskId=" + taskId + ", filename=" + filename + ", size=" + size);
        return toResponse(saved, taskId);
    }

    @Transactional(readOnly = true)
    public List<AttachmentResponse> list(Long taskId) {
        getTask(taskId);
        List<AttachmentResponse> result = new ArrayList<>();
        for (Attachment a : attachments.findByTaskIdOrderByIdAsc(taskId)) {
            result.add(toResponse(a, taskId));
        }
        return result;
    }

    @Transactional
    public void delete(Long taskId, Long id) {
        getTask(taskId);
        Attachment a = attachments.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Attachment not found with id " + id));
        if (!a.getTask().getId().equals(taskId)) {
            throw new ResourceNotFoundException("Attachment not found with id " + id);
        }
        String principal = auditService.currentPrincipal();
        if (!a.getUploader().equals(principal) && !isAdmin()) {
            throw new ForbiddenOperationException("Only the uploader or an admin can delete this attachment");
        }
        attachments.delete(a);
        auditService.record("Attachment", id, "DELETE", "taskId=" + taskId);
    }

    @Transactional(readOnly = true)
    public AttachmentUsageResponse usage(Long projectId) {
        projectService.getEntity(projectId);
        long used = usedBytes(projectId);
        AttachmentUsageResponse r = new AttachmentUsageResponse();
        r.setProjectId(projectId);
        r.setFileCount(attachments.countByProject(projectId));
        r.setUsedBytes(used);
        r.setMaxBytes(MAX_PROJECT_BYTES);
        r.setRemainingBytes(Math.max(0L, MAX_PROJECT_BYTES - used));
        return r;
    }

    private long usedBytes(Long projectId) {
        Long sum = attachments.sumSizeByProject(projectId);
        return sum == null ? 0L : sum;
    }

    private boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return false;
        }
        for (GrantedAuthority g : auth.getAuthorities()) {
            if ("ROLE_ADMIN".equals(g.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    private Task getTask(Long id) {
        return tasks.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id " + id));
    }

    private AttachmentResponse toResponse(Attachment a, Long taskId) {
        AttachmentResponse r = new AttachmentResponse();
        r.setId(a.getId());
        r.setTaskId(taskId);
        r.setFilename(a.getFilename());
        r.setSize(a.getSizeBytes());
        r.setMimeType(a.getMimeType());
        r.setChecksum(a.getChecksum());
        r.setUploader(a.getUploader());
        r.setCreatedAt(a.getCreatedAt());
        return r;
    }
}
