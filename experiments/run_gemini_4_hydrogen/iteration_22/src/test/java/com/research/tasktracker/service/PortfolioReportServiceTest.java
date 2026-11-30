package com.research.tasktracker.service;

import com.research.tasktracker.dto.PortfolioReportResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.WorkLog;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.WorkLogRepository;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PortfolioReportServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectService projectService;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private SprintRepository sprintRepository;

    @Mock
    private LabelRepository labelRepository;

    @Mock
    private WorkLogRepository workLogRepository;

    private PortfolioReportService portfolioReportService;

    private Project activeProject;
    private Project archivedProject;
    private Project deletedProject;

    @BeforeEach
    void setUp() {
        portfolioReportService = new PortfolioReportService(
                projectRepository,
                projectService,
                taskRepository,
                sprintRepository,
                labelRepository,
                workLogRepository
        );
        activeProject = new Project("Active Alpha", "Desc", "owner1@team.com");
        activeProject.setId(1L);

        archivedProject = new Project("Archived Beta", "Desc", "owner2@team.com");
        archivedProject.setId(2L);
        archivedProject.setArchived(true);
        archivedProject.setArchivedAt(LocalDateTime.now().minusDays(2));

        deletedProject = new Project("Deleted Gamma", "Desc", "owner3@team.com");
        deletedProject.setId(3L);
        deletedProject.setDeletedAt(LocalDateTime.now().minusDays(1));
    }

    @Test
    void getPortfolioReport_shouldAggregateAcrossActiveProjectsAndRespectIncludeArchivedFlag() {
        LocalDate refDate = LocalDate.of(2026, 10, 15);

        Task t1 = new Task(activeProject, "Done Task", null, TaskStatus.DONE, TaskPriority.HIGH, refDate.minusDays(5), null);
        t1.setId(10L);
        t1.setEstimatedHours(6.0);

        Task t2 = new Task(activeProject, "Blocked Overdue", null, TaskStatus.BLOCKED, TaskPriority.URGENT, refDate.minusDays(1), null);
        t2.setId(11L);
        t2.setEstimatedHours(4.0);
        t2.setSlaBreached(true);

        Task deletedTask = new Task(activeProject, "Soft Deleted", null, TaskStatus.TODO, TaskPriority.LOW, null, null);
        deletedTask.setId(12L);
        deletedTask.setDeletedAt(LocalDateTime.now());

        Task archivedProjTask = new Task(archivedProject, "Old Task", null, TaskStatus.DONE, TaskPriority.MEDIUM, null, null);
        archivedProjTask.setId(20L);
        archivedProjTask.setEstimatedHours(8.0);

        Sprint s1 = new Sprint(activeProject, "S1", null, SprintStatus.ACTIVE, refDate.minusDays(7), refDate.plusDays(7));
        Label l1 = new Label(activeProject, "Bug", "#FF0000");
        WorkLog wl1 = new WorkLog(t1, "alice@team.com", "Alice", 5.5, refDate.minusDays(2), "Work");

        when(projectRepository.findAll()).thenReturn(Arrays.asList(activeProject, archivedProject, deletedProject));
        when(taskRepository.findByProjectId(1L)).thenReturn(Arrays.asList(t1, t2, deletedTask));
        when(sprintRepository.findByProjectIdOrderByStartDateAscIdAsc(1L)).thenReturn(Collections.singletonList(s1));
        when(labelRepository.findByProjectIdOrderByNameAscIdAsc(1L)).thenReturn(Collections.singletonList(l1));
        when(workLogRepository.findByTaskProjectIdOrderByWorkDateDescIdDesc(1L)).thenReturn(Collections.singletonList(wl1));

        PortfolioReportResponse activeOnly = portfolioReportService.getPortfolioReport(false, null, refDate);
        assertEquals(1, activeOnly.getTotalProjects());
        assertEquals(1, activeOnly.getActiveProjects());
        assertEquals(0, activeOnly.getArchivedProjects());
        assertEquals(2, activeOnly.getTotalTasks());
        assertEquals(1, activeOnly.getCompletedTasks());
        assertEquals(1, activeOnly.getActiveTasks());
        assertEquals(1, activeOnly.getOverdueTasks());
        assertEquals(1, activeOnly.getBlockedTasks());
        assertEquals(1, activeOnly.getSlaBreachedTasks());
        assertEquals(50.0, activeOnly.getOverallCompletionRatePercentage());
        assertEquals(10.0, activeOnly.getTotalEstimatedHours());
        assertEquals(5.5, activeOnly.getTotalLoggedHours());
        assertEquals(1, activeOnly.getTasksByStatus().get("DONE"));
        assertEquals(1, activeOnly.getTasksByStatus().get("BLOCKED"));

        when(taskRepository.findByProjectId(2L)).thenReturn(Collections.singletonList(archivedProjTask));
        when(sprintRepository.findByProjectIdOrderByStartDateAscIdAsc(2L)).thenReturn(Collections.emptyList());
        when(labelRepository.findByProjectIdOrderByNameAscIdAsc(2L)).thenReturn(Collections.emptyList());
        when(workLogRepository.findByTaskProjectIdOrderByWorkDateDescIdDesc(2L)).thenReturn(Collections.emptyList());

        PortfolioReportResponse withArchived = portfolioReportService.getPortfolioReport(true, null, refDate);
        assertEquals(2, withArchived.getTotalProjects());
        assertEquals(1, withArchived.getActiveProjects());
        assertEquals(1, withArchived.getArchivedProjects());
        assertEquals(3, withArchived.getTotalTasks());
        assertEquals(2, withArchived.getCompletedTasks());
        assertEquals(66.67, withArchived.getOverallCompletionRatePercentage());
        assertEquals(18.0, withArchived.getTotalEstimatedHours());
    }

    @Test
    void getPortfolioReport_withMissingOrNullProjectIds_shouldThrowExpectedExceptions() {
        when(projectService.findProjectEntityById(999L)).thenThrow(new ResourceNotFoundException("Project not found"));

        assertThrows(ResourceNotFoundException.class,
                () -> portfolioReportService.getPortfolioReport(false, Collections.singletonList(999L), null));
        assertThrows(IllegalArgumentException.class,
                () -> portfolioReportService.getPortfolioReport(false, Arrays.asList(1L, null), null));
    }
}
