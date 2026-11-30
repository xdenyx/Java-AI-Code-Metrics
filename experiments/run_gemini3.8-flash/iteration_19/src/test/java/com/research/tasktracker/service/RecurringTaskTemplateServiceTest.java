package com.research.tasktracker.service;

import com.research.tasktracker.dto.LabelRequest;
import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.dto.RecurringTaskTemplateRequest;
import com.research.tasktracker.dto.RecurringTaskTemplateResponse;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.RecurrencePattern;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
@WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
public class RecurringTaskTemplateServiceTest {

    @Autowired
    private RecurringTaskTemplateService templateService;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private TaskService taskService;

    @Autowired
    private LabelService labelService;

    private Long projectId;
    private Long labelId;

    @BeforeEach
    public void setup() {
        ProjectResponse project = projectService.createProject(new ProjectRequest("Recurring Templates Project", "Project for recurring templates tests"));
        this.projectId = project.getId();

        LabelResponse label = labelService.createLabel(projectId, new LabelRequest("Maintenance", "#00AAEE"));
        this.labelId = label.getId();
    }

    @Test
    public void testCreateTemplateWithPrefilledFieldsAndChecklist() {
        RecurringTaskTemplateRequest request = new RecurringTaskTemplateRequest(
                "Daily Database Backup",
                "Execute DB Backup & Verify",
                RecurrencePattern.DAILY,
                1,
                TaskPriority.HIGH,
                "dba@example.com",
                2.5,
                1,
                Arrays.asList("Dump PostgreSQL DB", "Upload to S3", "Verify checksum")
        );
        request.setLabelIds(List.of(labelId));
        LocalDate initialDate = LocalDate.now().plusDays(1);
        request.setNextRunDate(initialDate);

        RecurringTaskTemplateResponse created = templateService.createTemplate(projectId, request);

        assertNotNull(created.getId());
        assertEquals(projectId, created.getProjectId());
        assertEquals("Daily Database Backup", created.getName());
        assertEquals("Execute DB Backup & Verify", created.getTaskTitle());
        assertEquals(RecurrencePattern.DAILY, created.getRecurrencePattern());
        assertEquals(1, created.getRecurrenceInterval());
        assertEquals(TaskPriority.HIGH, created.getPriority());
        assertEquals("dba@example.com", created.getAssigneeEmail());
        assertEquals(2.5, created.getEstimatedHours());
        assertEquals(1, created.getDueInDays());
        assertTrue(created.isActive());
        assertEquals(initialDate, created.getNextRunDate());
        assertEquals(3, created.getChecklist().size());
        assertEquals("Dump PostgreSQL DB", created.getChecklist().get(0));
        assertEquals(1, created.getLabelIds().size());
    }

    @Test
    public void testCreateTemplateValidationRejectsBlankNameAndTitle() {
        RecurringTaskTemplateRequest request = new RecurringTaskTemplateRequest("", "", RecurrencePattern.WEEKLY);
        assertThrows(IllegalArgumentException.class, () -> templateService.createTemplate(projectId, request));
    }

    @Test
    public void testCreateTemplateValidationRejectsMissingPattern() {
        RecurringTaskTemplateRequest request = new RecurringTaskTemplateRequest("Template Without Pattern", "Task", null);
        assertThrows(IllegalArgumentException.class, () -> templateService.createTemplate(projectId, request));
    }

    @Test
    public void testCreateTemplateValidationRejectsNegativeIntervalOrDueInDays() {
        RecurringTaskTemplateRequest req1 = new RecurringTaskTemplateRequest("Test", "Test", RecurrencePattern.DAILY);
        req1.setRecurrenceInterval(0);
        assertThrows(IllegalArgumentException.class, () -> templateService.createTemplate(projectId, req1));

        RecurringTaskTemplateRequest req2 = new RecurringTaskTemplateRequest("Test", "Test", RecurrencePattern.DAILY);
        req2.setDueInDays(-1);
        assertThrows(IllegalArgumentException.class, () -> templateService.createTemplate(projectId, req2));
    }

    @Test
    public void testTriggerTemplateInstantiatesTaskWithAllFieldsAndChecklist() {
        RecurringTaskTemplateRequest request = new RecurringTaskTemplateRequest(
                "Weekly Bug Triage",
                "Perform Weekly Triage",
                RecurrencePattern.WEEKLY,
                1,
                TaskPriority.URGENT,
                "lead@example.com",
                4.0,
                3,
                Arrays.asList("Review inbound bug reports", "Assign severity tags", "Schedule sprints")
        );
        request.setLabelIds(List.of(labelId));
        LocalDate runDate = LocalDate.of(2025, 5, 1);
        request.setNextRunDate(runDate);

        RecurringTaskTemplateResponse template = templateService.createTemplate(projectId, request);

        TaskResponse generatedTask = templateService.triggerTemplate(projectId, template.getId());

        assertNotNull(generatedTask.getId());
        assertEquals("Perform Weekly Triage", generatedTask.getTitle());
        assertEquals(TaskPriority.URGENT, generatedTask.getPriority());
        assertEquals("lead@example.com", generatedTask.getAssigneeEmail());
        assertEquals(4.0, generatedTask.getEstimatedHours());
        assertEquals(runDate.plusDays(3), generatedTask.getDueDate());
        assertEquals(TaskStatus.TODO, generatedTask.getStatus());
        assertEquals(template.getId(), generatedTask.getRecurringTemplateId());

        // Verify checklist items were instantiated
        assertEquals(3, generatedTask.getChecklist().size());
        assertEquals("Review inbound bug reports", generatedTask.getChecklist().get(0).getItem());
        assertFalse(generatedTask.getChecklist().get(0).isCompleted());

        // Verify labels attached
        assertTrue(generatedTask.getLabelIds().contains(labelId));

        // Verify template nextRunDate advanced by 1 week
        RecurringTaskTemplateResponse updatedTemplate = templateService.getTemplateById(template.getId());
        assertEquals(runDate.plusWeeks(1), updatedTemplate.getNextRunDate());
        assertNotNull(updatedTemplate.getLastRunAt());
        assertEquals(1, updatedTemplate.getTaskCount());
    }

    @Test
    public void testTriggerTemplateAdvancesNextRunDateMonthly() {
        RecurringTaskTemplateRequest request = new RecurringTaskTemplateRequest(
                "Monthly Security Audit",
                "Execute Security Audit",
                RecurrencePattern.MONTHLY,
                2,
                TaskPriority.HIGH,
                "sec@example.com",
                8.0,
                7,
                List.of("Run vulnerability scans", "Review access logs")
        );
        LocalDate runDate = LocalDate.of(2025, 1, 15);
        request.setNextRunDate(runDate);

        RecurringTaskTemplateResponse template = templateService.createTemplate(projectId, request);

        templateService.triggerTemplate(template.getId());

        RecurringTaskTemplateResponse reloaded = templateService.getTemplateById(template.getId());
        // Recurrence interval is 2 months -> 2025-01-15 + 2 months = 2025-03-15
        assertEquals(LocalDate.of(2025, 3, 15), reloaded.getNextRunDate());
    }

    @Test
    public void testTriggerDueTemplatesBatchesEligibleTemplatesOnly() {
        LocalDate today = LocalDate.of(2025, 6, 1);

        // Template 1: due today (eligible)
        RecurringTaskTemplateRequest req1 = new RecurringTaskTemplateRequest("T1", "Task 1", RecurrencePattern.DAILY);
        req1.setNextRunDate(today);
        templateService.createTemplate(projectId, req1);

        // Template 2: due in past (eligible)
        RecurringTaskTemplateRequest req2 = new RecurringTaskTemplateRequest("T2", "Task 2", RecurrencePattern.WEEKLY);
        req2.setNextRunDate(today.minusDays(2));
        templateService.createTemplate(projectId, req2);

        // Template 3: due in future (not eligible)
        RecurringTaskTemplateRequest req3 = new RecurringTaskTemplateRequest("T3", "Task 3", RecurrencePattern.DAILY);
        req3.setNextRunDate(today.plusDays(1));
        templateService.createTemplate(projectId, req3);

        // Template 4: due today but inactive (not eligible)
        RecurringTaskTemplateRequest req4 = new RecurringTaskTemplateRequest("T4", "Task 4", RecurrencePattern.DAILY);
        req4.setNextRunDate(today);
        req4.setActive(false);
        templateService.createTemplate(projectId, req4);

        List<TaskResponse> generated = templateService.triggerDueTemplates(projectId, today);
        assertEquals(2, generated.size());
    }

    @Test
    public void testToggleChecklistItemOnInstantiatedTask() {
        RecurringTaskTemplateRequest request = new RecurringTaskTemplateRequest(
                "Checklist Task Template",
                "Task with Checklist",
                RecurrencePattern.DAILY,
                1,
                TaskPriority.MEDIUM,
                null,
                1.0,
                0,
                Arrays.asList("Item A", "Item B")
        );
        RecurringTaskTemplateResponse template = templateService.createTemplate(projectId, request);
        TaskResponse task = templateService.triggerTemplate(template.getId());

        Long firstItemId = task.getChecklist().get(0).getId();
        assertFalse(task.getChecklist().get(0).isCompleted());

        TaskResponse afterToggle = taskService.toggleChecklistItem(task.getId(), firstItemId, true);
        assertTrue(afterToggle.getChecklist().get(0).isCompleted());
        assertFalse(afterToggle.getChecklist().get(1).isCompleted());
    }

    @Test
    public void testDeleteTemplateDoesNotDeleteInstantiatedTasks() {
        RecurringTaskTemplateRequest request = new RecurringTaskTemplateRequest("To Delete", "Task To Keep", RecurrencePattern.DAILY);
        RecurringTaskTemplateResponse template = templateService.createTemplate(projectId, request);
        TaskResponse task = templateService.triggerTemplate(template.getId());

        templateService.deleteTemplate(projectId, template.getId());

        assertThrows(ResourceNotFoundException.class, () -> templateService.getTemplateById(template.getId()));

        TaskResponse reloadedTask = taskService.getTaskById(task.getId());
        assertNotNull(reloadedTask);
        assertEquals("Task To Keep", reloadedTask.getTitle());
    }
}
