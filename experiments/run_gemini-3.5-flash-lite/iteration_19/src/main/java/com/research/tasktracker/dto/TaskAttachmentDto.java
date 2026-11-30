package com.research.tasktracker.dto;

import com.research.tasktracker.model.TaskAttachment;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public class TaskAttachmentDto {

    private Long id;
    private Long taskId;

    @NotBlank(message = "Filename is required")
    private String filename;

    @NotNull(message = "File size is required")
    @Min(value = 1, message = "File size must be greater than zero")
    private Long fileSize;

    @NotBlank(message = "MIME type is required")
    private String mimeType;

    @NotBlank(message = "Checksum is required")
    private String checksum;

    private String uploaderEmail;
    private LocalDateTime createdAt;

    public TaskAttachmentDto() {
    }

    public TaskAttachmentDto(Long id, Long taskId, String filename, Long fileSize, String mimeType, String checksum, String uploaderEmail, LocalDateTime createdAt) {
        this.id = id;
        this.taskId = taskId;
        this.filename = filename;
        this.fileSize = fileSize;
        this.mimeType = mimeType;
        this.checksum = checksum;
        this.uploaderEmail = uploaderEmail;
        this.createdAt = createdAt;
    }

    public static TaskAttachmentDto fromEntity(TaskAttachment attachment) {
        Long tId = attachment.getTask() != null ? attachment.getTask().getId() : null;
        return new TaskAttachmentDto(
                attachment.getId(),
                tId,
                attachment.getFilename(),
                attachment.getFileSize(),
                attachment.getMimeType(),
                attachment.getChecksum(),
                attachment.getUploaderEmail(),
                attachment.getCreatedAt()
        );
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public String getFilename() {
        return filename;
    }

    public void setFilename(String filename) {
        this.filename = filename;
    }

    public Long getFileSize() {
        return fileSize;
    }

    public void setFileSize(Long fileSize) {
        this.fileSize = fileSize;
    }

    public String getMimeType() {
        return mimeType;
    }

    public void setMimeType(String mimeType) {
        this.mimeType = mimeType;
    }

    public String getChecksum() {
        return checksum;
    }

    public void setChecksum(String checksum) {
        this.checksum = checksum;
    }

    public String getUploaderEmail() {
        return uploaderEmail;
    }

    public void setUploaderEmail(String uploaderEmail) {
        this.uploaderEmail = uploaderEmail;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
