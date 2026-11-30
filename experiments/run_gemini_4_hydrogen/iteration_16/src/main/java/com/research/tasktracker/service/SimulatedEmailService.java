package com.research.tasktracker.service;

import com.research.tasktracker.dto.SimulatedEmail;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class SimulatedEmailService {

    private static final Logger LOGGER = LoggerFactory.getLogger(SimulatedEmailService.class);

    private final List<SimulatedEmail> sentEmails = new CopyOnWriteArrayList<>();

    public SimulatedEmail sendEmail(
            String recipient,
            String subject,
            String body,
            String eventType,
            Long taskId) {
        if (recipient == null || recipient.trim().isEmpty()) {
            throw new IllegalArgumentException("Email recipient is required");
        }
        String normalizedRecipient = recipient.trim();
        SimulatedEmail email = new SimulatedEmail(
                UUID.randomUUID().toString(),
                normalizedRecipient,
                subject,
                body,
                eventType,
                taskId,
                LocalDateTime.now()
        );
        sentEmails.add(email);
        LOGGER.info("Simulated email dispatched: id={}, to={}, eventType={}, taskId={}, subject='{}'",
                email.getId(), email.getRecipient(), email.getEventType(), email.getTaskId(), email.getSubject());
        return email;
    }

    public List<SimulatedEmail> getSentEmails() {
        return Collections.unmodifiableList(new ArrayList<>(sentEmails));
    }

    public List<SimulatedEmail> getSentEmailsForRecipient(String recipient) {
        if (recipient == null || recipient.trim().isEmpty()) {
            return getSentEmails();
        }
        String normalized = recipient.trim();
        List<SimulatedEmail> filtered = new ArrayList<>();
        for (SimulatedEmail email : sentEmails) {
            if (normalized.equalsIgnoreCase(email.getRecipient())) {
                filtered.add(email);
            }
        }
        return Collections.unmodifiableList(filtered);
    }

    public void clear() {
        sentEmails.clear();
    }
}
