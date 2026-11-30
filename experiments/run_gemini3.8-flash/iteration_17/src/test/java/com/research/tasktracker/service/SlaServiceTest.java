package com.research.tasktracker.service;

import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.SlaPolicyRequest;
import com.research.tasktracker.dto.SlaPolicyResponse;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Notification;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.NotificationRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
@WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
public class SlaServiceTest {

    @Autowired
    private SlaService slaService;

    @Autowired
    private TaskService taskService;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private EmailDispatchSimulationService emailDispatchService;

    @Autowired
    private AuthService authService;

    private Long projectId;
    private Long otherProjectId;
    private final String projectOwnerEmail = "project_owner@example.com";

    @BeforeEach
    public void setup() {
        emailDispatchService.clear();
        notificationRepository.deleteAll();

        try {
            authService.register(new RegisterRequest("project_owner", projectOwnerEmail, "password123", "ADMIN"));
        } catch (Exception ignored) {}

        ProjectRequest projectRequest = new ProjectRequest("SLA Test Project", "Project for testing SLA rules", projectOwnerEmail);
        ProjectResponse project = projectService.createProject(projectRequest);
        this.projectId = project.getId();

        ProjectRequest otherProjectRequest = new ProjectRequest("Other Project", "Second project", "other_owner@example.com");
        ProjectResponse otherProject = projectService.createProject(otherProjectRequest);
        this.otherProjectId = otherProject.getId();
    }

    @Test
    public void testCreateSlaPolicySuccess() {
        SlaPolicyRequest request = new SlaPolicyRequest(TaskPriority.URGENT, 2, 24);
        SlaPolicyResponse response = slaService.createSlaPolicy(projectId, request);

        assertNotNull(response.getId());
        assertEquals(projectId, response.getProjectId());
        assertEquals(TaskPriority.URGENT, response.getPriority());
        assertEquals(2, response.getResponseTimeHours());
        assertEquals(24, response.getResolutionTimeHours());
        assertNotNull(response.getCreatedAt());
    }

    @Test
    public void testCreateSlaPolicyDuplicatePriorityInSameProjectThrowsException() {
        slaService.createSlaPolicy(projectId, new SlaPolicyRequest(TaskPriority.HIGH, 4, 48));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            slaService.createSlaPolicy(projectId, new SlaPolicyRequest(TaskPriority.HIGH, 6, 72));
        });
        assertTrue(ex.getMessage().contains("already exists in project"));
    }

    @Test
    public void testSamePriorityAllowedInDifferentProjects() {
        SlaPolicyResponse p1 = slaService.createSlaPolicy(projectId, new SlaPolicyRequest(TaskPriority.MEDIUM, 8, 48));
        SlaPolicyResponse p2 = slaService.createSlaPolicy(otherProjectId, new SlaPolicyRequest(TaskPriority.MEDIUM, 12, 72));

        assertNotNull(p1.getId());
        assertNotNull(p2.getId());
        assertEquals(projectId, p1.getProjectId());
        assertEquals(otherProjectId, p2.getProjectId());
    }

    @Test
    public void testCreateSlaPolicyValidationRejectsResponseTimeExceedingResolutionTime() {
        SlaPolicyRequest request = new SlaPolicyRequest(TaskPriority.LOW, 48, 24);
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            slaService.createSlaPolicy(projectId, request);
        });
        assertEquals("Response time cannot exceed resolution time", ex.getMessage());
    }

    @Test
    public void testUpdateSlaPolicySuccess() {
        SlaPolicyResponse created = slaService.createSlaPolicy(projectId, new SlaPolicyRequest(TaskPriority.LOW, 24, 72));

        SlaPolicyResponse updated = slaService.updateSlaPolicy(projectId, created.getId(), new SlaPolicyRequest(TaskPriority.LOW, 12, 48));
        assertEquals(12, updated.getResponseTimeHours());
        assertEquals(48, updated.getResolutionTimeHours());
    }

    @Test
    public void testDeleteSlaPolicySuccess() {
        SlaPolicyResponse created = slaService.createSlaPolicy(projectId, new SlaPolicyRequest(TaskPriority.HIGH, 4, 24));
        slaService.deleteSlaPolicy(projectId, created.getId());

        assertThrows(ResourceNotFoundException.class, () -> slaService.getSlaPolicyById(projectId, created.getId()));
    }

    @Test
    public void testDetectResponseSlaBreachAndAutoEscalatePriorityAndReassignToOwner() {
        // URGENT rule: must be started within 2h, resolved within 24h
        slaService.createSlaPolicy(projectId, new SlaPolicyRequest(TaskPriority.URGENT, 2, 24));
        // HIGH rule: must be started within 4h, resolved within 48h
        slaService.createSlaPolicy(projectId, new SlaPolicyRequest(TaskPriority.HIGH, 4, 48));

        // Task created with HIGH priority, assigned to dev@example.com
        TaskRequest taskReq = new TaskRequest("Critical Bug Fix", "Needs rapid response", TaskStatus.TODO, TaskPriority.HIGH, LocalDate.now().plusDays(2), "dev@example.com");
        TaskResponse createdTask = taskService.createTask(projectId, taskReq);

        // Backdate task creation to 5 hours ago (exceeding 4h response SLA for HIGH)
        Task taskEntity = taskRepository.findById(createdTask.getId()).orElseThrow();
        taskEntity.setCreatedAt(LocalDateTime.now().minusHours(5));
        taskRepository.save(taskEntity);

        List<TaskResponse> escalated = slaService.checkAndEscalateSlaBreaches(projectId);
        assertEquals(1, escalated.size());

        TaskResponse escalatedTask = escalated.get(0);
        assertEquals(createdTask.getId(), escalatedTask.getId());
        // HIGH escalated to URGENT
        assertEquals(TaskPriority.URGENT, escalatedTask.getPriority());
        // Reassigned to project owner
        assertEquals(projectOwnerEmail, escalatedTask.getAssigneeEmail());
        assertTrue(escalatedTask.isSlaBreached());
        assertTrue(escalatedTask.isEscalated());

        // Notification and email dispatched to project owner
        List<Notification> notifications = notificationRepository.findByRecipientEmailOrderByCreatedAtDesc(projectOwnerEmail);
        assertEquals(1, notifications.size());
        assertEquals("SLA_ESCALATION", notifications.get(0).getType());
        assertTrue(notifications.get(0).getTitle().contains("SLA Breach & Escalation"));

        List<EmailDispatchSimulationService.DispatchedEmail> emails = emailDispatchService.getDispatchedEmailsForRecipient(projectOwnerEmail);
        assertEquals(1, emails.size());
        assertTrue(emails.get(0).getSubject().contains("SLA Breach & Escalation"));
    }

    @Test
    public void testDetectResolutionSlaBreachAndAutoEscalate() {
        // MEDIUM rule: response within 8h, resolved within 24h
        slaService.createSlaPolicy(projectId, new SlaPolicyRequest(TaskPriority.MEDIUM, 8, 24));

        // Task started within response time, but open for 26 hours (exceeding 24h resolution SLA)
        TaskRequest taskReq = new TaskRequest("Feature Development", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, LocalDate.now().plusDays(3), "dev@example.com");
        TaskResponse createdTask = taskService.createTask(projectId, taskReq);

        Task taskEntity = taskRepository.findById(createdTask.getId()).orElseThrow();
        taskEntity.setCreatedAt(LocalDateTime.now().minusHours(26));
        taskEntity.setStartedAt(LocalDateTime.now().minusHours(25)); // Started early, so response SLA is met
        taskRepository.save(taskEntity);

        List<TaskResponse> escalated = slaService.checkAndEscalateSlaBreaches(projectId);
        assertEquals(1, escalated.size());

        TaskResponse escalatedTask = escalated.get(0);
        // MEDIUM escalated to HIGH
        assertEquals(TaskPriority.HIGH, escalatedTask.getPriority());
        assertEquals(projectOwnerEmail, escalatedTask.getAssigneeEmail());
        assertTrue(escalatedTask.isSlaBreached());
    }

    @Test
    public void testCompletedTasksNeverBreachSla() {
        slaService.createSlaPolicy(projectId, new SlaPolicyRequest(TaskPriority.URGENT, 2, 24));

        TaskRequest taskReq = new TaskRequest("Already Done Task", "Desc", TaskStatus.DONE, TaskPriority.URGENT, LocalDate.now().plusDays(1), "dev@example.com");
        TaskResponse createdTask = taskService.createTask(projectId, taskReq);

        Task taskEntity = taskRepository.findById(createdTask.getId()).orElseThrow();
        taskEntity.setCreatedAt(LocalDateTime.now().minusHours(50));
        taskRepository.save(taskEntity);

        List<TaskResponse> escalated = slaService.checkAndEscalateSlaBreaches(projectId);
        assertTrue(escalated.isEmpty());
    }

    @Test
    public void testTasksWithoutSlaPolicyDoNotEscalate() {
        // Only define SLA for URGENT
        slaService.createSlaPolicy(projectId, new SlaPolicyRequest(TaskPriority.URGENT, 2, 24));

        // Task is LOW priority
        TaskRequest taskReq = new TaskRequest("Low Priority Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, LocalDate.now().plusDays(5), "dev@example.com");
        TaskResponse createdTask = taskService.createTask(projectId, taskReq);

        Task taskEntity = taskRepository.findById(createdTask.getId()).orElseThrow();
        taskEntity.setCreatedAt(LocalDateTime.now().minusHours(100));
        taskRepository.save(taskEntity);

        List<TaskResponse> escalated = slaService.checkAndEscalateSlaBreaches(projectId);
        assertTrue(escalated.isEmpty());
    }

    @Test
    public void testRepeatedBreachCheckDoesNotReEscalateAlreadyEscalatedTask() {
        slaService.createSlaPolicy(projectId, new SlaPolicyRequest(TaskPriority.LOW, 2, 10));

        TaskRequest taskReq = new TaskRequest("Escalate Once", "Desc", TaskStatus.TODO, TaskPriority.LOW, LocalDate.now().plusDays(5), "dev@example.com");
        TaskResponse createdTask = taskService.createTask(projectId, taskReq);

        Task taskEntity = taskRepository.findById(createdTask.getId()).orElseThrow();
        taskEntity.setCreatedAt(LocalDateTime.now().minusHours(5));
        taskRepository.save(taskEntity);

        // First check escalates LOW -> MEDIUM
        List<TaskResponse> firstRun = slaService.checkAndEscalateSlaBreaches(projectId);
        assertEquals(1, firstRun.size());
        assertEquals(TaskPriority.MEDIUM, firstRun.get(0).getPriority());

        // Second check should not re-escalate
        List<TaskResponse> secondRun = slaService.checkAndEscalateSlaBreaches(projectId);
        assertTrue(secondRun.isEmpty());
    }
}
