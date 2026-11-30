package com.research.tasktracker.scheduler;

import com.research.tasktracker.service.RecurringTaskService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class RecurringTaskScheduler {

    private final RecurringTaskService recurringTaskService;

    public RecurringTaskScheduler(RecurringTaskService recurringTaskService) {
        this.recurringTaskService = recurringTaskService;
    }

    @Scheduled(
            initialDelayString = "${app.recurring.check-initial-delay-ms:3600000}",
            fixedDelayString = "${app.recurring.check-interval-ms:3600000}"
    )
    public void triggerDueRecurringTasks() {
        recurringTaskService.triggerDueTemplates(null);
    }
}