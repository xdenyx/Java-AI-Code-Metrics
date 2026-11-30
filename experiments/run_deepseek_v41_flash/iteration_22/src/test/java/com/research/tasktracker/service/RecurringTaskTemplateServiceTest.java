package com.research.tasktracker.service;

import com.research.tasktracker.dto.RecurringRunResponse;
import com.research.tasktracker.dto.RecurringTaskTemplateRequest;
import com.research.tasktracker.dto.RecurringTaskTemplateResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.RecurrenceType;
import com.research.tasktracker.model.RecurringTaskTemplate;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.RecurringTaskTemplateRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecurringTaskTemplateServiceTest {

    @Mock
    private RecurringTaskTemplateRepository templateRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private MembershipService membershipService;

    @InjectMocks
    private RecurringTaskTemplateService service;

    private Project project(Long id, String name) {
        Project project = new Project(name, name + " description");
        project.setId(id);
        return project;
    }

    private RecurringTaskTemplate template(Long id, Project project, RecurrenceType type, LocalDate next) {
        RecurringTaskTemplate template = new RecurringTaskTemplate();
        template.setId(id);
        template.setProject(project);
        template.setTitle("Recurring task");
        template.setDescription("desc");
        template.setPriority(TaskPriority.HIGH);
        template.setRecurrenceType(type);
        template.setStartDate(next);
        template.setNextRunDate(next);
        template.setAssigneeEmail("dev@example.com");
        template.setEstimatedHours(3.0);
        template.setActive(true);
        return template;
    }

    private RecurringTaskTemplateRequest request(String title, RecurrenceType type, LocalDate start) {
        RecurringTaskTemplateRequest request = new RecurringTaskTemplateRequest();
        request.setTitle(title);
        request.setDescription("desc");
        request.setPriority(TaskPriority.HIGH);
        request.setRecurrenceType(type);
        request.setStartDate(start);
        request.setAssigneeEmail("dev@example.com");
        request.setEstimatedHours(3.0);
        request.setChecklist(List.of("step1", "step2"));
        return request;
    }

    @Test
    void createStoresTemplateAndComputesNextRunDate() {
        Project project = project(1L, "Alpha");
        LocalDate start = LocalDate.of(2030, 1, 1);
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(templateRepository.save(any(RecurringTaskTemplate.class))).thenAnswer(invocation -> {
            RecurringTaskTemplate toSave = invocation.getArgument(0);
            toSave.setId(10L);
            return toSave;
        });

        RecurringTaskTemplateResponse response = service.create(1L,
                request("Daily sync", RecurrenceType.DAILY, start));

        assertEquals(10L, response.getId());
        assertEquals(1L, response.getProjectId());
        assertEquals("Daily sync", response.getTitle());
        assertEquals(RecurrenceType.DAILY, response.getRecurrenceType());
        assertEquals(start, response.getStartDate());
        assertEquals(start, response.getNextRunDate());
        assertEquals(2, response.getChecklist().size());
        assertTrue(response.isActive());
        verify(membershipService).requireAccess(1L);
    }

    @Test
    void createDefaultsStartDateToToday() {
        Project project = project(2L, "Beta");
        when(projectRepository.findById(2L)).thenReturn(Optional.of(project));
        when(templateRepository.save(any(RecurringTaskTemplate.class))).thenAnswer(invocation -> {
            RecurringTaskTemplate toSave = invocation.getArgument(0);
            toSave.setId(11L);
            return toSave;
        });

        RecurringTaskTemplateResponse response = service.create(2L,
                request("Weekly review", RecurrenceType.WEEKLY, null));

        assertEquals(LocalDate.now(), response.getStartDate());
        assertEquals(LocalDate.now(), response.getNextRunDate());
    }

    @Test
    void createRejectsMissingRecurrenceType() {
        Project project = project(3L, "Gamma");
        when(projectRepository.findById(3L)).thenReturn(Optional.of(project));

        assertThrows(IllegalArgumentException.class,
                () -> service.create(3L, request("No type", null, LocalDate.now())));
        verify(templateRepository, never()).save(any(RecurringTaskTemplate.class));
    }

    @Test
    void createRejectsBlankTitle() {
        Project project = project(4L, "Delta");
        when(projectRepository.findById(4L)).thenReturn(Optional.of(project));

        assertThrows(IllegalArgumentException.class,
                () -> service.create(4L, request("   ", RecurrenceType.DAILY, LocalDate.now())));
    }

    @Test
    void createThrowsWhenProjectMissing() {
        when(projectRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.create(99L, request("Orphan", RecurrenceType.DAILY, LocalDate.now())));
        verify(templateRepository, never()).save(any(RecurringTaskTemplate.class));
    }

    @Test
    void triggerCreatesPrefilledTaskAndAdvancesDailySchedule() {
        Project project = project(5L, "Epsilon");
        LocalDate next = LocalDate.of(2030, 1, 1);
        RecurringTaskTemplate template = template(20L, project, RecurrenceType.DAILY, next);
        when(templateRepository.findById(20L)).thenReturn(Optional.of(template));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> {
            Task toSave = invocation.getArgument(0);
            toSave.setId(100L);
            return toSave;
        });

        RecurringRunResponse response = service.trigger(20L);

        assertEquals(5L, response.getProjectId());
        assertEquals(1, response.getTriggeredCount());
        assertEquals(100L, response.getCreatedTaskIds().get(0));
        assertEquals(next.plusDays(1), template.getNextRunDate());
        assertNotNull(template.getLastTriggeredAt());

        ArgumentCaptor<Task> captor = ArgumentCaptor.forClass(Task.class);
        verify(taskRepository).save(captor.capture());
        Task created = captor.getValue();
        assertEquals("Recurring task", created.getTitle());
        assertEquals(TaskPriority.HIGH, created.getPriority());
        assertEquals("dev@example.com", created.getAssigneeEmail());
        assertEquals(next, created.getDueDate());
    }

    @Test
    void triggerAdvancesWeeklyAndMonthlySchedules() {
        Project project = project(6L, "Zeta");
        LocalDate next = LocalDate.of(2030, 1, 15);
        RecurringTaskTemplate weekly = template(21L, project, RecurrenceType.WEEKLY, next);
        RecurringTaskTemplate monthly = template(22L, project, RecurrenceType.MONTHLY, next);
        when(templateRepository.findById(21L)).thenReturn(Optional.of(weekly));
        when(templateRepository.findById(22L)).thenReturn(Optional.of(monthly));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.trigger(21L);
        service.trigger(22L);

        assertEquals(next.plusWeeks(1), weekly.getNextRunDate());
        assertEquals(next.plusMonths(1), monthly.getNextRunDate());
    }

    @Test
    void triggerThrowsWhenTemplateMissing() {
        when(templateRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.trigger(99L));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void runDueTriggersOnlyDueTemplates() {
        Project project = project(7L, "Eta");
        LocalDate yesterday = LocalDate.now().minusDays(1);
        RecurringTaskTemplate due = template(30L, project, RecurrenceType.DAILY, yesterday);
        when(projectRepository.findById(7L)).thenReturn(Optional.of(project));
        when(templateRepository.findByProjectIdAndActiveTrueAndNextRunDateLessThanEqualOrderByNextRunDateAsc(
                7L, LocalDate.now())).thenReturn(List.of(due));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> {
            Task toSave = invocation.getArgument(0);
            toSave.setId(200L);
            return toSave;
        });

        RecurringRunResponse response = service.runDueForProject(7L);

        assertEquals(7L, response.getProjectId());
        assertEquals(1, response.getTriggeredCount());
        assertEquals(200L, response.getCreatedTaskIds().get(0));
        verify(taskRepository).save(any(Task.class));
    }

    @Test
    void updateChangesFieldsAndKeepsScheduleWhenStartDateOmitted() {
        Project project = project(8L, "Theta");
        LocalDate next = LocalDate.of(2030, 5, 1);
        RecurringTaskTemplate template = template(40L, project, RecurrenceType.DAILY, next);
        when(templateRepository.findById(40L)).thenReturn(Optional.of(template));
        when(templateRepository.save(any(RecurringTaskTemplate.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RecurringTaskTemplateRequest request = new RecurringTaskTemplateRequest();
        request.setTitle("Renamed");
        request.setPriority(TaskPriority.LOW);

        RecurringTaskTemplateResponse response = service.update(40L, request);

        assertEquals("Renamed", response.getTitle());
        assertEquals(TaskPriority.LOW, response.getPriority());
        assertEquals(next, response.getNextRunDate());
    }

    @Test
    void deleteRemovesTemplate() {
        Project project = project(9L, "Iota");
        RecurringTaskTemplate template = template(41L, project, RecurrenceType.DAILY, LocalDate.now());
        when(templateRepository.findById(41L)).thenReturn(Optional.of(template));

        service.delete(41L);

        verify(templateRepository).delete(template);
    }

    @Test
    void findByIdThrowsWhenMissing() {
        when(templateRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.findById(404L));
    }
}
