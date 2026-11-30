package com.research.tasktracker.service;

import com.research.tasktracker.model.*;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.RecurringTaskTemplateRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecurringTaskServiceTest {

    @Mock
    private RecurringTaskTemplateRepository templateRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private TaskService taskService;

    @Mock
    private ProjectService projectService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private RecurringTaskService recurringTaskService;

    @Test
    void testProcessDueRecurringTasksDailyAndWeekly() {
        Project project = new Project("Project", "Desc");
        project.setId(1L);

        LocalDate today = LocalDate.of(2023, 11, 15);

        RecurringTaskTemplate dailyTemplate = new RecurringTaskTemplate(project, "Daily Report", "Submit status", TaskPriority.HIGH, "dev@research.com", 2.0, RecurrenceFrequency.DAILY, today, null, true);
        dailyTemplate.setId(1L);

        RecurringTaskTemplate weeklyTemplate = new RecurringTaskTemplate(project, "Weekly Sync", "Team meeting", TaskPriority.MEDIUM, "lead@research.com", 1.0, RecurrenceFrequency.WEEKLY, today, null, true);
        weeklyTemplate.setId(2L);

        when(templateRepository.findByActiveTrueAndNextTriggerDateLessThanEqual(today))
                .thenReturn(Arrays.asList(dailyTemplate, weeklyTemplate));
        when(templateRepository.save(any(RecurringTaskTemplate.class))).thenAnswer(inv -> inv.getArgument(0));

        int instantiated = recurringTaskService.processDueRecurringTasks(today);

        assertEquals(2, instantiated);
        assertEquals(today.plusDays(1), dailyTemplate.getNextTriggerDate());
        assertEquals(today.plusWeeks(1), weeklyTemplate.getNextTriggerDate());

        verify(taskService, times(2)).createTask(eq(1L), any(Task.class));
    }

    @Test
    void testTemplateDeactivationAfterEndDate() {
        Project project = new Project("Project", "Desc");
        project.setId(1L);

        LocalDate today = LocalDate.of(2023, 11, 15);
        LocalDate endDate = LocalDate.of(2023, 11, 10);

        RecurringTaskTemplate expiredTemplate = new RecurringTaskTemplate(project, "Expired", "Desc", TaskPriority.LOW, null, null, RecurrenceFrequency.DAILY, today, endDate, true);
        expiredTemplate.setId(5L);

        when(templateRepository.findByActiveTrueAndNextTriggerDateLessThanEqual(today))
                .thenReturn(Arrays.asList(expiredTemplate));
        when(templateRepository.save(any(RecurringTaskTemplate.class))).thenAnswer(inv -> inv.getArgument(0));

        int instantiated = recurringTaskService.processDueRecurringTasks(today);

        assertEquals(0, instantiated);
        assertFalse(expiredTemplate.isActive());
        verify(taskService, never()).createTask(any(), any());
    }
}
