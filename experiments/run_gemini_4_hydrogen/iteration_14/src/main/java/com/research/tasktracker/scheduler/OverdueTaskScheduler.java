package com.research.tasktracker.scheduler;

import com.research.tasktracker.service.TaskService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OverdueTaskScheduler {

    private final TaskService taskService;

    public OverdueTaskScheduler(TaskService taskService) {
        this.taskService = taskService;
    }

    @Scheduled(
            initialDelayString = "${app.notifications.overdue-check-initial-delay-ms:3600000}",
            fixedDelayString = "${app.notifications.overdue-check-interval-ms:3600000}"
    )
    public void checkOverdueTasks() {
        taskService.checkAndNotifyOverdueTasks();
    }
}
