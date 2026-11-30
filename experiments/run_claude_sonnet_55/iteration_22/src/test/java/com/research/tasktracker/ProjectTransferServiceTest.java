package com.research.tasktracker;

import com.research.tasktracker.dto.ImportResultResponse;
import com.research.tasktracker.dto.ImportStrategy;
import com.research.tasktracker.dto.PortfolioReport;
import com.research.tasktracker.dto.ProjectSnapshot;
import com.research.tasktracker.model.Comment;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.CommentRepository;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskDependencyRepository;
import com.research.tasktracker.repository.TaskLabelRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.service.AuditService;
import com.research.tasktracker.service.ForbiddenOperationException;
import com.research.tasktracker.service.InvalidRequestException;
import com.research.tasktracker.service.LabelService;
import com.research.tasktracker.service.MembershipService;
import com.research.tasktracker.service.PortfolioService;
import com.research.tasktracker.service.ProjectService;
import com.research.tasktracker.service.ProjectTransferService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProjectTransferServiceTest {

    private ProjectRepository projects;
    private TaskRepository tasks;
    private SprintRepository sprints;
    private LabelRepository labels;
    private TaskLabelRepository taskLabels;
    private TaskDependencyRepository deps;
    private CommentRepository comments;
    private LabelService labelService;
    private ProjectTransferService service;
    private final AtomicLong ids = new AtomicLong(100);

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        projects = Mockito.mock(ProjectRepository.class);
        tasks = Mockito.mock(TaskRepository.class);
        sprints = Mockito.mock(SprintRepository.class);
        labels = Mockito.mock(LabelRepository.class);
        taskLabels = Mockito.mock(TaskLabelRepository.class);
        deps = Mockito.mock(TaskDependencyRepository.class);
        comments = Mockito.mock(CommentRepository.class);
        labelService = Mockito.mock(LabelService.class);
        AuditService audit = Mockito.mock(AuditService.class);
        Mockito.when(audit.currentPrincipal()).thenReturn("boss");
        service = new ProjectTransferService(Mockito.mock(ProjectService.class), projects, tasks, sprints,
                labels, taskLabels, deps, comments, labelService, Mockito.mock(MembershipService.class), audit);
        Mockito.when(projects.save(Mockito.any(Project.class))).thenAnswer(inv -> {
            Project p = inv.getArgument(0);
            if (p.getId() == null) {
                p.setId(ids.incrementAndGet());
            }
            return p;
        });
        Mockito.when(tasks.save(Mockito.any(Task.class))).thenAnswer(inv -> {
            Task t = inv.getArgument(0);
            if (t.getId() == null) {
                t.setId(ids.incrementAndGet());
            }
            return t;
        });
        Mockito.when(sprints.save(Mockito.any(Sprint.class))).thenAnswer(inv -> {
            Sprint s = inv.getArgument(0);
            s.setId(ids.incrementAndGet());
            return s;
        });
        Mockito.when(labels.save(Mockito.any(Label.class))).thenAnswer(inv -> {
            Label l = inv.getArgument(0);
            l.setId(ids.incrementAndGet());
            return l;
        });
        Mockito.when(comments.save(Mockito.any(Comment.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void login(String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "boss", null, Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private ProjectSnapshot.TaskSnap task(String ref, String title) {
        ProjectSnapshot.TaskSnap t = new ProjectSnapshot.TaskSnap();
        t.setRef(ref);
        t.setTitle(title);
        return t;
    }

    private ProjectSnapshot snap() {
        ProjectSnapshot s = new ProjectSnapshot();
        s.setVersion(1);
        s.setName("Alpha");
        s.setTasks(new ArrayList<>(Arrays.asList(task("a", "A"), task("b", "B"))));
        s.getTasks().get(1).setParentRef("a");
        return s;
    }

    private Project existing() {
        Project p = new Project();
        p.setId(7L);
        p.setName("Alpha");
        Mockito.when(projects.findByNameIgnoreCase("Alpha")).thenReturn(Collections.singletonList(p));
        return p;
    }

    @Test
    void nonAdminIsForbidden() {
        login("MEMBER");
        assertThrows(ForbiddenOperationException.class,
                () -> service.importProject(snap(), ImportStrategy.SKIP));
    }

    @Test
    void invalidVersionAndRefsRejected() {
        login("ADMIN");
        ProjectSnapshot bad = snap();
        bad.setVersion(9);
        assertThrows(InvalidRequestException.class, () -> service.importProject(bad, ImportStrategy.SKIP));
        ProjectSnapshot dup = snap();
        dup.getTasks().get(1).setRef("a");
        assertThrows(InvalidRequestException.class, () -> service.importProject(dup, ImportStrategy.SKIP));
        ProjectSnapshot cyc = snap();
        cyc.getTasks().get(0).setParentRef("b");
        assertThrows(InvalidRequestException.class, () -> service.importProject(cyc, ImportStrategy.SKIP));
        assertThrows(InvalidRequestException.class, () -> service.importProject(null, ImportStrategy.SKIP));
        Mockito.verify(projects, Mockito.never()).save(Mockito.any(Project.class));
    }

    @Test
    void skipDoesNotWrite() {
        login("ADMIN");
        existing();
        ImportResultResponse r = service.importProject(snap(), ImportStrategy.SKIP);
        assertEquals("SKIPPED", r.getOutcome());
        assertEquals(7L, r.getProjectId().longValue());
        Mockito.verify(tasks, Mockito.never()).save(Mockito.any(Task.class));
    }

    @Test
    void defaultStrategyIsSkip() {
        login("ADMIN");
        existing();
        assertEquals("SKIPPED", service.importProject(snap(), null).getOutcome());
    }

    @Test
    void overwriteWipesAndRecreates() {
        login("ADMIN");
        Project p = existing();
        Task old = new Task();
        old.setId(1L);
        Mockito.when(tasks.findByProjectId(7L)).thenReturn(Collections.singletonList(old));
        ImportResultResponse r = service.importProject(snap(), ImportStrategy.OVERWRITE);
        assertEquals("OVERWRITTEN", r.getOutcome());
        assertEquals(2, r.getTasks());
        Mockito.verify(deps).deleteByTaskId(1L);
        Mockito.verify(labelService).removeAllForProject(7L);
        Mockito.verify(sprints).deleteByProjectId(7L);
        assertEquals(7L, p.getId().longValue());
    }

    @Test
    void duplicateCreatesCopyName() {
        login("ADMIN");
        existing();
        ImportResultResponse r = service.importProject(snap(), ImportStrategy.DUPLICATE);
        assertEquals("CREATED", r.getOutcome());
        assertEquals("Alpha (copy)", r.getProjectName());
        assertEquals(2, r.getTasks());
    }

    @Test
    void freshImportKeepsName() {
        login("ADMIN");
        ImportResultResponse r = service.importProject(snap(), ImportStrategy.DUPLICATE);
        assertEquals("Alpha", r.getProjectName());
    }

    @Test
    void portfolioComputesRatesAndSkipsDeleted() {
        MembershipService membership = Mockito.mock(MembershipService.class);
        AuditService audit = Mockito.mock(AuditService.class);
        Mockito.when(membership.isAdmin()).thenReturn(true);
        Mockito.when(membership.canAccess(Mockito.anyLong(), Mockito.any(), Mockito.eq(true))).thenReturn(true);
        Project p = new Project();
        p.setId(1L);
        p.setName("P");
        Project gone = new Project();
        gone.setId(2L);
        gone.setName("G");
        gone.setDeletedAt(java.time.LocalDateTime.now());
        Mockito.when(projects.findAll()).thenReturn(Arrays.asList(gone, p));
        Task done = new Task();
        done.setStatus(TaskStatus.DONE);
        Task late = new Task();
        late.setStatus(TaskStatus.TODO);
        late.setDueDate(LocalDate.of(2030, 1, 1));
        Task archived = new Task();
        archived.setStatus(TaskStatus.ARCHIVED);
        Mockito.when(tasks.findByProjectId(1L)).thenReturn(Arrays.asList(done, late, archived));
        PortfolioService ps = new PortfolioService(projects, tasks, sprints, membership, audit);
        PortfolioReport r = ps.report(LocalDate.of(2030, 6, 1));
        assertEquals(1, r.getProjectCount());
        assertEquals(2, r.getTotalTasks());
        assertEquals(1, r.getOverdueTasks());
        assertEquals(0.5, r.getCompletionRate());
    }
}
