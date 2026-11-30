package com.research.tasktracker.service;

import com.research.tasktracker.dto.LabelRequest;
import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.dto.LabelUsageResponse;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LabelServiceTest {

    @Mock
    private LabelRepository labelRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private MembershipService membershipService;

    @InjectMocks
    private LabelService labelService;

    private Project project(Long id, String name) {
        Project project = new Project(name, name + " description");
        project.setId(id);
        return project;
    }

    private Label label(Long id, Project project, String name, String color) {
        Label label = new Label();
        label.setId(id);
        label.setProject(project);
        label.setName(name);
        label.setColor(color);
        return label;
    }

    private Task task(Long id, Project project, String title) {
        Task task = new Task(project, title);
        task.setId(id);
        return task;
    }

    @Test
    void createNormalizesColorAndPersistsLabel() {
        Project project = project(1L, "Alpha");
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(labelRepository.existsByProjectIdAndNameIgnoreCase(1L, "Backend")).thenReturn(false);
        when(labelRepository.save(any(Label.class))).thenAnswer(invocation -> {
            Label toSave = invocation.getArgument(0);
            toSave.setId(10L);
            return toSave;
        });

        LabelResponse response = labelService.create(1L, new LabelRequest(" Backend ", "#00ff00"));

        assertEquals(10L, response.getId());
        assertEquals(1L, response.getProjectId());
        assertEquals("Backend", response.getName());
        assertEquals("#00FF00", response.getColor());
        verify(membershipService).requireAccess(1L);
    }

    @Test
    void createThrowsWhenProjectMissing() {
        when(projectRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> labelService.create(99L, new LabelRequest("Backend", "#00FF00")));
    }

    @Test
    void createRejectsBlankName() {
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project(1L, "Alpha")));

        assertThrows(IllegalArgumentException.class,
                () -> labelService.create(1L, new LabelRequest("   ", "#00FF00")));
    }

    @Test
    void createRejectsInvalidColor() {
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project(1L, "Alpha")));

        assertThrows(IllegalArgumentException.class,
                () -> labelService.create(1L, new LabelRequest("Backend", "green")));
    }

    @Test
    void createRejectsDuplicateLabelName() {
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project(1L, "Alpha")));
        when(labelRepository.existsByProjectIdAndNameIgnoreCase(1L, "Backend")).thenReturn(true);

        assertThrows(IllegalArgumentException.class,
                () -> labelService.create(1L, new LabelRequest("Backend", "#00FF00")));
        verify(labelRepository, never()).save(any(Label.class));
    }

    @Test
    void updateChangesNameAndColor() {
        Project project = project(1L, "Alpha");
        Label label = label(5L, project, "Old", "#111111");
        when(labelRepository.findById(5L)).thenReturn(Optional.of(label));
        when(labelRepository.existsByProjectIdAndNameIgnoreCase(1L, "New")).thenReturn(false);
        when(labelRepository.save(any(Label.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LabelResponse response = labelService.update(5L, new LabelRequest("New", "#222222"));

        assertEquals("New", response.getName());
        assertEquals("#222222", response.getColor());
    }

    @Test
    void updateRejectsDuplicateName() {
        Project project = project(1L, "Alpha");
        Label label = label(5L, project, "Old", "#111111");
        when(labelRepository.findById(5L)).thenReturn(Optional.of(label));
        when(labelRepository.existsByProjectIdAndNameIgnoreCase(1L, "Taken")).thenReturn(true);

        assertThrows(IllegalArgumentException.class,
                () -> labelService.update(5L, new LabelRequest("Taken", "#222222")));
    }

    @Test
    void deleteRemovesLabelFromTasks() {
        Project project = project(1L, "Alpha");
        Label label = label(6L, project, "Temp", "#123456");
        Task task = task(20L, project, "Task");
        task.getLabels().add(label);
        when(labelRepository.findById(6L)).thenReturn(Optional.of(label));
        when(taskRepository.findByLabelsId(6L)).thenReturn(List.of(task));

        labelService.delete(6L);

        assertFalse(task.getLabels().contains(label));
        verify(taskRepository).save(task);
        verify(labelRepository).delete(label);
    }

    @Test
    void addLabelToTaskAddsAssociation() {
        Project project = project(1L, "Alpha");
        Task task = task(20L, project, "Task");
        Label label = label(10L, project, "Backend", "#000000");
        when(taskRepository.findById(20L)).thenReturn(Optional.of(task));
        when(labelRepository.findById(10L)).thenReturn(Optional.of(label));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TaskResponse response = labelService.addLabelToTask(20L, 10L);

        assertEquals(1, response.getLabels().size());
        assertEquals(10L, response.getLabels().get(0).getId());
        assertTrue(task.getLabels().contains(label));
    }

    @Test
    void addLabelRejectsLabelFromDifferentProject() {
        Project projectA = project(1L, "Alpha");
        Project projectB = project(2L, "Beta");
        Task task = task(20L, projectA, "Task");
        Label label = label(10L, projectB, "Other", "#000000");
        when(taskRepository.findById(20L)).thenReturn(Optional.of(task));
        when(labelRepository.findById(10L)).thenReturn(Optional.of(label));

        assertThrows(IllegalArgumentException.class, () -> labelService.addLabelToTask(20L, 10L));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void addLabelThrowsWhenTaskMissing() {
        when(taskRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> labelService.addLabelToTask(99L, 10L));
    }

    @Test
    void addLabelThrowsWhenLabelMissing() {
        Project project = project(1L, "Alpha");
        Task task = task(20L, project, "Task");
        when(taskRepository.findById(20L)).thenReturn(Optional.of(task));
        when(labelRepository.findById(10L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> labelService.addLabelToTask(20L, 10L));
    }

    @Test
    void removeLabelFromTaskRemovesAssociation() {
        Project project = project(1L, "Alpha");
        Task task = task(20L, project, "Task");
        Label label = label(10L, project, "Backend", "#000000");
        task.getLabels().add(label);
        when(taskRepository.findById(20L)).thenReturn(Optional.of(task));
        when(labelRepository.findById(10L)).thenReturn(Optional.of(label));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        labelService.removeLabelFromTask(20L, 10L);

        assertTrue(task.getLabels().isEmpty());
        verify(taskRepository).save(task);
    }

    @Test
    void removeMissingLabelFromTaskThrows() {
        Project project = project(1L, "Alpha");
        Task task = task(20L, project, "Task");
        Label label = label(10L, project, "Backend", "#000000");
        when(taskRepository.findById(20L)).thenReturn(Optional.of(task));
        when(labelRepository.findById(10L)).thenReturn(Optional.of(label));

        assertThrows(ResourceNotFoundException.class, () -> labelService.removeLabelFromTask(20L, 10L));
    }

    @Test
    void findLabelsForTaskReturnsMappedLabels() {
        Project project = project(1L, "Alpha");
        Task task = task(20L, project, "Task");
        Label label = label(10L, project, "Backend", "#000000");
        task.getLabels().add(label);
        when(taskRepository.findById(20L)).thenReturn(Optional.of(task));

        List<LabelResponse> responses = labelService.findLabelsForTask(20L);

        assertEquals(1, responses.size());
        assertEquals("Backend", responses.get(0).getName());
    }

    @Test
    void usageForProjectCalculatesTaskCounts() {
        Project project = project(1L, "Alpha");
        Label alpha = label(10L, project, "Alpha", "#111111");
        Label beta = label(11L, project, "Beta", "#222222");
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(labelRepository.findByProjectIdOrderByNameAsc(1L)).thenReturn(List.of(alpha, beta));
        when(taskRepository.countByLabelsId(10L)).thenReturn(2L);
        when(taskRepository.countByLabelsId(11L)).thenReturn(1L);

        List<LabelUsageResponse> responses = labelService.usageForProject(1L);

        assertEquals(2, responses.size());
        assertEquals(2L, responses.get(0).getTaskCount());
        assertEquals(1L, responses.get(1).getTaskCount());
    }

    @Test
    void usageForLabelReturnsCount() {
        Project project = project(1L, "Alpha");
        Label label = label(10L, project, "Alpha", "#111111");
        when(labelRepository.findById(10L)).thenReturn(Optional.of(label));
        when(taskRepository.countByLabelsId(10L)).thenReturn(3L);

        LabelUsageResponse response = labelService.usageForLabel(10L);

        assertEquals(10L, response.getLabelId());
        assertEquals(3L, response.getTaskCount());
    }

    @Test
    void usageForUnknownLabelThrows() {
        when(labelRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> labelService.usageForLabel(99L));
    }

    @Test
    void findByIdThrowsWhenMissing() {
        when(labelRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> labelService.findById(999L));
    }
}
