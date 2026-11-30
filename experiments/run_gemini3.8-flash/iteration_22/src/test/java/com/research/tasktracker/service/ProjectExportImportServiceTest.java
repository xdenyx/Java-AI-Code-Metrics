package com.research.tasktracker.service;

import com.research.tasktracker.dto.ExportChecklistItemDto;
import com.research.tasktracker.dto.ExportCommentDto;
import com.research.tasktracker.dto.ExportLabelDto;
import com.research.tasktracker.dto.ExportSprintDto;
import com.research.tasktracker.dto.ExportTaskDto;
import com.research.tasktracker.dto.ExportWorkLogDto;
import com.research.tasktracker.dto.ImportStrategy;
import com.research.tasktracker.dto.LabelRequest;
import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.dto.ProjectExportResponse;
import com.research.tasktracker.dto.ProjectImportRequest;
import com.research.tasktracker.dto.ProjectImportResponse;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.dto.SprintRequest;
import com.research.tasktracker.dto.SprintResponse;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.dto.WorkLogRequest;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
@WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
public class ProjectExportImportServiceTest {

    @Autowired
    private ProjectExportImportService exportImportService;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private TaskService taskService;

    @Autowired
    private LabelService labelService;

    @Autowired
    private SprintService sprintService;

    @Autowired
    private CommentService commentService;

    @Autowired
    private WorkLogService workLogService;

    private Long projectId;

    @BeforeEach
    public void setup() {
        ProjectResponse project = projectService.createProject(new ProjectRequest("Full Export Project", "For testing export import", "owner@example.com"));
        this.projectId = project.getId();

        LabelResponse label1 = labelService.createLabel(projectId, new LabelRequest("Backend", "#007ACC"));
        LabelResponse label2 = labelService.createLabel(projectId, new LabelRequest("Urgent", "#FF0000"));

        SprintResponse sprint1 = sprintService.createSprint(projectId, new SprintRequest("Sprint 1", "Deliver MVP", SprintStatus.PLANNED, LocalDate.now(), LocalDate.now().plusDays(14)));

        TaskRequest t1Req = new TaskRequest("Database Setup", "Configure DB tables", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, LocalDate.now().plusDays(3), "db@example.com");
        t1Req.setEstimatedHours(8.0);
        t1Req.setSprintId(sprint1.getId());
        t1Req.setLabelIds(List.of(label1.getId(), label2.getId()));
        t1Req.setChecklist(List.of("Schema design", "Flyway migration"));
        TaskResponse t1 = taskService.createTask(projectId, t1Req);

        workLogService.createWorkLog(t1.getId(), new WorkLogRequest(4.0, LocalDate.now(), "Wrote migrations"));
        commentService.createComment(t1.getId(), new com.research.tasktracker.dto.CommentRequest("Initial db comment"));

        TaskRequest t2Req = new TaskRequest("API Implementation", "REST controllers", TaskStatus.TODO, TaskPriority.MEDIUM, LocalDate.now().plusDays(7), "api@example.com");
        t2Req.setEstimatedHours(12.0);
        t2Req.setParentTaskId(t1.getId());
        t2Req.setBlockerTaskIds(List.of(t1.getId()));
        taskService.createTask(projectId, t2Req);
    }

    @Test
    public void testExportProjectProducesCompleteSnapshot() {
        ProjectExportResponse snapshot = exportImportService.exportProject(projectId);

        assertNotNull(snapshot);
        assertEquals(projectId, snapshot.getProjectId());
        assertEquals("Full Export Project", snapshot.getName());
        assertEquals("owner@example.com", snapshot.getOwnerEmail());
        assertEquals(2, snapshot.getLabels().size());
        assertEquals(1, snapshot.getSprints().size());
        assertEquals(2, snapshot.getTasks().size());

        ExportTaskDto dbTask = snapshot.getTasks().stream()
                .filter(t -> t.getTitle().equals("Database Setup"))
                .findFirst().orElseThrow();
        assertEquals(TaskStatus.IN_PROGRESS, dbTask.getStatus());
        assertEquals(TaskPriority.HIGH, dbTask.getPriority());
        assertEquals("Sprint 1", dbTask.getSprintName());
        assertEquals(2, dbTask.getLabelNames().size());
        assertEquals(2, dbTask.getChecklist().size());
        assertEquals(1, dbTask.getComments().size());
        assertEquals(1, dbTask.getWorkLogs().size());

        ExportTaskDto apiTask = snapshot.getTasks().stream()
                .filter(t -> t.getTitle().equals("API Implementation"))
                .findFirst().orElseThrow();
        assertEquals("Database Setup", apiTask.getParentTaskTitle());
        assertTrue(apiTask.getBlockerTaskTitles().contains("Database Setup"));
    }

    @Test
    public void testImportProjectWithSkipStrategy() {
        ProjectExportResponse snapshot = exportImportService.exportProject(projectId);

        // Add a new task to snapshot and modify existing task in snapshot
        ExportTaskDto existingTaskDto = snapshot.getTasks().get(0);
        existingTaskDto.setDescription("Modified description that should be skipped");

        ExportTaskDto newTaskDto = new ExportTaskDto();
        newTaskDto.setTitle("Brand New Task");
        newTaskDto.setDescription("Should be imported");
        newTaskDto.setStatus(TaskStatus.TODO);
        newTaskDto.setPriority(TaskPriority.LOW);
        snapshot.getTasks().add(newTaskDto);

        ProjectImportRequest importRequest = new ProjectImportRequest(snapshot, ImportStrategy.SKIP);
        ProjectImportResponse importResponse = exportImportService.importProject(projectId, importRequest, ImportStrategy.SKIP);

        assertNotNull(importResponse);
        assertEquals(ImportStrategy.SKIP, importResponse.getStrategy());
        assertEquals(2, importResponse.getTasksSkipped());
        assertEquals(1, importResponse.getTasksCreated());

        // Verify that existing task's description was not overwritten
        List<TaskResponse> tasks = taskService.getTasksByProjectId(projectId);
        assertEquals(3, tasks.size());
        TaskResponse dbTask = tasks.stream().filter(t -> t.getTitle().equals("Database Setup")).findFirst().orElseThrow();
        assertEquals("Configure DB tables", dbTask.getDescription());
    }

    @Test
    public void testImportProjectWithOverwriteStrategy() {
        ProjectExportResponse snapshot = exportImportService.exportProject(projectId);

        ExportTaskDto existingTaskDto = snapshot.getTasks().stream()
                .filter(t -> t.getTitle().equals("Database Setup"))
                .findFirst().orElseThrow();
        existingTaskDto.setDescription("Overwritten Database Setup");
        existingTaskDto.setPriority(TaskPriority.URGENT);

        ProjectImportRequest importRequest = new ProjectImportRequest(snapshot, ImportStrategy.OVERWRITE);
        ProjectImportResponse importResponse = exportImportService.importProject(projectId, importRequest, ImportStrategy.OVERWRITE);

        assertNotNull(importResponse);
        assertEquals(ImportStrategy.OVERWRITE, importResponse.getStrategy());
        assertEquals(2, importResponse.getTasksOverwritten());
        assertEquals(0, importResponse.getTasksSkipped());

        List<TaskResponse> tasks = taskService.getTasksByProjectId(projectId);
        assertEquals(2, tasks.size());
        TaskResponse dbTask = tasks.stream().filter(t -> t.getTitle().equals("Database Setup")).findFirst().orElseThrow();
        assertEquals("Overwritten Database Setup", dbTask.getDescription());
        assertEquals(TaskPriority.URGENT, dbTask.getPriority());
    }

    @Test
    public void testImportProjectWithDuplicateStrategy() {
        ProjectExportResponse snapshot = exportImportService.exportProject(projectId);

        ProjectImportRequest importRequest = new ProjectImportRequest(snapshot, ImportStrategy.DUPLICATE);
        ProjectImportResponse importResponse = exportImportService.importProject(projectId, importRequest, ImportStrategy.DUPLICATE);

        assertNotNull(importResponse);
        assertEquals(ImportStrategy.DUPLICATE, importResponse.getStrategy());
        assertEquals(2, importResponse.getTasksCreated());

        List<TaskResponse> tasks = taskService.getTasksByProjectId(projectId);
        assertEquals(4, tasks.size()); // 2 original + 2 duplicated
    }

    @Test
    public void testImportProjectAsNewProject() {
        ProjectExportResponse snapshot = exportImportService.exportProject(projectId);
        snapshot.setName("Cloned Imported Project");

        ProjectImportRequest importRequest = new ProjectImportRequest(snapshot, ImportStrategy.SKIP);
        ProjectImportResponse importResponse = exportImportService.importProject(null, importRequest, ImportStrategy.SKIP);

        assertNotNull(importResponse);
        assertNotNull(importResponse.getProjectId());
        assertFalse(importResponse.getProjectId().equals(projectId));
        assertEquals("Cloned Imported Project", importResponse.getProjectName());
        assertEquals(2, importResponse.getTasksCreated());
        assertEquals(2, importResponse.getLabelsImported());
        assertEquals(1, importResponse.getSprintsImported());
    }

    @Test
    public void testExportNonExistentProjectThrowsResourceNotFound() {
        assertThrows(ResourceNotFoundException.class, () -> exportImportService.exportProject(999999L));
    }

    @Test
    public void testImportNullSnapshotThrowsIllegalArgument() {
        assertThrows(IllegalArgumentException.class, () -> exportImportService.importProject(projectId, null, null));
        assertThrows(IllegalArgumentException.class, () -> exportImportService.importProject(projectId, new ProjectImportRequest(), null));
    }
}
