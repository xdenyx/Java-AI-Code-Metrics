package com.research.tasktracker.webhook;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Simulated transport: no network traffic. URLs containing "fail" answer 500, others 200.
 */
@Component
public class SimulatedWebhookSender implements WebhookSender {

    private static final Logger LOG = LoggerFactory.getLogger(SimulatedWebhookSender.class);

    @Override
    public int send(String url, String payload, String signature, String eventType) {
        LOG.info("Simulated webhook {} to {}", eventType, url);
        return url.contains("fail") ? 500 : 200;
    }
}
