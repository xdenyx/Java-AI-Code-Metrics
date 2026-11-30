package com.research.tasktracker.service;

import com.research.tasktracker.dto.ImportProjectRequest;
import com.research.tasktracker.dto.ImportResult;
import com.research.tasktracker.dto.LabelData;
import com.research.tasktracker.dto.ProjectData;
import com.research.tasktracker.dto.ProjectSnapshot;
import com.research.tasktracker.dto.SprintData;
import com.research.tasktracker.dto.TaskData;
import com.research.tasktracker.exception.ForbiddenOperationException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.ConflictStrategy;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskComment;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskCommentRepository;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ExportImportServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private SprintRepository sprintRepository;

    @Mock
    private LabelRepository labelRepository;

    @Mock
    private TaskCommentRepository commentRepository;

    @Mock
    private MembershipService membershipService;

    @InjectMocks
    private ExportImportService service;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void auth(String email, String... roles) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(email, null,
                        AuthorityUtils.createAuthorityList(roles)));
    }

    @Test
    void exportThrowsWhenProjectMissing() {
        auth("admin@example.com", "ROLE_ADMIN");
        when(projectRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.exportProject(99L));
    }

    @Test
    void exportThrowsForbiddenWhenNonMemberAndNotAdmin() {
        auth("outsider@example.com", "ROLE_MEMBER");
        Project project = new Project("Alpha", "d");
        project.setId(1L);
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        doThrow(new ForbiddenOperationException("not a member")).when(membershipService).requireAccess(1L);

        assertThrows(ForbiddenOperationException.class, () -> service.exportProject(1L));
    }

    @Test
    void exportForAdminSkipsMembershipCheck() {
        auth("admin@example.com", "ROLE_ADMIN");
        Project project = new Project("Alpha", "d");
        project.setId(1L);
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(labelRepository.findByProjectIdOrderByNameAsc(1L)).thenReturn(new ArrayList<>());
        when(sprintRepository.findByProjectIdOrderByIdAsc(1L)).thenReturn(new ArrayList<>());
        when(taskRepository.findByProjectId(1L)).thenReturn(new ArrayList<>());

        ProjectSnapshot snapshot = service.exportProject(1L);

        assertNotNull(snapshot);
        assertEquals("Alpha", snapshot.getProject().getName());
        verify(membershipService, never()).requireAccess(anyLong());
    }

    @Test
    void exportIncludesTasksLabelsSprintsAndComments() {
        auth("admin@example.com", "ROLE_ADMIN");
        Project project = new Project("Alpha", "d");
        project.setId(1L);
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));

        Label label = new Label();
        label.setId(5L);
        label.setProject(project);
        label.setName("Bug");
        label.setColor("#FF0000");
        when(labelRepository.findByProjectIdOrderByNameAsc(1L)).thenReturn(List.of(label));

        Sprint sprint = new Sprint(project, "S1");
        sprint.setId(2L);
        when(sprintRepository.findByProjectIdOrderByIdAsc(1L)).thenReturn(List.of(sprint));

        Task task = new Task(project, "T1");
        task.setId(10L);
        task.setStatus(TaskStatus.TODO);
        task.addLabel(label);
        task.setSprint(sprint);
        when(taskRepository.findByProjectId(1L)).thenReturn(List.of(task));

        TaskComment comment = new TaskComment(task, "a@example.com", "hello");
        comment.setId(50L);
        when(commentRepository.findByTaskIdOrderByCreatedAtAsc(10L)).thenReturn(List.of(comment));

        ProjectSnapshot snapshot = service.exportProject(1L);

        assertEquals(1, snapshot.getLabels().size());
        assertEquals(1, snapshot.getSprints().size());
        assertEquals(1, snapshot.getTasks().size());
        assertEquals(1, snapshot.getComments().size());
        assertEquals(5L, snapshot.getTasks().get(0).getLabelIds().get(0));
        assertEquals(2L, snapshot.getTasks().get(0).getSprintId());
        assertEquals("hello", snapshot.getComments().get(0).getContent());
    }

    @Test
    void importRejectsNullRequest() {
        assertThrows(IllegalArgumentException.class, () -> service.importProject(null));
    }

    @Test
    void importRejectsNullSnapshot() {
        ImportProjectRequest request = new ImportProjectRequest();

        assertThrows(IllegalArgumentException.class, () -> service.importProject(request));
    }

    @Test
    void importRejectsNullProjectInSnapshot() {
        ImportProjectRequest request = new ImportProjectRequest();
        request.setSnapshot(new ProjectSnapshot());

        assertThrows(IllegalArgumentException.class, () -> service.importProject(request));
    }

    @Test
    void importRejectsBlankProjectName() {
        ImportProjectRequest request = new ImportProjectRequest();
        ProjectSnapshot snapshot = new ProjectSnapshot();
        ProjectData data = new ProjectData();
        data.setName("   ");
        snapshot.setProject(data);
        request.setSnapshot(snapshot);

        assertThrows(IllegalArgumentException.class, () -> service.importProject(request));
    }

    @Test
    void importSkipWhenProjectExistsReturnsExisting() {
        Project existing = new Project("Alpha", "d");
        existing.setId(9L);
        when(projectRepository.findFirstByNameIgnoreCase("Alpha")).thenReturn(Optional.of(existing));

        ImportProjectRequest request = new ImportProjectRequest();
        ProjectSnapshot snapshot = new ProjectSnapshot();
        ProjectData data = new ProjectData();
        data.setName("Alpha");
        snapshot.setProject(data);
        request.setSnapshot(snapshot);
        request.setConflictStrategy(ConflictStrategy.SKIP);

        ImportResult result = service.importProject(request);

        assertEquals(9L, result.getProjectId());
        assertFalse(result.isProjectCreated());
        assertEquals(ConflictStrategy.SKIP, result.getStrategy());
        verify(projectRepository, never()).save(any(Project.class));
    }

    @Test
    void importCreatesNewProjectWhenNoConflict() {
        when(projectRepository.findFirstByNameIgnoreCase("Alpha")).thenReturn(Optional.empty());
        when(projectRepository.save(any(Project.class))).thenAnswer(inv -> {
            Project p = inv.getArgument(0);
            p.setId(20L);
            return p;
        });
        when(labelRepository.findByProjectIdAndNameIgnoreCase(any(), any())).thenReturn(Optional.empty());
        when(sprintRepository.findByProjectIdAndNameIgnoreCase(any(), any())).thenReturn(Optional.empty());
        when(taskRepository.findByProjectId(20L)).thenReturn(new ArrayList<>());

        ImportProjectRequest request = new ImportProjectRequest();
        ProjectSnapshot snapshot = new ProjectSnapshot();
        ProjectData data = new ProjectData();
        data.setName("Alpha");
        data.setDescription("new");
        snapshot.setProject(data);
        request.setSnapshot(snapshot);

        ImportResult result = service.importProject(request);

        assertEquals(20L, result.getProjectId());
        assertTrue(result.isProjectCreated());
        assertEquals(ConflictStrategy.SKIP, result.getStrategy());
    }

    @Test
    void importDuplicateCreatesNewProjectWithSuffixedName() {
        Project existing = new Project("Alpha", "d");
        existing.setId(9L);
        when(projectRepository.findFirstByNameIgnoreCase("Alpha")).thenReturn(Optional.of(existing));
        when(projectRepository.findFirstByNameIgnoreCase("Alpha (imported)")).thenReturn(Optional.empty());
        when(projectRepository.save(any(Project.class))).thenAnswer(inv -> {
            Project p = inv.getArgument(0);
            p.setId(30L);
            return p;
        });

        ImportProjectRequest request = new ImportProjectRequest();
        ProjectSnapshot snapshot = new ProjectSnapshot();
        ProjectData data = new ProjectData();
        data.setName("Alpha");
        snapshot.setProject(data);
        request.setSnapshot(snapshot);
        request.setConflictStrategy(ConflictStrategy.DUPLICATE);

        ImportResult result = service.importProject(request);

        assertEquals(30L, result.getProjectId());
        assertTrue(result.isProjectCreated());
        assertEquals("Alpha (imported)", result.getProjectName());
    }

    @Test
    void importOverwriteUpdatesExistingProject() {
        Project existing = new Project("Alpha", "old");
        existing.setId(9L);
        when(projectRepository.findFirstByNameIgnoreCase("Alpha")).thenReturn(Optional.of(existing));
        when(projectRepository.save(any(Project.class))).thenAnswer(inv -> inv.getArgument(0));

        ImportProjectRequest request = new ImportProjectRequest();
        ProjectSnapshot snapshot = new ProjectSnapshot();
        ProjectData data = new ProjectData();
        data.setName("Alpha");
        data.setDescription("new desc");
        snapshot.setProject(data);
        request.setSnapshot(snapshot);
        request.setConflictStrategy(ConflictStrategy.OVERWRITE);

        ImportResult result = service.importProject(request);

        assertEquals(9L, result.getProjectId());
        assertFalse(result.isProjectCreated());
        assertEquals("new desc", existing.getDescription());
    }
}
