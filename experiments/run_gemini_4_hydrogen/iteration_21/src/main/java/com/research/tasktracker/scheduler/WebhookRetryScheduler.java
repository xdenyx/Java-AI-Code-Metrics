package com.research.tasktracker.scheduler;

import com.research.tasktracker.service.WebhookService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class WebhookRetryScheduler {

    private final WebhookService webhookService;

    public WebhookRetryScheduler(WebhookService webhookService) {
        this.webhookService = webhookService;
    }

    @Scheduled(
            initialDelayString = "${app.webhooks.retry-initial-delay-ms:60000}",
            fixedDelayString = "${app.webhooks.retry-interval-ms:60000}"
    )
    public void processDueWebhookRetries() {
        webhookService.processDueRetries();
    }
}