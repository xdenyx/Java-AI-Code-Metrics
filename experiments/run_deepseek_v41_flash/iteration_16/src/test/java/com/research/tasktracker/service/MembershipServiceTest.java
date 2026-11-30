package com.research.tasktracker.service;

import com.research.tasktracker.dto.MemberResponse;
import com.research.tasktracker.exception.ForbiddenOperationException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMembership;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.repository.ProjectMembershipRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;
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
class MembershipServiceTest {

    @Mock
    private ProjectMembershipRepository membershipRepository;

    @InjectMocks
    private MembershipService membershipService;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void auth(String email, String authority) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(email, null,
                        AuthorityUtils.createAuthorityList(authority)));
    }

    @Test
    void hasAccessReturnsTrueWhenProjectHasNoMemberships() {
        when(membershipRepository.countByProjectId(1L)).thenReturn(0L);

        assertTrue(membershipService.hasAccess(1L));
    }

    @Test
    void hasAccessReturnsTrueForExistingMember() {
        auth("dev@example.com", "ROLE_MEMBER");
        when(membershipRepository.countByProjectId(2L)).thenReturn(1L);
        when(membershipRepository.existsByProjectIdAndUserEmail(2L, "dev@example.com")).thenReturn(true);

        assertTrue(membershipService.hasAccess(2L));
    }

    @Test
    void hasAccessReturnsFalseForNonMemberWhenMembersExist() {
        auth("outsider@example.com", "ROLE_MEMBER");
        when(membershipRepository.countByProjectId(3L)).thenReturn(2L);
        when(membershipRepository.existsByProjectIdAndUserEmail(3L, "outsider@example.com")).thenReturn(false);

        assertFalse(membershipService.hasAccess(3L));
    }

    @Test
    void requireAccessThrowsForNonMember() {
        auth("outsider@example.com", "ROLE_MEMBER");
        when(membershipRepository.countByProjectId(4L)).thenReturn(1L);
        when(membershipRepository.existsByProjectIdAndUserEmail(4L, "outsider@example.com")).thenReturn(false);

        assertThrows(ForbiddenOperationException.class, () -> membershipService.requireAccess(4L));
    }

    @Test
    void addMemberPersistsWithGivenRole() {
        Project project = new Project("Alpha", "desc");
        project.setId(10L);
        when(membershipRepository.save(any(ProjectMembership.class))).thenAnswer(invocation -> {
            ProjectMembership m = invocation.getArgument(0);
            m.setId(100L);
            return m;
        });

        ProjectMembership saved = membershipService.addMember(project, "user@example.com", ProjectRole.MAINTAINER);

        assertEquals(100L, saved.getId());
        assertEquals("user@example.com", saved.getUserEmail());
        assertEquals(ProjectRole.MAINTAINER, saved.getRole());
    }

    @Test
    void findByProjectReturnsMappedMembers() {
        Project project = new Project("Beta", "d");
        project.setId(20L);
        ProjectMembership m1 = new ProjectMembership();
        m1.setId(1L);
        m1.setProject(project);
        m1.setUserEmail("a@example.com");
        m1.setRole(ProjectRole.OWNER);
        ProjectMembership m2 = new ProjectMembership();
        m2.setId(2L);
        m2.setProject(project);
        m2.setUserEmail("b@example.com");
        m2.setRole(ProjectRole.CONTRIBUTOR);
        when(membershipRepository.findByProjectIdOrderByIdAsc(20L)).thenReturn(Arrays.asList(m1, m2));

        List<MemberResponse> members = membershipService.findByProject(20L);

        assertEquals(2, members.size());
        assertEquals(ProjectRole.OWNER, members.get(0).getRole());
        assertEquals(ProjectRole.CONTRIBUTOR, members.get(1).getRole());
    }

    @Test
    void removeMemberRequiresOwnerCaller() {
        auth("member@example.com", "ROLE_MEMBER");
        Project project = new Project("Gamma", "d");
        project.setId(30L);
        ProjectMembership target = new ProjectMembership();
        target.setId(5L);
        target.setProject(project);
        target.setUserEmail("target@example.com");
        target.setRole(ProjectRole.CONTRIBUTOR);
        ProjectMembership caller = new ProjectMembership();
        caller.setId(6L);
        caller.setProject(project);
        caller.setUserEmail("member@example.com");
        caller.setRole(ProjectRole.MAINTAINER);

        when(membershipRepository.findById(5L)).thenReturn(Optional.of(target));
        when(membershipRepository.findByProjectIdAndUserEmail(30L, "member@example.com"))
                .thenReturn(Optional.of(caller));

        assertThrows(ForbiddenOperationException.class, () -> membershipService.removeMember(5L));
        verify(membershipRepository, never()).delete(any(ProjectMembership.class));
    }

    @Test
    void removeMemberByOwnerSucceeds() {
        auth("owner@example.com", "ROLE_MEMBER");
        Project project = new Project("Delta", "d");
        project.setId(40L);
        ProjectMembership target = new ProjectMembership();
        target.setId(7L);
        target.setProject(project);
        target.setUserEmail("target@example.com");
        target.setRole(ProjectRole.CONTRIBUTOR);
        ProjectMembership caller = new ProjectMembership();
        caller.setId(8L);
        caller.setProject(project);
        caller.setUserEmail("owner@example.com");
        caller.setRole(ProjectRole.OWNER);

        when(membershipRepository.findById(7L)).thenReturn(Optional.of(target));
        when(membershipRepository.findByProjectIdAndUserEmail(40L, "owner@example.com"))
                .thenReturn(Optional.of(caller));

        membershipService.removeMember(7L);

        verify(membershipRepository).delete(target);
    }

    @Test
    void removeUnknownMemberThrows() {
        when(membershipRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> membershipService.removeMember(999L));
    }
}
