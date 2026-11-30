package com.research.tasktracker.service;

import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class EmailDispatchSimulationService {

    public static class DispatchedEmail {
        private final String recipient;
        private final String subject;
        private final String body;
        private final LocalDateTime dispatchedAt;

        public DispatchedEmail(String recipient, String subject, String body, LocalDateTime dispatchedAt) {
            this.recipient = recipient;
            this.subject = subject;
            this.body = body;
            this.dispatchedAt = dispatchedAt;
        }

        public String getRecipient() {
            return recipient;
        }

        public String getSubject() {
            return subject;
        }

        public String getBody() {
            return body;
        }

        public LocalDateTime getDispatchedAt() {
            return dispatchedAt;
        }
    }

    private final List<DispatchedEmail> dispatchedEmails = new CopyOnWriteArrayList<DispatchedEmail>();

    public void sendEmail(String recipient, String subject, String body) {
        dispatchedEmails.add(new DispatchedEmail(recipient, subject, body, LocalDateTime.now()));
    }

    public List<DispatchedEmail> getAllDispatchedEmails() {
        return Collections.unmodifiableList(new ArrayList<DispatchedEmail>(dispatchedEmails));
    }

    public List<DispatchedEmail> getDispatchedEmailsForRecipient(String recipient) {
        List<DispatchedEmail> result = new ArrayList<DispatchedEmail>();
        for (DispatchedEmail email : dispatchedEmails) {
            if (email.getRecipient().equalsIgnoreCase(recipient)) {
                result.add(email);
            }
        }
        return Collections.unmodifiableList(result);
    }

    public void clear() {
        dispatchedEmails.clear();
    }
}
