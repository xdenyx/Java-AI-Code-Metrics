package com.research.tasktracker.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Simulates email dispatch by logging and keeping an in-memory outbox.
 */
@Service
public class SimulatedEmailService {

    private static final Logger LOG = LoggerFactory.getLogger(SimulatedEmailService.class);

    private final List<SimulatedEmail> outbox = new CopyOnWriteArrayList<>();

    public SimulatedEmail send(String to, String subject, String body) {
        SimulatedEmail email = new SimulatedEmail(to, subject, body, LocalDateTime.now());
        outbox.add(email);
        LOG.info("Simulated email to {}: {}", to, subject);
        return email;
    }

    public List<SimulatedEmail> getSent() {
        return new ArrayList<>(outbox);
    }

    public void clear() {
        outbox.clear();
    }
}
