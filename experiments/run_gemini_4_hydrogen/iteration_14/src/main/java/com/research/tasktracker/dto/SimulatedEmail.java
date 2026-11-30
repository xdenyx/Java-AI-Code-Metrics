package com.research.tasktracker.dto;

import java.time.LocalDateTime;

public class SimulatedEmail {

    private String id;
    private String recipient;
    private String subject;
    private String body;
    private String eventType;
    private Long taskId;
    private LocalDateTime sentAt;

    public SimulatedEmail() {
    }

    public SimulatedEmail(
            String id,
            String recipient,
            String subject,
            String body,
            String eventType,
            Long taskId,
            LocalDateTime sentAt) {
        this.id = id;
        this.recipient = recipient;
        this.subject = subject;
        this.body = body;
        this.eventType = eventType;
        this.taskId = taskId;
        this.sentAt = sentAt;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getRecipient() {
        return recipient;
    }

    public void setRecipient(String recipient) {
        this.recipient = recipient;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public LocalDateTime getSentAt() {
        return sentAt;
    }

    public void setSentAt(LocalDateTime sentAt) {
        this.sentAt = sentAt;
    }
}
