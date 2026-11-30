package com.research.tasktracker.notification;

import java.time.LocalDateTime;

public class SimulatedEmail {

    private String to;
    private String subject;
    private String body;
    private LocalDateTime sentAt;

    public SimulatedEmail() {
    }

    public SimulatedEmail(String to, String subject, String body, LocalDateTime sentAt) {
        this.to = to;
        this.subject = subject;
        this.body = body;
        this.sentAt = sentAt;
    }

    public String getTo() {
        return to;
    }

    public void setTo(String to) {
        this.to = to;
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

    public LocalDateTime getSentAt() {
        return sentAt;
    }

    public void setSentAt(LocalDateTime sentAt) {
        this.sentAt = sentAt;
    }
}
