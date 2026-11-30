package com.research.tasktracker.service;

import com.research.tasktracker.dto.SlaBreachResponse;
import com.research.tasktracker.dto.SlaPolicyRequest;
import com.research.tasktracker.dto.SlaPolicyResponse;
import com.research.tasktracker.dto.SlaScanResultResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMembership;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.SlaBreach;
import com.research.tasktracker.model.SlaBreachType;
import com.research.tasktracker.model.SlaPolicy;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectMembershipRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SlaBreachRepository;
import com.research.tasktracker.repository.SlaPolicyRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SlaServiceTest {

    @Mock
    private SlaPolicyRepository slaPolicyRepository;

    @Mock
    private SlaBreachRepository slaBreachRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectMembershipRepository membershipRepository;

    @Mock
    private MembershipService membershipService;

    @InjectMocks
    private SlaService slaService;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void auth(String email, String... authorities) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(email, null,
                        AuthorityUtils.createAuthorityList(authorities)));
    }

    private Project project(Long id, String name) {
        Project project = new Project(name, name + " description");
        project.setId(id);
        return project;
    }

    private SlaPolicy policy(Long id, Project project, TaskPriority priority, int start, int resolve) {
        SlaPolicy policy = new SlaPolicy();
        policy.setId(id);
        policy.setProject(project);
        policy.setPriority(priority);
        policy.setStartWithinHours(start);
        policy.setResolveWithinHours(resolve);
        policy.setCreatedAt(LocalDateTime.now());
        return policy;
    }

    private Task task(Long id, Project project, TaskPriority priority, TaskStatus status,
                      LocalDateTime createdAt) {
        Task task = new Task(project, "Task " + id);
        task.setId(id);
        task.setPriority(priority);
        task.setStatus(status);
        task.setCreatedAt(createdAt);
        return task;
    }

    @Test
    void createPolicyPersistsNewPolicy() {
        auth("admin@example.com", "ROLE_ADMIN");
        Project project = project(1L, "Alpha");
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(membershipRepository.countByProjectId(1L)).thenReturn(0L);
        when(slaPolicyRepository.existsByProjectIdAndPriority(1L, TaskPriority.URGENT)).thenReturn(false);
        when(slaPolicyRepository.save(any(SlaPolicy.class))).thenAnswer(invocation -> {
            SlaPolicy saved = invocation.getArgument(0);
            saved.setId(11L);
            return saved;
        });

        SlaPolicyResponse response = slaService.createPolicy(1L,
                new SlaPolicyRequest(TaskPriority.URGENT, 2, 24));

        assertEquals(11L, response.getId());
        assertEquals(1L, response.getProjectId());
        assertEquals(TaskPriority.URGENT, response.getPriority());
        assertEquals(2, response.getStartWithinHours());
        assertEquals(24, response.getResolveWithinHours());
        verify(slaPolicyRepository).save(any(SlaPolicy.class));
    }

    @Test
    void createPolicyForMissingProjectThrows() {
        when(projectRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> slaService.createPolicy(99L, new SlaPolicyRequest(TaskPriority.HIGH, 2, 24)));
        verify(slaPolicyRepository, never()).save(any(SlaPolicy.class));
    }

    @Test
    void createPolicyRejectsDuplicatePriority() {
        auth("admin@example.com", "ROLE_ADMIN");
        Project project = project(1L, "Alpha");
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(membershipRepository.countByProjectId(1L)).thenReturn(0L);
        when(slaPolicyRepository.existsByProjectIdAndPriority(1L, TaskPriority.URGENT)).thenReturn(true);

        assertThrows(IllegalArgumentException.class,
                () -> slaService.createPolicy(1L, new SlaPolicyRequest(TaskPriority.URGENT, 2, 24)));
        verify(slaPolicyRepository, never()).save(any(SlaPolicy.class));
    }

    @Test
    void createPolicyRejectsResolveWindowSmallerThanStart() {
        auth("admin@example.com", "ROLE_ADMIN");
        Project project = project(1L, "Alpha");
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(membershipRepository.countByProjectId(1L)).thenReturn(0L);

        assertThrows(IllegalArgumentException.class,
                () -> slaService.createPolicy(1L, new SlaPolicyRequest(TaskPriority.HIGH, 10, 5)));
    }

    @Test
    void createPolicyRejectsNonPositiveHours() {
        auth("admin@example.com", "ROLE_ADMIN");
        Project project = project(1L, "Alpha");
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(membershipRepository.countByProjectId(1L)).thenReturn(0L);

        assertThrows(IllegalArgumentException.class,
                () -> slaService.createPolicy(1L, new SlaPolicyRequest(TaskPriority.HIGH, 0, 5)));
    }

    @Test
    void findByIdThrowsWhenMissing() {
        when(slaPolicyRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> slaService.findById(404L));
    }

    @Test
    void deletePolicyRemovesEntity() {
        auth("admin@example.com", "ROLE_ADMIN");
        Project project = project(1L, "Alpha");
        SlaPolicy policy = policy(5L, project, TaskPriority.HIGH, 2, 24);
        when(slaPolicyRepository.findById(5L)).thenReturn(Optional.of(policy));
        when(membershipRepository.countByProjectId(1L)).thenReturn(0L);

        slaService.deletePolicy(5L);

        verify(slaPolicyRepository).delete(policy);
    }

    @Test
    void scanDetectsStartBreachAndEscalates() {
        auth("admin@example.com", "ROLE_ADMIN");
        Project project = project(1L, "Alpha");
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(membershipRepository.countByProjectId(1L)).thenReturn(0L);

        SlaPolicy policy = policy(11L, project, TaskPriority.HIGH, 2, 24);
        when(slaPolicyRepository.findByProjectIdOrderByIdAsc(1L)).thenReturn(List.of(policy));

        Task task = task(30L, project, TaskPriority.HIGH, TaskStatus.TODO,
                LocalDateTime.now().minusHours(3));
        List<Task> tasks = new ArrayList<>();
        tasks.add(task);
        when(taskRepository.findByProjectId(1L)).thenReturn(tasks);

        when(slaBreachRepository.existsByTaskIdAndBreachType(30L, SlaBreachType.START)).thenReturn(false);
        when(slaBreachRepository.existsByTaskIdAndBreachType(30L, SlaBreachType.RESOLVE)).thenReturn(true);
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProjectMembership owner = new ProjectMembership();
        owner.setProject(project);
        owner.setUserEmail("owner@example.com");
        owner.setRole(ProjectRole.OWNER);
        when(membershipRepository.findByProjectIdOrderByIdAsc(1L)).thenReturn(List.of(owner));

        when(slaBreachRepository.save(any(SlaBreach.class))).thenAnswer(invocation -> {
            SlaBreach saved = invocation.getArgument(0);
            saved.setId(101L);
            return saved;
        });

        SlaScanResultResponse response = slaService.scanProject(1L);

        assertEquals(1, response.getBreachesDetected());
        assertEquals(1, response.getBreaches().size());
        SlaBreachResponse breach = response.getBreaches().get(0);
        assertEquals(SlaBreachType.START, breach.getBreachType());
        assertEquals(TaskPriority.HIGH, breach.getPreviousPriority());
        assertEquals(TaskPriority.URGENT, breach.getEscalatedPriority());
        assertEquals("owner@example.com", breach.getReassignedTo());
        assertEquals(TaskPriority.URGENT, task.getPriority());
        assertEquals("owner@example.com", task.getAssigneeEmail());
    }

    @Test
    void scanDoesNotBreachWhenWithinStartWindow() {
        auth("admin@example.com", "ROLE_ADMIN");
        Project project = project(2L, "Beta");
        when(projectRepository.findById(2L)).thenReturn(Optional.of(project));
        when(membershipRepository.countByProjectId(2L)).thenReturn(0L);

        SlaPolicy policy = policy(12L, project, TaskPriority.HIGH, 2, 24);
        when(slaPolicyRepository.findByProjectIdOrderByIdAsc(2L)).thenReturn(List.of(policy));

        Task task = task(31L, project, TaskPriority.HIGH, TaskStatus.TODO,
                LocalDateTime.now().minusMinutes(30));
        List<Task> tasks = new ArrayList<>();
        tasks.add(task);
        when(taskRepository.findByProjectId(2L)).thenReturn(tasks);

        SlaScanResultResponse response = slaService.scanProject(2L);

        assertEquals(0, response.getBreachesDetected());
        assertEquals(TaskPriority.HIGH, task.getPriority());
    }

    @Test
    void scanSkipsStartedTasksForStartBreach() {
        auth("admin@example.com", "ROLE_ADMIN");
        Project project = project(3L, "Gamma");
        when(projectRepository.findById(3L)).thenReturn(Optional.of(project));
        when(membershipRepository.countByProjectId(3L)).thenReturn(0L);

        SlaPolicy policy = policy(13L, project, TaskPriority.HIGH, 2, 24);
        when(slaPolicyRepository.findByProjectIdOrderByIdAsc(3L)).thenReturn(List.of(policy));

        Task task = task(32L, project, TaskPriority.HIGH, TaskStatus.IN_PROGRESS,
                LocalDateTime.now().minusHours(3));
        List<Task> tasks = new ArrayList<>();
        tasks.add(task);
        when(taskRepository.findByProjectId(3L)).thenReturn(tasks);

        SlaScanResultResponse response = slaService.scanProject(3L);

        assertEquals(0, response.getBreachesDetected());
    }

    @Test
    void scanDetectsResolveBreachForUnfinishedTasks() {
        auth("admin@example.com", "ROLE_ADMIN");
        Project project = project(4L, "Delta");
        when(projectRepository.findById(4L)).thenReturn(Optional.of(project));
        when(membershipRepository.countByProjectId(4L)).thenReturn(0L);

        SlaPolicy policy = policy(14L, project, TaskPriority.MEDIUM, 2, 24);
        when(slaPolicyRepository.findByProjectIdOrderByIdAsc(4L)).thenReturn(List.of(policy));

        Task task = task(33L, project, TaskPriority.MEDIUM, TaskStatus.IN_PROGRESS,
                LocalDateTime.now().minusHours(30));
        List<Task> tasks = new ArrayList<>();
        tasks.add(task);
        when(taskRepository.findByProjectId(4L)).thenReturn(tasks);

        when(slaBreachRepository.existsByTaskIdAndBreachType(33L, SlaBreachType.RESOLVE)).thenReturn(false);
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(membershipRepository.findByProjectIdOrderByIdAsc(4L)).thenReturn(new ArrayList<>());
        when(slaBreachRepository.save(any(SlaBreach.class))).thenAnswer(invocation -> {
            SlaBreach saved = invocation.getArgument(0);
            saved.setId(102L);
            return saved;
        });

        SlaScanResultResponse response = slaService.scanProject(4L);

        assertEquals(1, response.getBreachesDetected());
        assertEquals(SlaBreachType.RESOLVE, response.getBreaches().get(0).getBreachType());
        assertEquals(TaskPriority.HIGH, task.getPriority());
    }

    @Test
    void scanSkipsAlreadyRecordedBreaches() {
        auth("admin@example.com", "ROLE_ADMIN");
        Project project = project(5L, "Epsilon");
        when(projectRepository.findById(5L)).thenReturn(Optional.of(project));
        when(membershipRepository.countByProjectId(5L)).thenReturn(0L);

        SlaPolicy policy = policy(15L, project, TaskPriority.HIGH, 2, 24);
        when(slaPolicyRepository.findByProjectIdOrderByIdAsc(5L)).thenReturn(List.of(policy));

        Task task = task(34L, project, TaskPriority.HIGH, TaskStatus.TODO,
                LocalDateTime.now().minusHours(30));
        List<Task> tasks = new ArrayList<>();
        tasks.add(task);
        when(taskRepository.findByProjectId(5L)).thenReturn(tasks);

        when(slaBreachRepository.existsByTaskIdAndBreachType(34L, SlaBreachType.START)).thenReturn(true);
        when(slaBreachRepository.existsByTaskIdAndBreachType(34L, SlaBreachType.RESOLVE)).thenReturn(false);
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(membershipRepository.findByProjectIdOrderByIdAsc(5L)).thenReturn(new ArrayList<>());
        when(slaBreachRepository.save(any(SlaBreach.class))).thenAnswer(invocation -> {
            SlaBreach saved = invocation.getArgument(0);
            saved.setId(103L);
            return saved;
        });

        SlaScanResultResponse response = slaService.scanProject(5L);

        assertEquals(1, response.getBreachesDetected());
        assertEquals(SlaBreachType.RESOLVE, response.getBreaches().get(0).getBreachType());
    }

    @Test
    void scanWithoutMatchingPolicyDoesNothing() {
        auth("admin@example.com", "ROLE_ADMIN");
        Project project = project(6L, "Zeta");
        when(projectRepository.findById(6L)).thenReturn(Optional.of(project));
        when(membershipRepository.countByProjectId(6L)).thenReturn(0L);

        when(slaPolicyRepository.findByProjectIdOrderByIdAsc(6L)).thenReturn(new ArrayList<>());
        Task task = task(35L, project, TaskPriority.HIGH, TaskStatus.TODO,
                LocalDateTime.now().minusHours(30));
        List<Task> tasks = new ArrayList<>();
        tasks.add(task);
        when(taskRepository.findByProjectId(6L)).thenReturn(tasks);

        SlaScanResultResponse response = slaService.scanProject(6L);

        assertEquals(0, response.getBreachesDetected());
        verify(taskRepository, never()).save(any(Task.class));
    }
}
