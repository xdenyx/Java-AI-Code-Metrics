package com.research.tasktracker.service;

import com.research.tasktracker.dto.LabelRequest;
import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.dto.ProjectLabelStatsResponse;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.DuplicateResourceException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.TaskRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
class LabelServiceTest {

    @Mock
    private LabelRepository labelRepository;

    @Mock
    private ProjectService projectService;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private AuditLogService auditLogService;

    private LabelService labelService;
    private TaskService taskService;

    private Project project1;
    private Project project2;

    @BeforeEach
    void setUp() {
        labelService = new LabelService(labelRepository, projectService, taskRepository, auditLogService);
        taskService = new TaskService(taskRepository, projectService, auditLogService, null, null, labelRepository);

        project1 = new Project("Project Alpha", "Main");
        project1.setId(1L);
        project2 = new Project("Project Beta", "Secondary");
        project2.setId(2L);
    }

    @Test
    void createLabel_whenValid_shouldNormalizeHexAndRecordAudit() {
        when(projectService.findProjectEntityById(1L)).thenReturn(project1);
        when(labelRepository.existsByProjectIdAndNameIgnoreCase(1L, "Bug")).thenReturn(false);
        when(labelRepository.save(any(Label.class))).thenAnswer(inv -> {
            Label l = inv.getArgument(0);
            l.setId(10L);
            l.setCreatedAt(LocalDateTime.now());
            return l;
        });

        LabelResponse response = labelService.createLabel(1L, new LabelRequest("  Bug  ", "#ff5733"));

        assertNotNull(response);
        assertEquals(10L, response.getId());
        assertEquals(1L, response.getProjectId());
        assertEquals("Bug", response.getName());
        assertEquals("#FF5733", response.getColor());
        assertEquals(0, response.getTaskCount());
        verify(auditLogService).record(eq("Label"), eq(10L), eq(AuditAction.CREATE), contains("Bug"));
    }

    @Test
    void createLabel_whenDuplicateNameOrInvalidColor_shouldThrowExpectedException() {
        when(projectService.findProjectEntityById(1L)).thenReturn(project1);
        when(labelRepository.existsByProjectIdAndNameIgnoreCase(1L, "Bug")).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> labelService.createLabel(1L, new LabelRequest("Bug", "#FF0000")));
        assertThrows(IllegalArgumentException.class, () -> labelService.createLabel(1L, new LabelRequest("Perf", "red")));
        assertThrows(IllegalArgumentException.class, () -> labelService.createLabel(1L, new LabelRequest("Perf", "#12345")));
        assertThrows(IllegalArgumentException.class, () -> labelService.createLabel(1L, new LabelRequest("  ", "#112233")));
        verify(labelRepository, never()).save(any(Label.class));
    }

    @Test
    void updateAndDeleteLabel_shouldEnforceUniquenessAndDetachFromTasks() {
        Label existing = new Label(project1, "Backend", "#00AAFF");
        existing.setId(5L);
        Task task = new Task(project1, "API", "Desc", TaskStatus.TODO, TaskPriority.HIGH, null, null);
        task.setId(100L);
        task.getLabels().add(existing);
        existing.getTasks().add(task);

        when(labelRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(labelRepository.existsByProjectIdAndNameIgnoreCaseAndIdNot(1L, "Frontend", 5L)).thenReturn(true);
        assertThrows(DuplicateResourceException.class, () -> labelService.updateLabel(5L, new LabelRequest("Frontend", "#00FF00")));

        when(labelRepository.existsByProjectIdAndNameIgnoreCaseAndIdNot(1L, "API", 5L)).thenReturn(false);
        when(labelRepository.save(existing)).thenReturn(existing);
        LabelResponse updated = labelService.updateLabel(5L, new LabelRequest("API", "#123abc"));
        assertEquals("API", updated.getName());
        assertEquals("#123ABC", updated.getColor());
        verify(auditLogService).record(eq("Label"), eq(5L), eq(AuditAction.UPDATE), contains("API"));

        labelService.deleteLabel(5L);
        assertTrue(task.getLabels().isEmpty());
        verify(taskRepository).save(task);
        verify(labelRepository).delete(existing);
        verify(auditLogService).record(eq("Label"), eq(5L), eq(AuditAction.DELETE), contains("API"));
    }

    @Test
    void getProjectLabelStats_shouldCalculateCountsAndOverdueCorrectly() {
        LocalDate refDate = LocalDate.of(2026, 8, 10);
        Label bug = new Label(project1, "Bug", "#FF0000");
        bug.setId(1L);
        Label backend = new Label(project1, "Backend", "#0000FF");
        backend.setId(2L);
        Label unused = new Label(project1, "Unused", "#CCCCCC");
        unused.setId(3L);

        Task t1 = new Task(project1, "T1", null, TaskStatus.TODO, TaskPriority.HIGH, LocalDate.of(2026, 8, 5), null);
        t1.setId(11L);
        t1.getLabels().add(bug);
        t1.getLabels().add(backend);

        Task t2 = new Task(project1, "T2", null, TaskStatus.DONE, TaskPriority.MEDIUM, LocalDate.of(2026, 8, 1), null);
        t2.setId(12L);
        t2.getLabels().add(bug);

        Task t3 = new Task(project1, "T3", null, TaskStatus.IN_PROGRESS, TaskPriority.LOW, LocalDate.of(2026, 8, 15), null);
        t3.setId(13L);
        t3.getLabels().add(backend);

        Task t4 = new Task(project1, "T4", null, TaskStatus.TODO, TaskPriority.LOW, null, null);
        t4.setId(14L);

        when(projectService.findProjectEntityById(1L)).thenReturn(project1);
        when(labelRepository.findByProjectIdOrderByNameAscIdAsc(1L)).thenReturn(Arrays.asList(backend, bug, unused));
        when(taskRepository.findByProjectId(1L)).thenReturn(Arrays.asList(t1, t2, t3, t4));

        ProjectLabelStatsResponse stats = labelService.getProjectLabelStats(1L, refDate);

        assertEquals(1L, stats.getProjectId());
        assertEquals(3, stats.getTotalLabels());
        assertEquals(4, stats.getTotalTasks());
        assertEquals(3, stats.getLabeledTaskCount());
        assertEquals(1, stats.getUnlabeledTaskCount());
        assertEquals(3, stats.getLabelStats().size());

        assertEquals("Backend", stats.getLabelStats().get(0).getName());
        assertEquals(2, stats.getLabelStats().get(0).getTaskCount());
        assertEquals(1, stats.getLabelStats().get(0).getTodoCount());
        assertEquals(1, stats.getLabelStats().get(0).getInProgressCount());
        assertEquals(0, stats.getLabelStats().get(0).getDoneCount());
        assertEquals(1, stats.getLabelStats().get(0).getOverdueCount());
        assertEquals(50.0, stats.getLabelStats().get(0).getUsagePercentage());

        assertEquals("Bug", stats.getLabelStats().get(1).getName());
        assertEquals(2, stats.getLabelStats().get(1).getTaskCount());
        assertEquals(1, stats.getLabelStats().get(1).getDoneCount());
        assertEquals(1, stats.getLabelStats().get(1).getOverdueCount());

        assertEquals("Unused", stats.getLabelStats().get(2).getName());
        assertEquals(0, stats.getLabelStats().get(2).getTaskCount());
        assertEquals(0.0, stats.getLabelStats().get(2).getUsagePercentage());
    }

    @Test
    void taskServiceLabelOperations_shouldValidateSameProjectDuplicatesAndMissing() {
        Task task = new Task(project1, "Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, null, null);
        task.setId(50L);
        Label labelProj1 = new Label(project1, "Feature", "#22AA44");
        labelProj1.setId(10L);
        Label labelProj2 = new Label(project2, "Other", "#112233");
        labelProj2.setId(20L);

        when(taskRepository.findById(50L)).thenReturn(Optional.of(task));
        when(labelRepository.findById(10L)).thenReturn(Optional.of(labelProj1));
        when(labelRepository.findById(20L)).thenReturn(Optional.of(labelProj2));
        when(labelRepository.findById(999L)).thenReturn(Optional.empty());
        when(taskRepository.save(task)).thenReturn(task);

        TaskResponse added = taskService.addLabelToTask(50L, 10L);
        assertEquals(Collections.singletonList(10L), added.getLabelIds());

        assertThrows(DuplicateResourceException.class, () -> taskService.addLabelToTask(50L, 10L));
        assertThrows(IllegalArgumentException.class, () -> taskService.addLabelToTask(50L, 20L));
        assertThrows(ResourceNotFoundException.class, () -> taskService.addLabelToTask(50L, 999L));

        taskService.removeLabelFromTask(50L, 10L);
        assertTrue(task.getLabels().isEmpty());
        assertThrows(ResourceNotFoundException.class, () -> taskService.removeLabelFromTask(50L, 10L));
    }
}
