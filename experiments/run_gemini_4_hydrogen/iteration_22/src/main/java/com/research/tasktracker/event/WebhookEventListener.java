package com.research.tasktracker.event;

import com.research.tasktracker.service.WebhookService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class WebhookEventListener {

    private static final Logger LOGGER = LoggerFactory.getLogger(WebhookEventListener.class);

    private final WebhookService webhookService;

    public WebhookEventListener(WebhookService webhookService) {
        this.webhookService = webhookService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void handleWebhookDomainEvent(WebhookDomainEvent event) {
        if (event == null) {
            return;
        }
        try {
            webhookService.handleDomainEvent(event);
        } catch (RuntimeException ex) {
            LOGGER.warn("Failed to process webhook domain event projectId={}, eventType={}: {}",
                    event.getProjectId(), event.getEventType(), ex.getMessage());
        }
    }
}