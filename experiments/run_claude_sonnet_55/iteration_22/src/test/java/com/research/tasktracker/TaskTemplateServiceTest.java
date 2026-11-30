package com.research.tasktracker;

import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.dto.TaskTemplateRequest;
import com.research.tasktracker.dto.TaskTemplateResponse;
import com.research.tasktracker.dto.TemplateRunResponse;
import com.research.tasktracker.dto.TemplateTriggerResponse;
import com.research.tasktracker.model.RecurrenceFrequency;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskTemplate;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskTemplateRepository;
import com.research.tasktracker.service.AuditService;
import com.research.tasktracker.service.ForbiddenOperationException;
import com.research.tasktracker.service.InvalidRequestException;
import com.research.tasktracker.service.MembershipService;
import com.research.tasktracker.service.ResourceNotFoundException;
import com.research.tasktracker.service.TaskService;
import com.research.tasktracker.service.TaskTemplateService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TaskTemplateServiceTest {

    private TaskTemplateRepository templates;
    private ProjectRepository projects;
    private TaskService taskService;
    private MembershipService membership;
    private TaskTemplateService service;
    private final LocalDate today = LocalDate.of(2030, 1, 31);

    @BeforeEach
    void setUp() {
        templates = Mockito.mock(TaskTemplateRepository.class);
        projects = Mockito.mock(ProjectRepository.class);
        taskService = Mockito.mock(TaskService.class);
        membership = Mockito.mock(MembershipService.class);
        service = new TaskTemplateService(templates, projects, taskService, membership,
                Mockito.mock(AuditService.class));
        Mockito.when(projects.existsById(1L)).thenReturn(true);
        Mockito.when(templates.save(Mockito.any(TaskTemplate.class))).thenAnswer(inv -> {
            TaskTemplate t = inv.getArgument(0);
            if (t.getId() == null) {
                t.setId(5L);
            }
            return t;
        });
        Mockito.when(taskService.create(Mockito.eq(1L), Mockito.any(TaskRequest.class))).thenAnswer(inv -> {
            TaskResponse r = new TaskResponse();
            r.setId(100L);
            return r;
        });
        Mockito.when(taskService.createSubtask(Mockito.eq(100L), Mockito.any(TaskRequest.class)))
                .thenAnswer(inv -> {
                    TaskResponse r = new TaskResponse();
                    r.setId(200L);
                    return r;
                });
    }

    private TaskTemplateRequest req() {
        TaskTemplateRequest r = new TaskTemplateRequest();
        r.setName(" Weekly report ");
        r.setTitle("Report");
        r.setFrequency(RecurrenceFrequency.WEEKLY);
        r.setChecklist(new ArrayList<>(Arrays.asList(" a ", "b")));
        return r;
    }

    private TaskTemplate template(RecurrenceFrequency f, LocalDate next) {
        TaskTemplate t = new TaskTemplate();
        t.setId(5L);
        t.setProjectId(1L);
        t.setName("N");
        t.setTitle("Title");
        t.setPriority(TaskPriority.HIGH);
        t.setFrequency(f);
        t.setNextRunDate(next);
        t.setDueOffsetDays(2);
        t.setAssigneeEmail("a@x.com");
        t.getChecklist().add("step1");
        t.getChecklist().add("step2");
        Mockito.when(templates.findById(5L)).thenReturn(Optional.of(t));
        return t;
    }

    @Test
    void advanceByFrequency() {
        assertEquals(LocalDate.of(2030, 2, 1), TaskTemplateService.advance(RecurrenceFrequency.DAILY, today));
        assertEquals(LocalDate.of(2030, 2, 7), TaskTemplateService.advance(RecurrenceFrequency.WEEKLY, today));
        assertEquals(LocalDate.of(2030, 2, 28), TaskTemplateService.advance(RecurrenceFrequency.MONTHLY, today));
    }

    @Test
    void createNormalizesFields() {
        TaskTemplateResponse r = service.create(1L, req());
        assertEquals("Weekly report", r.getName());
        assertEquals(TaskPriority.MEDIUM, r.getPriority());
        assertEquals(Arrays.asList("a", "b"), r.getChecklist());
        assertEquals(LocalDate.now(), r.getNextRunDate());
        assertTrue(r.isActive());
    }

    @Test
    void createValidation() {
        TaskTemplateRequest noFreq = req();
        noFreq.setFrequency(null);
        assertThrows(InvalidRequestException.class, () -> service.create(1L, noFreq));
        TaskTemplateRequest blankItem = req();
        blankItem.setChecklist(new ArrayList<>(Collections.singletonList("  ")));
        assertThrows(InvalidRequestException.class, () -> service.create(1L, blankItem));
        TaskTemplateRequest badEmail = req();
        badEmail.setAssigneeEmail("nope");
        assertThrows(InvalidRequestException.class, () -> service.create(1L, badEmail));
        TaskTemplateRequest badOffset = req();
        badOffset.setDueOffsetDays(-1);
        assertThrows(InvalidRequestException.class, () -> service.create(1L, badOffset));
        assertThrows(ResourceNotFoundException.class, () -> service.create(2L, req()));
    }

    @Test
    void nonOwnerIsForbidden() {
        Mockito.doThrow(new ForbiddenOperationException("no")).when(membership).requireOwnerOrAdmin(1L);
        assertThrows(ForbiddenOperationException.class, () -> service.create(1L, req()));
        template(RecurrenceFrequency.DAILY, today);
        assertThrows(ForbiddenOperationException.class, () -> service.trigger(1L, 5L, today));
        assertThrows(ForbiddenOperationException.class, () -> service.runDue(1L, today));
        assertThrows(ForbiddenOperationException.class, () -> service.delete(1L, 5L));
    }

    @Test
    void triggerCreatesTaskAssigneeAndChecklist() {
        TaskTemplate t = template(RecurrenceFrequency.DAILY, today);
        TemplateTriggerResponse r = service.trigger(1L, 5L, today);
        assertEquals(100L, r.getTaskId().longValue());
        assertEquals(2, r.getChecklistTaskIds().size());
        ArgumentCaptor<TaskRequest> c = ArgumentCaptor.forClass(TaskRequest.class);
        Mockito.verify(taskService).create(Mockito.eq(1L), c.capture());
        assertEquals("Title", c.getValue().getTitle());
        assertEquals(TaskPriority.HIGH, c.getValue().getPriority());
        assertEquals(today.plusDays(2), c.getValue().getDueDate());
        Mockito.verify(taskService).assign(100L, "a@x.com");
        Mockito.verify(taskService, Mockito.times(2)).createSubtask(Mockito.eq(100L), Mockito.any(TaskRequest.class));
        assertEquals(today, t.getNextRunDate());
    }

    @Test
    void triggerInactiveIsRejected() {
        TaskTemplate t = template(RecurrenceFrequency.DAILY, today);
        t.setActive(false);
        assertThrows(InvalidRequestException.class, () -> service.trigger(1L, 5L, today));
    }

    @Test
    void templateOfOtherProjectIsNotFound() {
        TaskTemplate t = template(RecurrenceFrequency.DAILY, today);
        t.setProjectId(9L);
        assertThrows(ResourceNotFoundException.class, () -> service.get(1L, 5L));
        Mockito.when(templates.findById(6L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.get(1L, 6L));
    }

    @Test
    void runDueGeneratesAndAdvancesPastToday() {
        TaskTemplate t = template(RecurrenceFrequency.DAILY, today.minusDays(3));
        Mockito.when(templates.findByProjectIdAndActiveTrueAndNextRunDateLessThanEqualOrderByIdAsc(1L, today))
                .thenReturn(Collections.singletonList(t));
        TemplateRunResponse r = service.runDue(1L, today);
        assertEquals(1, r.getGenerated());
        assertEquals(today.plusDays(1), t.getNextRunDate());
    }

    @Test
    void runDueWithNothingDue() {
        Mockito.when(templates.findByProjectIdAndActiveTrueAndNextRunDateLessThanEqualOrderByIdAsc(1L, today))
                .thenReturn(Collections.emptyList());
        assertEquals(0, service.runDue(1L, today).getGenerated());
        assertThrows(ResourceNotFoundException.class, () -> service.runDue(2L, today));
    }
}
