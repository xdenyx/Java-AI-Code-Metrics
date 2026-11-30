package com.research.tasktracker.service;

import com.research.tasktracker.dto.SlaCheckResponse;
import com.research.tasktracker.dto.SlaPolicyRequest;
import com.research.tasktracker.dto.SlaPolicyResponse;
import com.research.tasktracker.event.TaskAssignedEvent;
import com.research.tasktracker.exception.DuplicateResourceException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.SlaPolicy;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.SlaPolicyRepository;
import com.research.tasktracker.repository.TaskRepository;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SlaPolicyServiceTest {

    @Mock
    private SlaPolicyRepository slaPolicyRepository;

    @Mock
    private ProjectService projectService;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private AuditLogService auditLogService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private SlaPolicyService slaPolicyService;

    private Project project;

    @BeforeEach
    void setUp() {
        slaPolicyService = new SlaPolicyService(
                slaPolicyRepository,
                projectService,
                taskRepository,
                auditLogService,
                eventPublisher
        );
        project = new Project("SLA Project", "Critical services", "owner@team.com");
        project.setId(1L);
    }

    @Test
    void createSlaPolicy_whenValid_shouldSaveAndRecordAudit() {
        when(projectService.findProjectEntityById(1L)).thenReturn(project);
        when(slaPolicyRepository.existsByProjectIdAndPriority(1L, TaskPriority.URGENT)).thenReturn(false);
        when(slaPolicyRepository.save(any(SlaPolicy.class))).thenAnswer(inv -> {
            SlaPolicy policy = inv.getArgument(0);
            policy.setId(10L);
            policy.setCreatedAt(LocalDateTime.now());
            policy.setUpdatedAt(LocalDateTime.now());
            return policy;
        });

        SlaPolicyRequest request = new SlaPolicyRequest(TaskPriority.URGENT, 2, 24);
        SlaPolicyResponse response = slaPolicyService.createSlaPolicy(1L, request);

        assertNotNull(response);
        assertEquals(10L, response.getId());
        assertEquals(1L, response.getProjectId());
        assertEquals(TaskPriority.URGENT, response.getPriority());
        assertEquals(2, response.getStartWithinHours());
        assertEquals(24, response.getResolveWithinHours());
        assertTrue(response.isAutoEscalatePriority());
        assertTrue(response.isReassignToOwner());
        verify(auditLogService).record(eq("SlaPolicy"), eq(10L), eq(AuditAction.CREATE), contains("URGENT"));
    }

    @Test
    void createSlaPolicy_whenInvalidOrDuplicate_shouldThrowExpectedExceptions() {
        when(projectService.findProjectEntityById(1L)).thenReturn(project);
        when(slaPolicyRepository.existsByProjectIdAndPriority(1L, TaskPriority.HIGH)).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> slaPolicyService.createSlaPolicy(
                1L, new SlaPolicyRequest(TaskPriority.HIGH, 4, 24)));
        assertThrows(IllegalArgumentException.class, () -> slaPolicyService.createSlaPolicy(
                1L, new SlaPolicyRequest(TaskPriority.MEDIUM, 10, 5)));
        assertThrows(IllegalArgumentException.class, () -> slaPolicyService.createSlaPolicy(
                1L, new SlaPolicyRequest(TaskPriority.MEDIUM, 0, 5)));
        assertThrows(IllegalArgumentException.class, () -> slaPolicyService.createSlaPolicy(
                1L, new SlaPolicyRequest(null, 2, 5)));
        verify(slaPolicyRepository, never()).save(any(SlaPolicy.class));
    }

    @Test
    void detectAndEscalateSlaBreaches_shouldEscalatePriorityReassignToOwnerAndPreventDoubleEscalation() {
        LocalDateTime now = LocalDateTime.of(2026, 9, 10, 12, 0);

        SlaPolicy mediumPolicy = new SlaPolicy(project, TaskPriority.MEDIUM, 4, 24, true, true);
        mediumPolicy.setId(100L);
        SlaPolicy urgentPolicy = new SlaPolicy(project, TaskPriority.URGENT, 2, 24, true, true);
        urgentPolicy.setId(101L);

        Task startBreachedTask = new Task(project, "Unstarted Medium", "Waiting", TaskStatus.TODO, TaskPriority.MEDIUM, null, "dev@team.com");
        startBreachedTask.setId(1L);
        startBreachedTask.setCreatedAt(now.minusHours(5));

        Task resolutionBreachedTask = new Task(project, "Stuck Urgent", "In progress too long", TaskStatus.IN_PROGRESS, TaskPriority.URGENT, null, "dev@team.com");
        resolutionBreachedTask.setId(2L);
        resolutionBreachedTask.setCreatedAt(now.minusHours(26));
        resolutionBreachedTask.setStartedAt(now.minusHours(25));

        Task healthyTask = new Task(project, "Healthy Urgent", "Just started", TaskStatus.IN_PROGRESS, TaskPriority.URGENT, null, "dev@team.com");
        healthyTask.setId(3L);
        healthyTask.setCreatedAt(now.minusHours(3));
        healthyTask.setStartedAt(now.minusHours(2));

        Task doneTask = new Task(project, "Already Done", "Finished", TaskStatus.DONE, TaskPriority.MEDIUM, null, "dev@team.com");
        doneTask.setId(4L);
        doneTask.setCreatedAt(now.minusHours(50));
        doneTask.setResolvedAt(now.minusHours(10));

        when(projectService.findProjectEntityById(1L)).thenReturn(project);
        when(taskRepository.findByProjectId(1L)).thenReturn(Arrays.asList(startBreachedTask, resolutionBreachedTask, healthyTask, doneTask));
        when(slaPolicyRepository.findByProjectIdOrderByPriorityAscIdAsc(1L)).thenReturn(Arrays.asList(mediumPolicy, urgentPolicy));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        SlaCheckResponse check = slaPolicyService.detectAndEscalateSlaBreaches(1L, now);

        assertEquals(3, check.getEvaluatedTaskCount());
        assertEquals(2, check.getBreachedTaskCount());
        assertEquals(2, check.getBreaches().size());

        assertEquals(1L, check.getBreaches().get(0).getTaskId());
        assertEquals("START_SLA_BREACHED", check.getBreaches().get(0).getBreachReason());
        assertEquals(TaskPriority.MEDIUM, check.getBreaches().get(0).getPreviousPriority());
        assertEquals(TaskPriority.HIGH, check.getBreaches().get(0).getNewPriority());
        assertTrue(check.getBreaches().get(0).isEscalated());
        assertTrue(check.getBreaches().get(0).isReassigned());
        assertEquals("owner@team.com", check.getBreaches().get(0).getNewAssigneeEmail());
        assertEquals(TaskPriority.HIGH, startBreachedTask.getPriority());
        assertEquals("owner@team.com", startBreachedTask.getAssigneeEmail());
        assertTrue(startBreachedTask.isSlaBreached());

        assertEquals(2L, check.getBreaches().get(1).getTaskId());
        assertEquals("RESOLUTION_SLA_BREACHED", check.getBreaches().get(1).getBreachReason());
        assertEquals(TaskPriority.URGENT, check.getBreaches().get(1).getPreviousPriority());
        assertEquals(TaskPriority.URGENT, check.getBreaches().get(1).getNewPriority());
        assertFalse(check.getBreaches().get(1).isEscalated());
        assertTrue(check.getBreaches().get(1).isReassigned());
        assertEquals("owner@team.com", resolutionBreachedTask.getAssigneeEmail());
        assertTrue(resolutionBreachedTask.isSlaBreached());

        assertFalse(healthyTask.isSlaBreached());
        assertFalse(doneTask.isSlaBreached());

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, org.mockito.Mockito.times(2)).publishEvent(eventCaptor.capture());
        assertTrue(eventCaptor.getAllValues().get(0) instanceof TaskAssignedEvent);
        assertEquals("owner@team.com", ((TaskAssignedEvent) eventCaptor.getAllValues().get(0)).getAssigneeEmail());

        SlaCheckResponse secondCheck = slaPolicyService.detectAndEscalateSlaBreaches(1L, now.plusHours(1));
        assertEquals(0, secondCheck.getBreachedTaskCount());
    }

    @Test
    void detectAndEscalateSlaBreaches_whenProjectHasNoOwner_shouldEscalateWithoutClearingAssignee() {
        Project noOwnerProject = new Project("No Owner", "Desc", null);
        noOwnerProject.setId(2L);
        LocalDateTime now = LocalDateTime.of(2026, 9, 10, 12, 0);
        SlaPolicy lowPolicy = new SlaPolicy(noOwnerProject, TaskPriority.LOW, 8, 48, true, true);
        lowPolicy.setId(200L);

        Task task = new Task(noOwnerProject, "Both Breached", "Neglected", TaskStatus.TODO, TaskPriority.LOW, null, "dev@team.com");
        task.setId(5L);
        task.setCreatedAt(now.minusHours(50));

        when(projectService.findProjectEntityById(2L)).thenReturn(noOwnerProject);
        when(taskRepository.findByProjectId(2L)).thenReturn(Collections.singletonList(task));
        when(slaPolicyRepository.findByProjectIdOrderByPriorityAscIdAsc(2L)).thenReturn(Collections.singletonList(lowPolicy));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        SlaCheckResponse check = slaPolicyService.detectAndEscalateSlaBreaches(2L, now);

        assertEquals(1, check.getBreachedTaskCount());
        assertEquals("START_AND_RESOLUTION_SLA_BREACHED", check.getBreaches().get(0).getBreachReason());
        assertEquals(TaskPriority.MEDIUM, task.getPriority());
        assertEquals("dev@team.com", task.getAssigneeEmail());
        assertTrue(check.getBreaches().get(0).isEscalated());
        assertFalse(check.getBreaches().get(0).isReassigned());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void getAndDeleteSlaPolicy_whenMissing_shouldThrowResourceNotFoundException() {
        when(projectService.findProjectEntityById(1L)).thenReturn(project);
        when(slaPolicyRepository.findByIdAndProjectId(999L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> slaPolicyService.getSlaPolicyById(1L, 999L));
        assertThrows(ResourceNotFoundException.class, () -> slaPolicyService.deleteSlaPolicy(1L, 999L));
    }
}
