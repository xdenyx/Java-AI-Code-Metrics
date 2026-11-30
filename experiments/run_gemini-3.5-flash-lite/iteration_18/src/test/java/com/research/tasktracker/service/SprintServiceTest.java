package com.research.tasktracker.service;

import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SprintServiceTest {

    @Mock
    private SprintRepository sprintRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectService projectService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private SprintService sprintService;

    @Test
    void testOnlyOneActiveSprintAllowedPerProject() {
        Project project = new Project("Project", "Desc");
        project.setId(1L);

        Sprint existingActive = new Sprint(project, "Sprint 1", "Desc", SprintStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusWeeks(2));
        existingActive.setId(10L);

        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(projectService.isUserMemberOfProject(any(), any())).thenReturn(true);
        when(sprintRepository.findByProjectIdAndStatus(1L, SprintStatus.ACTIVE)).thenReturn(Arrays.asList(existingActive));

        Sprint newActive = new Sprint(project, "Sprint 2", "Desc", SprintStatus.ACTIVE, LocalDate.now().plusWeeks(3), LocalDate.now().plusWeeks(5));

        Exception ex = assertThrows(IllegalStateException.class, () -> {
            sprintService.createSprint(1L, newActive);
        });

        assertTrue(ex.getMessage().contains("Another sprint is already active"));
        verify(sprintRepository, never()).save(any(Sprint.class));
    }

    @Test
    void testCompleteSprintMovesUnfinishedTasksToBacklog() {
        Project project = new Project("Project", "Desc");
        project.setId(1L);

        Sprint sprint = new Sprint(project, "Sprint 1", "Desc", SprintStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusWeeks(2));
        sprint.setId(1L);

        Task doneTask = new Task("Done Task", "Desc", TaskStatus.DONE, null, null);
        doneTask.setId(101L);
        doneTask.setSprint(sprint);

        Task todoTask = new Task("Todo Task", "Desc", TaskStatus.TODO, null, null);
        todoTask.setId(102L);
        todoTask.setSprint(sprint);

        when(sprintRepository.findById(1L)).thenReturn(Optional.of(sprint));
        when(projectService.isUserMemberOfProject(any(), any())).thenReturn(true);
        when(taskRepository.findByProjectId(1L)).thenReturn(Arrays.asList(doneTask, todoTask));
        when(sprintRepository.save(any(Sprint.class))).thenAnswer(inv -> inv.getArgument(0));

        Sprint updateDetails = new Sprint(project, "Sprint 1", "Desc", SprintStatus.COMPLETED, LocalDate.now(), LocalDate.now().plusWeeks(2));

        Sprint updated = sprintService.updateSprint(1L, updateDetails);

        assertEquals(SprintStatus.COMPLETED, updated.getStatus());
        assertEquals(sprint, doneTask.getSprint()); // Finished task remains in sprint
        assertNull(todoTask.getSprint()); // Unfinished task moved to backlog (sprint set to null)
    }
}
