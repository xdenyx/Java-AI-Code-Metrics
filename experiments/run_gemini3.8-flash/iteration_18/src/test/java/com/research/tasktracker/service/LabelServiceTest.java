package com.research.tasktracker.service;

import com.research.tasktracker.dto.LabelRequest;
import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.dto.LabelStatsResponse;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
@WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
public class LabelServiceTest {

    @Autowired
    private LabelService labelService;

    @Autowired
    private TaskService taskService;

    @Autowired
    private ProjectService projectService;

    private Long projectId;
    private Long otherProjectId;

    @BeforeEach
    public void setup() {
        ProjectResponse p1 = projectService.createProject(new ProjectRequest("Label Testing Project", "Desc"));
        this.projectId = p1.getId();

        ProjectResponse p2 = projectService.createProject(new ProjectRequest("Other Label Project", "Desc 2"));
        this.otherProjectId = p2.getId();
    }

    @Test
    public void testCreateLabelSuccess() {
        LabelRequest request = new LabelRequest("Bug", "#FF0000");
        LabelResponse response = labelService.createLabel(projectId, request);

        assertNotNull(response.getId());
        assertEquals("Bug", response.getName());
        assertEquals("#FF0000", response.getColor());
        assertEquals(projectId, response.getProjectId());
        assertEquals(0, response.getTaskCount());
    }

    @Test
    public void testCreateLabelWith3CharHexColor() {
        LabelRequest request = new LabelRequest("Feature", "#0F0");
        LabelResponse response = labelService.createLabel(projectId, request);
        assertEquals("#0F0", response.getColor());
    }

    @Test
    public void testCreateLabelInvalidColorThrowsException() {
        LabelRequest request = new LabelRequest("Bad Color", "blue");
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            labelService.createLabel(projectId, request);
        });
        assertTrue(ex.getMessage().contains("Invalid color format"));
    }

    @Test
    public void testCreateLabelDuplicateNameInSameProjectThrowsException() {
        labelService.createLabel(projectId, new LabelRequest("Backend", "#112233"));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            labelService.createLabel(projectId, new LabelRequest("backend", "#445566"));
        });
        assertTrue(ex.getMessage().contains("already exists in project"));
    }

    @Test
    public void testSameLabelNameAllowedInDifferentProjects() {
        LabelResponse l1 = labelService.createLabel(projectId, new LabelRequest("SharedName", "#112233"));
        LabelResponse l2 = labelService.createLabel(otherProjectId, new LabelRequest("SharedName", "#445566"));

        assertNotNull(l1.getId());
        assertNotNull(l2.getId());
        assertEquals(projectId, l1.getProjectId());
        assertEquals(otherProjectId, l2.getProjectId());
    }

    @Test
    public void testUpdateLabelSuccess() {
        LabelResponse created = labelService.createLabel(projectId, new LabelRequest("Initial", "#111111"));

        LabelResponse updated = labelService.updateLabel(created.getId(), new LabelRequest("Updated", "#222222"));
        assertEquals("Updated", updated.getName());
        assertEquals("#222222", updated.getColor());
    }

    @Test
    public void testUpdateLabelDuplicateNameThrowsException() {
        LabelResponse l1 = labelService.createLabel(projectId, new LabelRequest("LabelOne", "#111111"));
        labelService.createLabel(projectId, new LabelRequest("LabelTwo", "#222222"));

        assertThrows(IllegalArgumentException.class, () -> {
            labelService.updateLabel(l1.getId(), new LabelRequest("LabelTwo", "#333333"));
        });
    }

    @Test
    public void testDeleteLabelRemovesAssociationFromTasks() {
        LabelResponse label = labelService.createLabel(projectId, new LabelRequest("To Delete", "#AABBCC"));
        TaskResponse task = taskService.createTask(projectId, new TaskRequest("Task With Label", "Desc", TaskStatus.TODO, null, null));

        labelService.addLabelToTask(task.getId(), label.getId(), null);

        TaskResponse taskWithLabel = taskService.getTaskById(task.getId());
        assertTrue(taskWithLabel.getLabelIds().contains(label.getId()));

        labelService.deleteLabel(label.getId());

        TaskResponse reloadedTask = taskService.getTaskById(task.getId());
        assertFalse(reloadedTask.getLabelIds().contains(label.getId()));
        assertThrows(ResourceNotFoundException.class, () -> labelService.getLabelById(label.getId()));
    }

    @Test
    public void testAssignLabelFromDifferentProjectThrowsException() {
        LabelResponse labelInProj1 = labelService.createLabel(projectId, new LabelRequest("P1 Label", "#123123"));
        TaskResponse taskInProj2 = taskService.createTask(otherProjectId, new TaskRequest("P2 Task", "Desc", TaskStatus.TODO, null, null));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            labelService.addLabelToTask(taskInProj2.getId(), labelInProj1.getId(), null);
        });
        assertEquals("Label belongs to a different project", ex.getMessage());
    }

    @Test
    public void testLabelUsageStatistics() {
        LabelResponse bugLabel = labelService.createLabel(projectId, new LabelRequest("Bug", "#FF0000"));
        LabelResponse featureLabel = labelService.createLabel(projectId, new LabelRequest("Feature", "#00FF00"));

        TaskResponse t1 = taskService.createTask(projectId, new TaskRequest("Task 1", "Desc", TaskStatus.DONE, null, null));
        TaskResponse t2 = taskService.createTask(projectId, new TaskRequest("Task 2", "Desc", TaskStatus.IN_PROGRESS, null, null));
        TaskResponse t3 = taskService.createTask(projectId, new TaskRequest("Task 3", "Desc", TaskStatus.TODO, null, null));

        labelService.addLabelToTask(t1.getId(), bugLabel.getId(), null);
        labelService.addLabelToTask(t2.getId(), bugLabel.getId(), null);
        labelService.addLabelToTask(t2.getId(), featureLabel.getId(), null);
        labelService.addLabelToTask(t3.getId(), featureLabel.getId(), null);

        List<LabelStatsResponse> stats = labelService.getLabelUsageStats(projectId);
        assertEquals(2, stats.size());

        LabelStatsResponse bugStat = stats.stream().filter(s -> s.getLabelName().equals("Bug")).findFirst().orElseThrow();
        assertEquals(2, bugStat.getTaskCount());
        assertEquals(1, bugStat.getCompletedTaskCount());
        assertEquals(1, bugStat.getOpenTaskCount());

        LabelStatsResponse featureStat = stats.stream().filter(s -> s.getLabelName().equals("Feature")).findFirst().orElseThrow();
        assertEquals(2, featureStat.getTaskCount());
        assertEquals(0, featureStat.getCompletedTaskCount());
        assertEquals(2, featureStat.getOpenTaskCount());
    }

    @Test
    public void testTagFilteringAndAndOrModes() {
        LabelResponse labelBackend = labelService.createLabel(projectId, new LabelRequest("backend", "#111111"));
        LabelResponse labelUrgent = labelService.createLabel(projectId, new LabelRequest("urgent", "#222222"));
        LabelResponse labelFrontend = labelService.createLabel(projectId, new LabelRequest("frontend", "#333333"));

        TaskRequest r1 = new TaskRequest("Backend Only Task", "Desc", TaskStatus.TODO, null, null);
        r1.setLabelIds(List.of(labelBackend.getId()));
        taskService.createTask(projectId, r1);

        TaskRequest r2 = new TaskRequest("Backend Urgent Task", "Desc", TaskStatus.TODO, null, null);
        r2.setLabelIds(List.of(labelBackend.getId(), labelUrgent.getId()));
        taskService.createTask(projectId, r2);

        TaskRequest r3 = new TaskRequest("Frontend Urgent Task", "Desc", TaskStatus.TODO, null, null);
        r3.setLabelIds(List.of(labelFrontend.getId(), labelUrgent.getId()));
        taskService.createTask(projectId, r3);

        // OR mode with IDs
        Page<TaskResponse> orResults = taskService.searchTasks(
                projectId, null, null, null, null, null, null, null,
                List.of(labelBackend.getId(), labelFrontend.getId()), null, "OR", PageRequest.of(0, 10));
        assertEquals(3, orResults.getTotalElements());

        // AND mode with IDs: backend AND urgent
        Page<TaskResponse> andResults = taskService.searchTasks(
                projectId, null, null, null, null, null, null, null,
                List.of(labelBackend.getId(), labelUrgent.getId()), null, "AND", PageRequest.of(0, 10));
        assertEquals(1, andResults.getTotalElements());
        assertEquals("Backend Urgent Task", andResults.getContent().get(0).getTitle());

        // AND mode with names: frontend AND urgent
        Page<TaskResponse> andNameResults = taskService.searchTasks(
                projectId, null, null, null, null, null, null, null,
                null, List.of("frontend", "urgent"), "AND", PageRequest.of(0, 10));
        assertEquals(1, andNameResults.getTotalElements());
        assertEquals("Frontend Urgent Task", andNameResults.getContent().get(0).getTitle());
    }
}
