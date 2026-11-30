package com.research.tasktracker;

import com.research.tasktracker.dto.LabelRequest;
import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskLabel;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskLabelRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.service.AuditService;
import com.research.tasktracker.service.DuplicateResourceException;
import com.research.tasktracker.service.InvalidRequestException;
import com.research.tasktracker.service.LabelService;
import com.research.tasktracker.service.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LabelServiceTest {

    private LabelRepository labels;
    private TaskLabelRepository taskLabels;
    private ProjectRepository projects;
    private TaskRepository tasks;
    private LabelService service;

    @BeforeEach
    void setUp() {
        labels = Mockito.mock(LabelRepository.class);
        taskLabels = Mockito.mock(TaskLabelRepository.class);
        projects = Mockito.mock(ProjectRepository.class);
        tasks = Mockito.mock(TaskRepository.class);
        service = new LabelService(labels, taskLabels, projects, tasks, Mockito.mock(AuditService.class));
        Mockito.when(projects.existsById(1L)).thenReturn(true);
        Mockito.when(labels.save(Mockito.any(Label.class))).thenAnswer(inv -> {
            Label l = inv.getArgument(0);
            if (l.getId() == null) {
                l.setId(7L);
            }
            return l;
        });
    }

    private LabelRequest req(String name, String color) {
        LabelRequest r = new LabelRequest();
        r.setName(name);
        r.setColor(color);
        return r;
    }

    private Label label(long id, long projectId) {
        Label l = new Label();
        l.setId(id);
        l.setProjectId(projectId);
        l.setName("L" + id);
        l.setColor("#000000");
        Mockito.when(labels.findById(id)).thenReturn(Optional.of(l));
        return l;
    }

    private Task task(long id, long projectId) {
        Project p = new Project();
        p.setId(projectId);
        Task t = new Task();
        t.setId(id);
        t.setProject(p);
        Mockito.when(tasks.findById(id)).thenReturn(Optional.of(t));
        return t;
    }

    @Test
    void createNormalizesNameAndColor() {
        LabelResponse r = service.create(1L, req("  Bug ", "#ff00aa"));
        assertEquals("Bug", r.getName());
        assertEquals("#FF00AA", r.getColor());
        assertEquals(1L, r.getProjectId().longValue());
    }

    @Test
    void createRejectsBadColorAndBlankName() {
        assertThrows(InvalidRequestException.class, () -> service.create(1L, req("Bug", "red")));
        assertThrows(InvalidRequestException.class, () -> service.create(1L, req("Bug", "#12345")));
        assertThrows(InvalidRequestException.class, () -> service.create(1L, req("  ", "#123456")));
    }

    @Test
    void createRejectsDuplicateNameAndMissingProject() {
        Mockito.when(labels.findByProjectIdAndNameIgnoreCase(1L, "Bug"))
                .thenReturn(Optional.of(new Label()));
        assertThrows(DuplicateResourceException.class, () -> service.create(1L, req("Bug", "#123456")));
        assertThrows(ResourceNotFoundException.class, () -> service.create(2L, req("X", "#123456")));
    }

    @Test
    void updateAllowsSameNameOnSameLabelButNotOthers() {
        Label l = label(7L, 1L);
        Mockito.when(labels.findByProjectIdAndNameIgnoreCase(1L, "Same")).thenReturn(Optional.of(l));
        assertEquals("Same", service.update(1L, 7L, req("Same", "#abcdef")).getName());
        Label other = new Label();
        other.setId(99L);
        Mockito.when(labels.findByProjectIdAndNameIgnoreCase(1L, "Taken")).thenReturn(Optional.of(other));
        assertThrows(DuplicateResourceException.class, () -> service.update(1L, 7L, req("Taken", "#abcdef")));
    }

    @Test
    void labelOfOtherProjectIsNotFound() {
        label(7L, 5L);
        assertThrows(ResourceNotFoundException.class, () -> service.delete(1L, 7L));
    }

    @Test
    void attachRules() {
        task(3L, 1L);
        label(7L, 1L);
        label(8L, 2L);
        Mockito.when(labels.findById(9L)).thenReturn(Optional.empty());
        assertThrows(InvalidRequestException.class, () -> service.attach(3L, 8L));
        assertThrows(ResourceNotFoundException.class, () -> service.attach(3L, 9L));
        assertThrows(InvalidRequestException.class, () -> service.attach(3L, null));
        service.attach(3L, 7L);
        Mockito.verify(taskLabels).save(Mockito.any(TaskLabel.class));
        Mockito.when(taskLabels.existsByTaskIdAndLabelId(3L, 7L)).thenReturn(true);
        assertThrows(DuplicateResourceException.class, () -> service.attach(3L, 7L));
    }

    @Test
    void detachMissingLinkIsNotFound() {
        task(3L, 1L);
        Mockito.when(taskLabels.findByTaskIdAndLabelId(3L, 7L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.detach(3L, 7L));
    }

    @Test
    void taskIdsMatchingUsesAndOrQueries() {
        label(7L, 1L);
        label(8L, 1L);
        Mockito.when(taskLabels.findTaskIdsWithAnyLabel(Mockito.anyCollection()))
                .thenReturn(Arrays.asList(1L, 2L));
        Mockito.when(taskLabels.findTaskIdsWithAllLabels(Mockito.anyCollection(), Mockito.eq(2L)))
                .thenReturn(Collections.singletonList(1L));
        Set<Long> any = service.taskIdsMatching(1L, Arrays.asList(7L, 8L, 8L), false);
        Set<Long> all = service.taskIdsMatching(1L, Arrays.asList(7L, 8L, 8L), true);
        assertEquals(2, any.size());
        assertEquals(1, all.size());
        assertTrue(all.contains(1L));
    }

    @Test
    void taskIdsMatchingUnknownLabelIsNotFound() {
        Mockito.when(labels.findById(5L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
                () -> service.taskIdsMatching(1L, Collections.singletonList(5L), true));
    }
}
