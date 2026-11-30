package com.research.tasktracker.service;

import com.research.tasktracker.model.InvitationStatus;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMember;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.repository.ProjectMemberRepository;
import com.research.tasktracker.repository.ProjectRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectMembershipServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private ProjectService projectService;

    @Test
    void testCreateProjectAddsOwnerMembership() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("owner@research.com", "password", java.util.Collections.emptyList())
        );

        Project project = new Project("Quantum AI", "Desc");
        when(projectRepository.save(any(Project.class))).thenAnswer(inv -> {
            Project p = inv.getArgument(0);
            p.setId(1L);
            return p;
        });

        Project created = projectService.createProject(project);
        assertNotNull(created);
        assertEquals(1L, created.getId());

        verify(projectMemberRepository, times(1)).save(any(ProjectMember.class));

        SecurityContextHolder.clearContext();
    }

    @Test
    void testInviteMemberByMaintainerOrOwnerSuccess() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("owner@research.com", "password", java.util.Collections.emptyList())
        );

        Project project = new Project("Quantum AI", "Desc");
        project.setId(1L);

        ProjectMember ownerMembership = new ProjectMember(project, "owner@research.com", ProjectRole.OWNER, InvitationStatus.ACCEPTED);

        when(projectRepository.findActiveById(1L)).thenReturn(Optional.of(project));
        when(projectMemberRepository.findByProjectIdAndUserEmail(1L, "owner@research.com"))
                .thenReturn(Optional.of(ownerMembership));
        when(projectMemberRepository.findByProjectIdAndUserEmail(1L, "member@research.com"))
                .thenReturn(Optional.empty());
        when(projectMemberRepository.save(any(ProjectMember.class))).thenAnswer(inv -> inv.getArgument(0));

        ProjectMember invited = projectService.inviteMember(1L, "member@research.com", ProjectRole.CONTRIBUTOR);
        assertNotNull(invited);
        assertEquals("member@research.com", invited.getUserEmail());
        assertEquals(InvitationStatus.PENDING, invited.getStatus());
        assertEquals(ProjectRole.CONTRIBUTOR, invited.getRole());

        SecurityContextHolder.clearContext();
    }

    @Test
    void testRespondToInvitationSuccess() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("member@research.com", "password", java.util.Collections.emptyList())
        );

        Project project = new Project("Quantum AI", "Desc");
        project.setId(1L);

        ProjectMember membership = new ProjectMember(project, "member@research.com", ProjectRole.CONTRIBUTOR, InvitationStatus.PENDING);

        when(projectMemberRepository.findByProjectIdAndUserEmail(1L, "member@research.com"))
                .thenReturn(Optional.of(membership));
        when(projectMemberRepository.save(any(ProjectMember.class))).thenAnswer(inv -> inv.getArgument(0));

        ProjectMember updated = projectService.respondToInvitation(1L, InvitationStatus.ACCEPTED);
        assertEquals(InvitationStatus.ACCEPTED, updated.getStatus());

        SecurityContextHolder.clearContext();
    }
}
