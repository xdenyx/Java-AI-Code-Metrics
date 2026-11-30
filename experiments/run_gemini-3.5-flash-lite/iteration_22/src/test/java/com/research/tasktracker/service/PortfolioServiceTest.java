package com.research.tasktracker.service;

import com.research.tasktracker.dto.PortfolioReportDto;
import com.research.tasktracker.dto.ProjectSnapshotDto;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PortfolioServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectService projectService;

    @Mock
    private LabelRepository labelRepository;

    @Mock
    private SprintRepository sprintRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private TaskCommentRepository commentRepository;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private PortfolioService portfolioService;

    @Test
    void testGetPortfolioReportSummary() {
        Project p1 = new Project("Project 1", "Desc");
        p1.setId(1L);
        Task t1 = new Task();
        t1.setStatus(TaskStatus.DONE);
        t1.setEstimatedHours(10.0);
        p1.getTasks().add(t1);

        when(projectService.getAllProjects()).thenReturn(Arrays.asList(p1));

        PortfolioReportDto report = portfolioService.getPortfolioReport();

        assertNotNull(report);
        assertEquals(1, report.getTotalProjects());
        assertEquals(1, report.getTotalTasks());
        assertEquals(1, report.getCompletedTasks());
        assertEquals(10.0, report.getTotalEstimatedHours(), 0.001);
    }

    @Test
    void testImportProjectSkipExistingConflict() {
        Project existing = new Project("Quantum AI", "Desc");
        existing.setId(1L);

        when(projectRepository.findAllActive()).thenReturn(Arrays.asList(existing));

        ProjectSnapshotDto snapshot = new ProjectSnapshotDto();
        snapshot.setName("Quantum AI");
        snapshot.setDescription(
                "New Desc");

        ProjectSnapshotDto result = portfolioService.importProject(snapshot, "SKIP");

        assertNotNull(result);
        assertEquals("Quantum AI", result.getName());
        verify(projectRepository, never()).save(any(Project.class));
    }
}
