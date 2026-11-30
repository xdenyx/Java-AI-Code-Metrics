package com.research.tasktracker;

import com.research.tasktracker.dto.SlaCheckResponse;
import com.research.tasktracker.dto.SlaPolicyRequest;
import com.research.tasktracker.dto.SlaPolicyResponse;
import com.research.tasktracker.event.TaskAssignedEvent;
import com.research.tasktracker.model.ProjectMember;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.SlaPolicy;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectMemberRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SlaPolicyRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.service.AuditService;
import com.research.tasktracker.service.ForbiddenOperationException;
import com.research.tasktracker.service.InvalidRequestException;
import com.research.tasktracker.service.MembershipService;
import com.research.tasktracker.service.ResourceNotFoundException;
import com.research.tasktracker.service.SlaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SlaServiceTest {

    private SlaPolicyRepository policies;
    private TaskRepository tasks;
    private ProjectMemberRepository members;
    private ProjectRepository projects;
    private MembershipService membership;
    private ApplicationEventPublisher publisher;
    private SlaService service;
    private final LocalDateTime now = LocalDateTime.of(2030, 1, 1, 12, 0);

    @BeforeEach
    void setUp() {
        policies = Mockito.mock(SlaPolicyRepository.class);
        tasks = Mockito.mock(TaskRepository.class);
        members = Mockito.mock(ProjectMemberRepository.class);
        projects = Mockito.mock(ProjectRepository.class);
        membership = Mockito.mock(MembershipService.class);
        publisher = Mockito.mock(ApplicationEventPublisher.class);
        service = new SlaService(policies, tasks, members, projects, membership,
                Mockito.mock(AuditService.class), publisher);
        Mockito.when(projects.existsById(1L)).thenReturn(true);
        Mockito.when(policies.save(Mockito.any(SlaPolicy.class))).thenAnswer(inv -> {
            SlaPolicy p = inv.getArgument(0);
            if (p.getId() == null) {
                p.setId(4L);
            }
            return p;
        });
        Mockito.when(tasks.save(Mockito.any(Task.class))).thenAnswer(inv -> inv.getArgument(0));
        Mockito.when(members.findByProjectIdOrderByIdAsc(1L)).thenReturn(Arrays.asList(
                new ProjectMember(1L, "cory", ProjectRole.CONTRIBUTOR),
                new ProjectMember(1L, "olivia", ProjectRole.OWNER)));
    }

    private SlaPolicyRequest req(Integer start, Integer resolve) {
        SlaPolicyRequest r = new SlaPolicyRequest();
        r.setStartWithinMinutes(start);
        r.setResolveWithinMinutes(resolve);
        return r;
    }

    private void policy(TaskPriority priority, int start, int resolve) {
        SlaPolicy p = new SlaPolicy();
        p.setId(1L);
        p.setProjectId(1L);
        p.setPriority(priority);
        p.setStartWithinMinutes(start);
        p.setResolveWithinMinutes(resolve);
        Mockito.when(policies.findByProjectIdOrderByIdAsc(1L)).thenReturn(Collections.singletonList(p));
    }

    private Task task(long id, TaskStatus status, TaskPriority priority, long ageMinutes) {
        Task t = new Task();
        t.setId(id);
        t.setTitle("T" + id);
        t.setStatus(status);
        t.setPriority(priority);
        t.setCreatedAt(now.minusMinutes(ageMinutes));
        return t;
    }

    @Test
    void upsertCreatesPolicy() {
        Mockito.when(policies.findByProjectIdAndPriority(1L, TaskPriority.URGENT)).thenReturn(Optional.empty());
        SlaPolicyResponse r = service.upsert(1L, TaskPriority.URGENT, req(120, 1440));
        assertEquals(120, r.getStartWithinMinutes());
        assertEquals(1440, r.getResolveWithinMinutes());
        assertEquals(TaskPriority.URGENT, r.getPriority());
    }

    @Test
    void upsertUpdatesExisting() {
        SlaPolicy existing = new SlaPolicy();
        existing.setId(9L);
        existing.setProjectId(1L);
        existing.setPriority(TaskPriority.HIGH);
        Mockito.when(policies.findByProjectIdAndPriority(1L, TaskPriority.HIGH)).thenReturn(Optional.of(existing));
        SlaPolicyResponse r = service.upsert(1L, TaskPriority.HIGH, req(30, 60));
        assertEquals(9L, r.getId().longValue());
        assertEquals(30, r.getStartWithinMinutes());
    }

    @Test
    void upsertValidation() {
        assertThrows(InvalidRequestException.class, () -> service.upsert(1L, TaskPriority.HIGH, req(0, 10)));
        assertThrows(InvalidRequestException.class, () -> service.upsert(1L, TaskPriority.HIGH, req(20, 10)));
        assertThrows(InvalidRequestException.class, () -> service.upsert(1L, TaskPriority.HIGH, req(null, 10)));
        assertThrows(ResourceNotFoundException.class, () -> service.upsert(2L, TaskPriority.HIGH, req(1, 2)));
    }

    @Test
    void nonOwnerIsForbidden() {
        Mockito.doThrow(new ForbiddenOperationException("no")).when(membership).requireOwnerOrAdmin(1L);
        assertThrows(ForbiddenOperationException.class, () -> service.upsert(1L, TaskPriority.HIGH, req(1, 2)));
        assertThrows(ForbiddenOperationException.class, () -> service.delete(1L, TaskPriority.HIGH));
        assertThrows(ForbiddenOperationException.class, () -> service.check(1L, now));
    }

    @Test
    void deleteMissingPolicyIsNotFound() {
        Mockito.when(policies.findByProjectIdAndPriority(1L, TaskPriority.LOW)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.delete(1L, TaskPriority.LOW));
    }

    @Test
    void startBreachEscalatesAndReassignsToOwnerOnce() {
        policy(TaskPriority.HIGH, 60, 600);
        Task t = task(1L, TaskStatus.TODO, TaskPriority.HIGH, 120);
        Mockito.when(tasks.findByProjectId(1L)).thenReturn(Collections.singletonList(t));
        SlaCheckResponse r = service.check(1L, now);
        assertEquals(1, r.getEscalated());
        assertEquals(TaskPriority.URGENT, t.getPriority());
        assertEquals("olivia", t.getAssigneeEmail());
        assertTrue(t.isSlaStartBreached());
        assertFalse(t.isSlaResolveBreached());
        Mockito.verify(publisher).publishEvent(Mockito.any(TaskAssignedEvent.class));
        SlaCheckResponse again = service.check(1L, now);
        assertEquals(0, again.getEscalated());
    }

    @Test
    void resolveBreachAppliesToStartedTasks() {
        policy(TaskPriority.LOW, 10, 100);
        Task t = task(2L, TaskStatus.IN_PROGRESS, TaskPriority.LOW, 200);
        Mockito.when(tasks.findByProjectId(1L)).thenReturn(Collections.singletonList(t));
        SlaCheckResponse r = service.check(1L, now);
        assertEquals(1, r.getEscalated());
        assertEquals(TaskPriority.MEDIUM, t.getPriority());
        assertTrue(t.isSlaResolveBreached());
        assertFalse(t.isSlaStartBreached());
    }

    @Test
    void ignoresDoneBacklogNoPolicyAndWithinSla() {
        policy(TaskPriority.HIGH, 60, 600);
        List<Task> list = new ArrayList<>();
        list.add(task(1L, TaskStatus.DONE, TaskPriority.HIGH, 5000));
        list.add(task(2L, TaskStatus.BACKLOG, TaskPriority.HIGH, 5000));
        list.add(task(3L, TaskStatus.TODO, TaskPriority.LOW, 5000));
        list.add(task(4L, TaskStatus.TODO, TaskPriority.HIGH, 30));
        Mockito.when(tasks.findByProjectId(1L)).thenReturn(list);
        SlaCheckResponse r = service.check(1L, now);
        assertEquals(0, r.getEscalated());
        assertEquals(2, r.getChecked());
    }

    @Test
    void urgentStaysUrgentButIsReassigned() {
        policy(TaskPriority.URGENT, 120, 1440);
        Task t = task(5L, TaskStatus.TODO, TaskPriority.URGENT, 130);
        Mockito.when(tasks.findByProjectId(1L)).thenReturn(Collections.singletonList(t));
        assertEquals(1, service.check(1L, now).getEscalated());
        assertEquals(TaskPriority.URGENT, t.getPriority());
        assertEquals("olivia", t.getAssigneeEmail());
    }

    @Test
    void noOwnerStillEscalates() {
        Mockito.when(members.findByProjectIdOrderByIdAsc(1L)).thenReturn(Collections.emptyList());
        policy(TaskPriority.MEDIUM, 10, 20);
        Task t = task(6L, TaskStatus.TODO, TaskPriority.MEDIUM, 100);
        Mockito.when(tasks.findByProjectId(1L)).thenReturn(Collections.singletonList(t));
        assertEquals(1, service.check(1L, now).getEscalated());
        assertEquals(TaskPriority.HIGH, t.getPriority());
        assertEquals(null, t.getAssigneeEmail());
    }

    @Test
    void checkMissingProjectIsNotFound() {
        assertThrows(ResourceNotFoundException.class, () -> service.check(2L, now));
    }
}
