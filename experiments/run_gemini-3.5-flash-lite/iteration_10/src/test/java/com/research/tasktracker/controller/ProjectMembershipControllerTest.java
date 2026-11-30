package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.config.SecurityConfig;
import com.research.tasktracker.dto.InviteMemberRequest;
import com.research.tasktracker.model.InvitationStatus;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMember;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.security.CustomUserDetailsService;
import com.research.tasktracker.security.JwtTokenProvider;
import com.research.tasktracker.service.ProjectService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ProjectController.class)
@Import(SecurityConfig.class)
class ProjectMembershipControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ProjectService projectService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @WithMockUser(username = "owner@research.com")
    void testInviteMemberSuccess() throws Exception {
        InviteMemberRequest req = new InviteMemberRequest("colleague@research.com", ProjectRole.CONTRIBUTOR);

        Project project = new Project("Research Project", "Desc");
        project.setId(1L);

        ProjectMember member = new ProjectMember(project, "colleague@research.com", ProjectRole.CONTRIBUTOR, InvitationStatus.PENDING);
        member.setId(10L);

        when(projectService.inviteMember(eq(1L), eq("colleague@research.com"), eq(ProjectRole.CONTRIBUTOR)))
                .thenReturn(member);

        mockMvc.perform(post("/api/projects/1/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.userEmail").value("colleague@research.com"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.role").value("CONTRIBUTOR"));
    }

    @Test
    @WithMockUser(username = "contributor@research.com")
    void testInviteMemberUnauthorizedForbidden() throws Exception {
        InviteMemberRequest req = new InviteMemberRequest("someone@research.com", ProjectRole.CONTRIBUTOR);

        when(projectService.inviteMember(eq(1L), any(), any()))
                .thenThrow(new SecurityException("Unauthorized to invite members to this project"));

        mockMvc.perform(post("/api/projects/1/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "colleague@research.com")
    void testRespondToInvitationAccepted() throws Exception {
        Project project = new Project("Research Project", "Desc");
        project.setId(1L);

        ProjectMember member = new ProjectMember(project, "colleague@research.com", ProjectRole.CONTRIBUTOR, InvitationStatus.ACCEPTED);
        member.setId(10L);

        when(projectService.respondToInvitation(eq(1L), eq(InvitationStatus.ACCEPTED)))
                .thenReturn(member);

        mockMvc.perform(patch("/api/projects/1/invitation")
                        .param("status", "ACCEPTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
    }
}
