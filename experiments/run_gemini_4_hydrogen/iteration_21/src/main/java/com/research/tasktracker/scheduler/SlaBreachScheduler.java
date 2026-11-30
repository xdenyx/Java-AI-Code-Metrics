package com.research.tasktracker.scheduler;

import com.research.tasktracker.service.SlaPolicyService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class SlaBreachScheduler {

    private final SlaPolicyService slaPolicyService;

    public SlaBreachScheduler(SlaPolicyService slaPolicyService) {
        this.slaPolicyService = slaPolicyService;
    }

    @Scheduled(
            initialDelayString = "${app.sla.breach-check-initial-delay-ms:3600000}",
            fixedDelayString = "${app.sla.breach-check-interval-ms:3600000}"
    )
    public void checkSlaBreaches() {
        slaPolicyService.detectAndEscalateSlaBreaches(null);
    }
}
