package com.research.tasktracker;

import com.research.tasktracker.dto.InvitationRequest;
import com.research.tasktracker.dto.InvitationResponse;
import com.research.tasktracker.model.InvitationStatus;
import com.research.tasktracker.model.ProjectInvitation;
import com.research.tasktracker.model.ProjectMember;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.repository.ProjectInvitationRepository;
import com.research.tasktracker.repository.ProjectMemberRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.service.AuditService;
import com.research.tasktracker.service.DuplicateResourceException;
import com.research.tasktracker.service.ForbiddenOperationException;
import com.research.tasktracker.service.InvalidRequestException;
import com.research.tasktracker.service.MembershipService;
import com.research.tasktracker.service.ResourceNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MembershipServiceTest {

    private ProjectMemberRepository members;
    private ProjectInvitationRepository invitations;
    private ProjectRepository projects;
    private UserRepository users;
    private AuditService audit;
    private MembershipService service;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        members = Mockito.mock(ProjectMemberRepository.class);
        invitations = Mockito.mock(ProjectInvitationRepository.class);
        projects = Mockito.mock(ProjectRepository.class);
        users = Mockito.mock(UserRepository.class);
        audit = Mockito.mock(AuditService.class);
        service = new MembershipService(members, invitations, projects, users, audit);
        Mockito.when(audit.currentPrincipal()).thenReturn("alice");
        Mockito.when(projects.existsById(1L)).thenReturn(true);
        Mockito.when(users.existsByUsername("bob")).thenReturn(true);
        Mockito.when(invitations.save(Mockito.any(ProjectInvitation.class))).thenAnswer(inv -> {
            ProjectInvitation i = inv.getArgument(0);
            if (i.getId() == null) {
                i.setId(50L);
            }
            return i;
        });
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void actorRole(ProjectRole role) {
        Mockito.when(members.findByProjectIdAndUsername(1L, "alice"))
                .thenReturn(Optional.of(new ProjectMember(1L, "alice", role)));
    }

    private InvitationRequest req(String user, ProjectRole role) {
        InvitationRequest r = new InvitationRequest();
        r.setUsername(user);
        r.setRole(role);
        return r;
    }

    private ProjectInvitation pending(String invitee) {
        ProjectInvitation i = new ProjectInvitation();
        i.setId(50L);
        i.setProjectId(1L);
        i.setInvitee(invitee);
        i.setRole(ProjectRole.MAINTAINER);
        i.setStatus(InvitationStatus.PENDING);
        Mockito.when(invitations.findById(50L)).thenReturn(Optional.of(i));
        return i;
    }

    @Test
    void ownerCanInviteAnyRole() {
        actorRole(ProjectRole.OWNER);
        InvitationResponse r = service.invite(1L, req("bob", ProjectRole.OWNER));
        assertEquals(InvitationStatus.PENDING, r.getStatus());
        assertEquals("alice", r.getInvitedBy());
        assertEquals(ProjectRole.OWNER, r.getRole());
    }

    @Test
    void maintainerOnlyInvitesContributors() {
        actorRole(ProjectRole.MAINTAINER);
        assertThrows(ForbiddenOperationException.class,
                () -> service.invite(1L, req("bob", ProjectRole.MAINTAINER)));
        assertEquals(ProjectRole.CONTRIBUTOR,
                service.invite(1L, req("bob", ProjectRole.CONTRIBUTOR)).getRole());
    }

    @Test
    void contributorAndNonMemberCannotInvite() {
        actorRole(ProjectRole.CONTRIBUTOR);
        assertThrows(ForbiddenOperationException.class,
                () -> service.invite(1L, req("bob", ProjectRole.CONTRIBUTOR)));
        Mockito.when(members.findByProjectIdAndUsername(1L, "alice")).thenReturn(Optional.empty());
        assertThrows(ForbiddenOperationException.class,
                () -> service.invite(1L, req("bob", ProjectRole.CONTRIBUTOR)));
    }

    @Test
    void inviteUnknownUserOrProjectIsNotFound() {
        actorRole(ProjectRole.OWNER);
        assertThrows(ResourceNotFoundException.class,
                () -> service.invite(1L, req("ghost", ProjectRole.CONTRIBUTOR)));
        assertThrows(ResourceNotFoundException.class,
                () -> service.invite(2L, req("bob", ProjectRole.CONTRIBUTOR)));
    }

    @Test
    void duplicateInvitesAndExistingMembersAreConflicts() {
        actorRole(ProjectRole.OWNER);
        Mockito.when(invitations.existsByProjectIdAndInviteeAndStatus(1L, "bob", InvitationStatus.PENDING))
                .thenReturn(true);
        assertThrows(DuplicateResourceException.class,
                () -> service.invite(1L, req("bob", ProjectRole.CONTRIBUTOR)));
        Mockito.when(members.findByProjectIdAndUsername(1L, "bob"))
                .thenReturn(Optional.of(new ProjectMember(1L, "bob", ProjectRole.CONTRIBUTOR)));
        assertThrows(DuplicateResourceException.class,
                () -> service.invite(1L, req("bob", ProjectRole.CONTRIBUTOR)));
    }

    @Test
    void acceptCreatesMembershipWithInvitedRole() {
        pending("alice");
        Mockito.when(members.findByProjectIdAndUsername(1L, "alice")).thenReturn(Optional.empty());
        InvitationResponse r = service.accept(50L);
        assertEquals(InvitationStatus.ACCEPTED, r.getStatus());
        Mockito.verify(members).save(Mockito.any(ProjectMember.class));
    }

    @Test
    void declineDoesNotCreateMembership() {
        pending("alice");
        assertEquals(InvitationStatus.DECLINED, service.decline(50L).getStatus());
        Mockito.verify(members, Mockito.never()).save(Mockito.any(ProjectMember.class));
    }

    @Test
    void onlyInviteeCanRespondAndOnlyOnce() {
        pending("bob");
        assertThrows(ForbiddenOperationException.class, () -> service.accept(50L));
        ProjectInvitation done = pending("alice");
        done.setStatus(InvitationStatus.DECLINED);
        assertThrows(DuplicateResourceException.class, () -> service.accept(50L));
        Mockito.when(invitations.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.accept(99L));
    }

    @Test
    void lastOwnerCannotBeDemotedOrRemoved() {
        actorRole(ProjectRole.OWNER);
        Mockito.when(members.countByProjectIdAndRole(1L, ProjectRole.OWNER)).thenReturn(1L);
        assertThrows(InvalidRequestException.class,
                () -> service.changeRole(1L, "alice", ProjectRole.CONTRIBUTOR));
        assertThrows(InvalidRequestException.class, () -> service.removeMember(1L, "alice"));
    }

    @Test
    void ownerCanChangeRoleOfMember() {
        actorRole(ProjectRole.OWNER);
        Mockito.when(members.findByProjectIdAndUsername(1L, "bob"))
                .thenReturn(Optional.of(new ProjectMember(1L, "bob", ProjectRole.CONTRIBUTOR)));
        assertEquals(ProjectRole.MAINTAINER,
                service.changeRole(1L, "bob", ProjectRole.MAINTAINER).getRole());
    }

    @Test
    void nonOwnerCannotChangeRolesOrRemoveOthers() {
        actorRole(ProjectRole.MAINTAINER);
        assertThrows(ForbiddenOperationException.class,
                () -> service.changeRole(1L, "bob", ProjectRole.OWNER));
        assertThrows(ForbiddenOperationException.class, () -> service.removeMember(1L, "bob"));
    }

    @Test
    void canAccessRules() {
        Mockito.when(members.existsByProjectId(1L)).thenReturn(false);
        assertTrue(service.canAccess(1L, "x", false));
        Mockito.when(members.existsByProjectId(1L)).thenReturn(true);
        assertFalse(service.canAccess(1L, "x", false));
        assertTrue(service.canAccess(1L, "x", true));
        Mockito.when(members.findByProjectIdAndUsername(1L, "x"))
                .thenReturn(Optional.of(new ProjectMember(1L, "x", ProjectRole.CONTRIBUTOR)));
        assertTrue(service.canAccess(1L, "x", false));
    }
}
