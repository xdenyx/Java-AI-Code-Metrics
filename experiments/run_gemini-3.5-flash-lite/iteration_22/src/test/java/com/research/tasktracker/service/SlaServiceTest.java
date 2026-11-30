package com.research.tasktracker.service;

import com.research.tasktracker.model.*;
import com.research.tasktracker.repository.ProjectMemberRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SlaPolicyRepository;
import com.research.tasktracker.repository.TaskRepository;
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
class SlaServiceTest {

    @Mock
    private SlaPolicyRepository slaPolicyRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Mock
    private ProjectService projectService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private SlaService slaService;

    @Test
    void testCheckAndEscalateSlaBreachesSuccess() {
        Project project = new Project("Project", "Desc");
        project.setId(1L);

        SlaPolicy policy = new SlaPolicy(project, TaskPriority.URGENT, 2, 24);
        policy.setId(1L);

        Task task = new Task("Urgent Task", "Desc", TaskStatus.TODO, TaskPriority.URGENT, null, "contributor@research.com");
        task.setId(10L);
        task.setProject(project);

        ProjectMember ownerMember = new ProjectMember(project, "owner@research.com", ProjectRole.OWNER, InvitationStatus.ACCEPTED);

        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(projectService.isUserMemberOfProject(eq(1L), any())).thenReturn(true);
        when(slaPolicyRepository.findByProjectId(1L)).thenReturn(Arrays.asList(policy));
        when(projectMemberRepository.findByProjectId(1L)).thenReturn(Arrays.asList(ownerMember));
        when(taskRepository.findByProjectId(1L)).thenReturn(Arrays.asList(task));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        int escalated = slaService.checkAndEscalateSlaBreaches(1L);
        assertEquals(1, escalated);
        assertEquals("owner@research.com", task.getAssigneeEmail());
        assertEquals(TaskPriority.URGENT, task.getPriority());
    }
}
