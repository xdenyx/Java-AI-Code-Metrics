package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.InvitationRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.InvitationStatus;
import com.research.tasktracker.model.ProjectMembership;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectInvitationRepository;
import com.research.tasktracker.repository.ProjectMembershipRepository;
import com.research.tasktracker.repository.ProjectRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProjectMembershipIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMembershipRepository membershipRepository;

    @Autowired
    private ProjectInvitationRepository invitationRepository;

    private Long createProjectAs(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects")
                        .with(user(email).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectRequest("Alpha", "desc"))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private Long createTaskAs(String email, Long projectId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .with(user(email).roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TaskRequest("Task", "desc", TaskStatus.TODO, null))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private Long inviteAs(String email, Long projectId, String invitee, ProjectRole role) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/projects/" + projectId + "/invitations")
                        .with(user(email).roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new InvitationRequest(invitee, role))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void creatorBecomesOwner() throws Exception {
        Long projectId = createProjectAs("owner@example.com");

        List<ProjectMembership> memberships = membershipRepository.findByProjectIdOrderByIdAsc(projectId);
        assertEquals(1, memberships.size());
        assertEquals("owner@example.com", memberships.get(0).getUserEmail());
        assertEquals(ProjectRole.OWNER, memberships.get(0).getRole());
    }

    @Test
    void nonMemberCannotReadTask() throws Exception {
        Long projectId = createProjectAs("owner@example.com");
        Long taskId = createTaskAs("owner@example.com", projectId);

        mockMvc.perform(get("/api/tasks/" + taskId).with(user("outsider@example.com").roles("MEMBER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void nonMemberCannotCreateTask() throws Exception {
        Long projectId = createProjectAs("owner@example.com");

        mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .with(user("outsider@example.com").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TaskRequest("Sneaky", "desc", TaskStatus.TODO, null))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void inviteAndAcceptGrantsAccess() throws Exception {
        Long projectId = createProjectAs("owner@example.com");
        Long taskId = createTaskAs("owner@example.com", projectId);
        Long invitationId = inviteAs("owner@example.com", projectId, "invitee@example.com", ProjectRole.CONTRIBUTOR);

        mockMvc.perform(get("/api/invitations").with(user("invitee@example.com").roles("MEMBER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(invitationId))
                .andExpect(jsonPath("$[0].status").value("PENDING"));

        mockMvc.perform(post("/api/invitations/" + invitationId + "/accept")
                        .with(user("invitee@example.com").roles("MEMBER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        mockMvc.perform(get("/api/tasks/" + taskId).with(user("invitee@example.com").roles("MEMBER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(taskId));

        mockMvc.perform(get("/api/projects/" + projectId + "/members")
                        .with(user("invitee@example.com").roles("MEMBER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void declineDoesNotGrantAccess() throws Exception {
        Long projectId = createProjectAs("owner@example.com");
        Long taskId = createTaskAs("owner@example.com", projectId);
        Long invitationId = inviteAs("owner@example.com", projectId, "invitee@example.com", ProjectRole.CONTRIBUTOR);

        mockMvc.perform(post("/api/invitations/" + invitationId + "/decline")
                        .with(user("invitee@example.com").roles("MEMBER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"));

        mockMvc.perform(get("/api/tasks/" + taskId).with(user("invitee@example.com").roles("MEMBER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void contributorCannotInvite() throws Exception {
        Long projectId = createProjectAs("owner@example.com");
        Long invitationId = inviteAs("owner@example.com", projectId, "contributor@example.com", ProjectRole.CONTRIBUTOR);
        mockMvc.perform(post("/api/invitations/" + invitationId + "/accept")
                        .with(user("contributor@example.com").roles("MEMBER")))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/projects/" + projectId + "/invitations")
                        .with(user("contributor@example.com").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new InvitationRequest("other@example.com", ProjectRole.CONTRIBUTOR))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void cannotInviteAsOwnerRole() throws Exception {
        Long projectId = createProjectAs("owner@example.com");

        mockMvc.perform(post("/api/projects/" + projectId + "/invitations")
                        .with(user("owner@example.com").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new InvitationRequest("other@example.com", ProjectRole.OWNER))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void cannotInviteExistingMember() throws Exception {
        Long projectId = createProjectAs("owner@example.com");

        mockMvc.perform(post("/api/projects/" + projectId + "/invitations")
                        .with(user("owner@example.com").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new InvitationRequest("owner@example.com", ProjectRole.CONTRIBUTOR))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void cannotCreateDuplicatePendingInvitation() throws Exception {
        Long projectId = createProjectAs("owner@example.com");
        inviteAs("owner@example.com", projectId, "invitee@example.com", ProjectRole.CONTRIBUTOR);

        mockMvc.perform(post("/api/projects/" + projectId + "/invitations")
                        .with(user("owner@example.com").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new InvitationRequest("invitee@example.com", ProjectRole.CONTRIBUTOR))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void acceptByNonInviteeReturnsForbidden() throws Exception {
        Long projectId = createProjectAs("owner@example.com");
        Long invitationId = inviteAs("owner@example.com", projectId, "invitee@example.com", ProjectRole.CONTRIBUTOR);

        mockMvc.perform(post("/api/invitations/" + invitationId + "/accept")
                        .with(user("other@example.com").roles("MEMBER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void acceptNonPendingReturnsBadRequest() throws Exception {
        Long projectId = createProjectAs("owner@example.com");
        Long invitationId = inviteAs("owner@example.com", projectId, "invitee@example.com", ProjectRole.CONTRIBUTOR);
        mockMvc.perform(post("/api/invitations/" + invitationId + "/decline")
                        .with(user("invitee@example.com").roles("MEMBER")))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/invitations/" + invitationId + "/accept")
                        .with(user("invitee@example.com").roles("MEMBER")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void acceptUnknownInvitationReturnsNotFound() throws Exception {
        mockMvc.perform(post("/api/invitations/999999/accept")
                        .with(user("invitee@example.com").roles("MEMBER")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void inviteToUnknownProjectReturnsNotFound() throws Exception {
        mockMvc.perform(post("/api/projects/999999/invitations")
                        .with(user("owner@example.com").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new InvitationRequest("invitee@example.com", ProjectRole.CONTRIBUTOR))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void ownerCanRemoveMemberAndRevokeAccess() throws Exception {
        Long projectId = createProjectAs("owner@example.com");
        Long taskId = createTaskAs("owner@example.com", projectId);
        Long invitationId = inviteAs("owner@example.com", projectId, "invitee@example.com", ProjectRole.CONTRIBUTOR);
        mockMvc.perform(post("/api/invitations/" + invitationId + "/accept")
                        .with(user("invitee@example.com").roles("MEMBER")))
                .andExpect(status().isOk());

        Long memberId = membershipRepository.findByProjectIdOrderByIdAsc(projectId).stream()
                .filter(m -> "invitee@example.com".equals(m.getUserEmail()))
                .findFirst().get().getId();

        mockMvc.perform(delete("/api/projects/" + projectId + "/members/" + memberId)
                        .with(user("owner@example.com").roles("MEMBER")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/" + taskId).with(user("invitee@example.com").roles("MEMBER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void invitationStartsAsPending() throws Exception {
        Long projectId = createProjectAs("owner@example.com");
        inviteAs("owner@example.com", projectId, "invitee@example.com", ProjectRole.CONTRIBUTOR);

        assertTrue(invitationRepository.findByProjectIdOrderByIdDesc(projectId).stream()
                .allMatch(i -> i.getStatus() == InvitationStatus.PENDING));
    }
}
