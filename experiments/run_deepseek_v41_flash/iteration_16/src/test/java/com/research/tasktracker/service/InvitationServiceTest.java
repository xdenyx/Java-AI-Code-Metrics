package com.research.tasktracker.service;

import com.research.tasktracker.dto.InvitationRequest;
import com.research.tasktracker.dto.InvitationResponse;
import com.research.tasktracker.exception.ForbiddenOperationException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.InvitationStatus;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectInvitation;
import com.research.tasktracker.model.ProjectMembership;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.repository.ProjectInvitationRepository;
import com.research.tasktracker.repository.ProjectMembershipRepository;
import com.research.tasktracker.repository.ProjectRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InvitationServiceTest {

    @Mock
    private ProjectInvitationRepository invitationRepository;

    @Mock
    private ProjectMembershipRepository membershipRepository;

    @Mock
    private ProjectRepository projectRepository;

    @InjectMocks
    private InvitationService invitationService;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void auth(String email) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(email, null,
                        AuthorityUtils.createAuthorityList("ROLE_MEMBER")));
    }

    private Project project(Long id, String name) {
        Project project = new Project(name, name + " desc");
        project.setId(id);
        return project;
    }

    private ProjectMembership membership(Project project, String email, ProjectRole role) {
        ProjectMembership membership = new ProjectMembership();
        membership.setProject(project);
        membership.setUserEmail(email);
        membership.setRole(role);
        return membership;
    }

    @Test
    void inviteCreatesPendingInvitation() {
        auth("owner@example.com");
        Project project = project(1L, "Alpha");
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(membershipRepository.findByProjectIdAndUserEmail(1L, "owner@example.com"))
                .thenReturn(Optional.of(membership(project, "owner@example.com", ProjectRole.OWNER)));
        when(membershipRepository.existsByProjectIdAndUserEmail(1L, "invitee@example.com")).thenReturn(false);
        when(invitationRepository.existsByProjectIdAndInviteeEmailAndStatus(
                1L, "invitee@example.com", InvitationStatus.PENDING)).thenReturn(false);
        when(invitationRepository.save(any(ProjectInvitation.class))).thenAnswer(invocation -> {
            ProjectInvitation inv = invocation.getArgument(0);
            inv.setId(10L);
            return inv;
        });

        InvitationResponse response = invitationService.invite(1L,
                new InvitationRequest("invitee@example.com", ProjectRole.CONTRIBUTOR));

        assertEquals(10L, response.getId());
        assertEquals(InvitationStatus.PENDING, response.getStatus());
        assertEquals(ProjectRole.CONTRIBUTOR, response.getRole());
        assertEquals("invitee@example.com", response.getInviteeEmail());
        assertEquals("owner@example.com", response.getInviterEmail());
    }

    @Test
    void contributorCannotInvite() {
        auth("contributor@example.com");
        Project project = project(2L, "Alpha");
        when(projectRepository.findById(2L)).thenReturn(Optional.of(project));
        when(membershipRepository.findByProjectIdAndUserEmail(2L, "contributor@example.com"))
                .thenReturn(Optional.of(membership(project, "contributor@example.com", ProjectRole.CONTRIBUTOR)));

        assertThrows(ForbiddenOperationException.class, () -> invitationService.invite(2L,
                new InvitationRequest("new@example.com", ProjectRole.CONTRIBUTOR)));
        verify(invitationRepository, never()).save(any(ProjectInvitation.class));
    }

    @Test
    void cannotInviteAsOwner() {
        auth("owner@example.com");
        Project project = project(3L, "Alpha");
        when(projectRepository.findById(3L)).thenReturn(Optional.of(project));
        when(membershipRepository.findByProjectIdAndUserEmail(3L, "owner@example.com"))
                .thenReturn(Optional.of(membership(project, "owner@example.com", ProjectRole.OWNER)));

        assertThrows(IllegalArgumentException.class, () -> invitationService.invite(3L,
                new InvitationRequest("new@example.com", ProjectRole.OWNER)));
    }

    @Test
    void maintainerCannotInviteMaintainer() {
        auth("maintainer@example.com");
        Project project = project(4L, "Alpha");
        when(projectRepository.findById(4L)).thenReturn(Optional.of(project));
        when(membershipRepository.findByProjectIdAndUserEmail(4L, "maintainer@example.com"))
                .thenReturn(Optional.of(membership(project, "maintainer@example.com", ProjectRole.MAINTAINER)));

        assertThrows(ForbiddenOperationException.class, () -> invitationService.invite(4L,
                new InvitationRequest("new@example.com", ProjectRole.MAINTAINER)));
    }

    @Test
    void cannotInviteExistingMember() {
        auth("owner@example.com");
        Project project = project(5L, "Alpha");
        when(projectRepository.findById(5L)).thenReturn(Optional.of(project));
        when(membershipRepository.findByProjectIdAndUserEmail(5L, "owner@example.com"))
                .thenReturn(Optional.of(membership(project, "owner@example.com", ProjectRole.OWNER)));
        when(membershipRepository.existsByProjectIdAndUserEmail(5L, "member@example.com")).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> invitationService.invite(5L,
                new InvitationRequest("member@example.com", ProjectRole.CONTRIBUTOR)));
    }

    @Test
    void cannotInviteSelf() {
        auth("owner@example.com");
        Project project = project(6L, "Alpha");
        when(projectRepository.findById(6L)).thenReturn(Optional.of(project));
        when(membershipRepository.findByProjectIdAndUserEmail(6L, "owner@example.com"))
                .thenReturn(Optional.of(membership(project, "owner@example.com", ProjectRole.OWNER)));

        assertThrows(IllegalArgumentException.class, () -> invitationService.invite(6L,
                new InvitationRequest("owner@example.com", ProjectRole.CONTRIBUTOR)));
    }

    @Test
    void inviteUnknownProjectThrows() {
        auth("owner@example.com");
        when(projectRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> invitationService.invite(99L,
                new InvitationRequest("new@example.com", ProjectRole.CONTRIBUTOR)));
    }

    @Test
    void acceptCreatesMembership() {
        auth("invitee@example.com");
        Project project = project(7L, "Alpha");
        ProjectInvitation invitation = new ProjectInvitation();
        invitation.setId(20L);
        invitation.setProject(project);
        invitation.setInviteeEmail("invitee@example.com");
        invitation.setInviterEmail("owner@example.com");
        invitation.setRole(ProjectRole.CONTRIBUTOR);
        invitation.setStatus(InvitationStatus.PENDING);

        when(invitationRepository.findById(20L)).thenReturn(Optional.of(invitation));
        when(invitationRepository.save(any(ProjectInvitation.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(membershipRepository.existsByProjectIdAndUserEmail(7L, "invitee@example.com")).thenReturn(false);
        when(membershipRepository.save(any(ProjectMembership.class))).thenAnswer(invocation -> invocation.getArgument(0));

        InvitationResponse response = invitationService.accept(20L);

        assertEquals(InvitationStatus.ACCEPTED, response.getStatus());
        verify(membershipRepository).save(any(ProjectMembership.class));
    }

    @Test
    void acceptByNonInviteeThrows() {
        auth("other@example.com");
        Project project = project(8L, "Alpha");
        ProjectInvitation invitation = new ProjectInvitation();
        invitation.setId(21L);
        invitation.setProject(project);
        invitation.setInviteeEmail("invitee@example.com");
        invitation.setRole(ProjectRole.CONTRIBUTOR);
        invitation.setStatus(InvitationStatus.PENDING);
        when(invitationRepository.findById(21L)).thenReturn(Optional.of(invitation));

        assertThrows(ForbiddenOperationException.class, () -> invitationService.accept(21L));
    }

    @Test
    void acceptNonPendingThrows() {
        auth("invitee@example.com");
        Project project = project(9L, "Alpha");
        ProjectInvitation invitation = new ProjectInvitation();
        invitation.setId(22L);
        invitation.setProject(project);
        invitation.setInviteeEmail("invitee@example.com");
        invitation.setRole(ProjectRole.CONTRIBUTOR);
        invitation.setStatus(InvitationStatus.DECLINED);
        when(invitationRepository.findById(22L)).thenReturn(Optional.of(invitation));

        assertThrows(IllegalArgumentException.class, () -> invitationService.accept(22L));
    }

    @Test
    void acceptUnknownInvitationThrows() {
        auth("invitee@example.com");
        when(invitationRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> invitationService.accept(404L));
    }

    @Test
    void declineMarksInvitationDeclined() {
        auth("invitee@example.com");
        Project project = project(10L, "Alpha");
        ProjectInvitation invitation = new ProjectInvitation();
        invitation.setId(23L);
        invitation.setProject(project);
        invitation.setInviteeEmail("invitee@example.com");
        invitation.setRole(ProjectRole.CONTRIBUTOR);
        invitation.setStatus(InvitationStatus.PENDING);
        when(invitationRepository.findById(23L)).thenReturn(Optional.of(invitation));
        when(invitationRepository.save(any(ProjectInvitation.class))).thenAnswer(invocation -> invocation.getArgument(0));

        InvitationResponse response = invitationService.decline(23L);

        assertEquals(InvitationStatus.DECLINED, response.getStatus());
        verify(membershipRepository, never()).save(any(ProjectMembership.class));
    }
}
