package com.research.tasktracker.service;

import com.research.tasktracker.dto.LabelSnapshotDto;
import com.research.tasktracker.dto.ProjectImportRequest;
import com.research.tasktracker.dto.ProjectImportResponse;
import com.research.tasktracker.dto.ProjectSnapshotData;
import com.research.tasktracker.dto.ProjectSnapshotResponse;
import com.research.tasktracker.dto.SprintSnapshotDto;
import com.research.tasktracker.dto.TaskChecklistItemDto;
import com.research.tasktracker.dto.TaskCommentSnapshotDto;
import com.research.tasktracker.dto.TaskSnapshotDto;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.ConflictResolutionStrategy;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskChecklistItem;
import com.research.tasktracker.model.TaskComment;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskCommentRepository;
import com.research.tasktracker.repository.TaskRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
class ProjectExportImportServiceTest {

    @Mock
    private ProjectService projectService;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private LabelRepository labelRepository;

    @Mock
    private SprintRepository sprintRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private TaskCommentRepository taskCommentRepository;

    @Mock
    private AuditLogService auditLogService;

    private ProjectExportImportService exportImportService;

    @BeforeEach
    void setUp() {
        exportImportService = new ProjectExportImportService(
                projectService,
                projectRepository,
                labelRepository,
                sprintRepository,
                taskRepository,
                taskCommentRepository,
                auditLogService
        );
    }

    @Test
    void exportProject_shouldBuildNestedSnapshotIncludingLabelsSprintsTasksAndComments() {
        Project project = new Project("Export Proj", "Full snapshot", "owner@team.com");
        project.setId(1L);
        Label bug = new Label(project, "Bug", "#FF0000");
        bug.setId(10L);
        Sprint sprint = new Sprint(project, "Sprint 1", "Goal", SprintStatus.ACTIVE,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 14));
        sprint.setId(20L);

        Task parent = new Task(project, "Parent Task", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, null, "alice@team.com");
        parent.setId(100L);
        parent.setSprint(sprint);
        parent.getLabels().add(bug);
        parent.getChecklistItems().add(new TaskChecklistItem("Step 1", true));

        Task child = new Task(project, "Child Task", null, TaskStatus.TODO, TaskPriority.MEDIUM, null, null);
        child.setId(101L);
        child.setParentTask(parent);
        child.getBlockedBy().add(parent);

        TaskComment comment = new TaskComment(parent, "alice@team.com", "Alice", "Looks good", Collections.emptyList());
        comment.setId(200L);

        when(projectService.findProjectEntityById(1L)).thenReturn(project);
        when(labelRepository.findByProjectIdOrderByNameAscIdAsc(1L)).thenReturn(Collections.singletonList(bug));
        when(sprintRepository.findByProjectIdOrderByStartDateAscIdAsc(1L)).thenReturn(Collections.singletonList(sprint));
        when(taskRepository.findByProjectId(1L)).thenReturn(Arrays.asList(parent, child));
        when(taskCommentRepository.findByTaskIdOrderByCreatedAtAscIdAsc(100L)).thenReturn(Collections.singletonList(comment));
        when(taskCommentRepository.findByTaskIdOrderByCreatedAtAscIdAsc(101L)).thenReturn(Collections.emptyList());

        ProjectSnapshotResponse snapshot = exportImportService.exportProject(1L);

        assertEquals("1.0", snapshot.getSnapshotVersion());
        assertEquals("Export Proj", snapshot.getProject().getName());
        assertEquals(1, snapshot.getLabels().size());
        assertEquals(1, snapshot.getSprints().size());
        assertEquals(2, snapshot.getTasks().size());
        assertEquals(1, snapshot.getTasks().get(0).getComments().size());
        assertEquals("Looks good", snapshot.getTasks().get(0).getComments().get(0).getContent());
        assertEquals(100L, snapshot.getTasks().get(1).getParentTaskOriginalId());
        assertEquals(Collections.singletonList(100L), snapshot.getTasks().get(1).getBlockerTaskOriginalIds());
    }

    @Test
    void importProject_withConflictSkipOverwriteAndDuplicate_shouldExecuteStrategy() {
        Project existing = new Project("Alpha", "Old", "old@team.com");
        existing.setId(5L);

        ProjectSnapshotResponse snapshot = buildSampleSnapshot("Alpha");
        when(projectRepository.findAll()).thenReturn(Collections.singletonList(existing));

        // 1. SKIP
        ProjectImportResponse skipRes = exportImportService.importProject(
                new ProjectImportRequest(snapshot, ConflictResolutionStrategy.SKIP));
        assertEquals("SKIPPED", skipRes.getOutcome());
        assertTrue(skipRes.isConflictDetected());
        assertEquals(5L, skipRes.getProjectId());
        assertEquals(0, skipRes.getImportedTaskCount());
        verify(projectRepository, never()).save(any(Project.class));

        // 2. DUPLICATE
        when(projectRepository.save(any(Project.class))).thenAnswer(inv -> {
            Project p = inv.getArgument(0);
            if (p.getId() == null) {
                p.setId(6L);
            }
            return p;
        });
        when(labelRepository.save(any(Label.class))).thenAnswer(inv -> inv.getArgument(0));
        when(sprintRepository.save(any(Sprint.class))).thenAnswer(inv -> inv.getArgument(0));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));
        when(taskCommentRepository.save(any(TaskComment.class))).thenAnswer(inv -> inv.getArgument(0));

        ProjectImportResponse dupRes = exportImportService.importProject(
                new ProjectImportRequest(snapshot, ConflictResolutionStrategy.DUPLICATE));
        assertEquals("DUPLICATED", dupRes.getOutcome());
        assertTrue(dupRes.isConflictDetected());
        assertEquals("Alpha (Copy)", dupRes.getProjectName());
        assertEquals(1, dupRes.getImportedLabelCount());
        assertEquals(1, dupRes.getImportedSprintCount());
        assertEquals(1, dupRes.getImportedTaskCount());
        assertEquals(1, dupRes.getImportedCommentCount());
        verify(auditLogService).record(eq("Project"), eq(6L), eq(AuditAction.CREATE), contains("DUPLICATED"));

        // 3. OVERWRITE
        ProjectImportResponse overwriteRes = exportImportService.importProject(
                new ProjectImportRequest(snapshot, ConflictResolutionStrategy.OVERWRITE));
        assertEquals("OVERWRITTEN", overwriteRes.getOutcome());
        assertTrue(overwriteRes.isConflictDetected());
        assertEquals(5L, overwriteRes.getProjectId());
        verify(auditLogService).record(eq("Project"), eq(5L), eq(AuditAction.UPDATE), contains("OVERWRITTEN"));
    }

    @Test
    void importProject_whenNoConflictOrInvalidSnapshot_shouldCreateOrReject() {
        ProjectSnapshotResponse validSnapshot = buildSampleSnapshot("Fresh Project");
        when(projectRepository.findAll()).thenReturn(Collections.emptyList());
        when(projectRepository.save(any(Project.class))).thenAnswer(inv -> {
            Project p = inv.getArgument(0);
            p.setId(10L);
            return p;
        });
        when(labelRepository.save(any(Label.class))).thenAnswer(inv -> inv.getArgument(0));
        when(sprintRepository.save(any(Sprint.class))).thenAnswer(inv -> inv.getArgument(0));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));
        when(taskCommentRepository.save(any(TaskComment.class))).thenAnswer(inv -> inv.getArgument(0));

        ProjectImportResponse created = exportImportService.importProject(new ProjectImportRequest(validSnapshot, null));
        assertEquals("CREATED", created.getOutcome());
        assertFalse(created.isConflictDetected());
        assertEquals(ConflictResolutionStrategy.SKIP, created.getConflictStrategy());

        when(projectService.findProjectEntityById(999L)).thenThrow(new ResourceNotFoundException("Missing"));
        assertThrows(ResourceNotFoundException.class, () -> exportImportService.exportProject(999L));

        assertThrows(IllegalArgumentException.class, () -> exportImportService.importProject(null));
        ProjectSnapshotResponse badCycle = buildSampleSnapshot("Cycle");
        badCycle.getTasks().get(0).setParentTaskOriginalId(100L);
        assertThrows(IllegalArgumentException.class,
                () -> exportImportService.importProject(new ProjectImportRequest(badCycle, ConflictResolutionStrategy.SKIP)));
    }

    private ProjectSnapshotResponse buildSampleSnapshot(String projectName) {
        ProjectSnapshotData proj = new ProjectSnapshotData(1L, projectName, "Desc", "owner@team.com", false, null, LocalDateTime.now());
        LabelSnapshotDto label = new LabelSnapshotDto(10L, "Bug", "#FF0000", LocalDateTime.now());
        SprintSnapshotDto sprint = new SprintSnapshotDto(20L, "Sprint 1", "Goal", SprintStatus.ACTIVE,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 14), LocalDateTime.now(), null);
        TaskCommentSnapshotDto comment = new TaskCommentSnapshotDto(
                200L, "alice@team.com", "Alice", "Note", Collections.emptyList(), LocalDateTime.now(), LocalDateTime.now());
        TaskSnapshotDto task = new TaskSnapshotDto(
                100L, "Task 1", "Details", TaskStatus.TODO, TaskPriority.HIGH, null, "alice@team.com", 4.0,
                null, null, 20L, Collections.singletonList("Bug"), Collections.emptyList(),
                Collections.singletonList(new TaskChecklistItemDto("Check", false)),
                Collections.singletonList(comment), LocalDateTime.now(), null, null);
        return new ProjectSnapshotResponse(
                "1.0",
                LocalDateTime.now(),
                proj,
                Collections.singletonList(label),
                Collections.singletonList(sprint),
                Collections.singletonList(task)
        );
    }
}
