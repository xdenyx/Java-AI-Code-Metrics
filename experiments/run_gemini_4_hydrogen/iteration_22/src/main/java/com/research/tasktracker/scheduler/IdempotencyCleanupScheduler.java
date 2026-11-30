package com.research.tasktracker.scheduler;

import com.research.tasktracker.service.IdempotencyService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class IdempotencyCleanupScheduler {

    private final IdempotencyService idempotencyService;

    public IdempotencyCleanupScheduler(IdempotencyService idempotencyService) {
        this.idempotencyService = idempotencyService;
    }

    @Scheduled(
            initialDelayString = "${app.idempotency.cleanup-initial-delay-ms:3600000}",
            fixedDelayString = "${app.idempotency.cleanup-interval-ms:3600000}"
    )
    public void purgeExpiredIdempotencyRecords() {
        idempotencyService.purgeExpiredRecords();
    }
}