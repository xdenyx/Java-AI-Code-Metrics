package com.research.tasktracker.service;

import com.research.tasktracker.dto.LabelStatsDto;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LabelServiceTest {

    @Mock
    private LabelRepository labelRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectService projectService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private LabelService labelService;

    @Test
    void testCreateDuplicateLabelThrows() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin@research.com", "password", java.util.Collections.singletonList(() -> "ROLE_ADMIN"))
        );

        Project project = new Project("Project", "Desc");
        project.setId(1L);

        Label existing = new Label(project, "Bug", "#FF0000");

        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(labelRepository.findByProjectIdAndName(1L, "Bug")).thenReturn(Optional.of(existing));

        Label newLabel = new Label(project, "Bug", "#00FF00");

        Exception ex = assertThrows(IllegalArgumentException.class, () -> {
            labelService.createLabel(1L, newLabel);
        });

        assertTrue(ex.getMessage().contains("already exists"));
        verify(labelRepository, never()).save(any(Label.class));

        SecurityContextHolder.clearContext();
    }

    @Test
    void testGetLabelStats() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin@research.com", "password", java.util.Collections.singletonList(() -> "ROLE_ADMIN"))
        );

        Project project = new Project("Project", "Desc");
        project.setId(1L);

        Label label1 = new Label(project, "Bug", "#FF0000");
        label1.setId(1L);

        Task task1 = new Task("Task 1", "Desc", TaskStatus.TODO, null, null);
        task1.setId(10L);
        label1.getTasks().add(task1);

        when(projectRepository.existsById(1L)).thenReturn(true);
        when(labelRepository.findByProjectId(1L)).thenReturn(Arrays.asList(label1));

        List<LabelStatsDto> stats = labelService.getLabelStats(1L);
        assertEquals(1, stats.size());
        assertEquals("Bug", stats.get(0).getLabelName());
        assertEquals(1L, stats.get(0).getTaskCount());

        SecurityContextHolder.clearContext();
    }
}
