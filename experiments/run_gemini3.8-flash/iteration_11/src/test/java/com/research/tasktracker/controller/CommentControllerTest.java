package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.CommentRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class CommentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private Long projectId;
    private Long taskId;

    @BeforeEach
    public void setup() throws Exception {
        RegisterRequest adminReg = new RegisterRequest("admin_commenter", "admin_commenter@example.com", "password123", "ADMIN");
        String adminRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(adminReg)))
                .andReturn().getResponse().getContentAsString();
        String adminToken = com.jayway.jsonpath.JsonPath.read(adminRes, "$.token");

        ProjectRequest projectRequest = new ProjectRequest("Comment Web Project", "For comment endpoints testing");
        String projectRes = mockMvc.perform(post("/api/projects")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number projIdNum = com.jayway.jsonpath.JsonPath.read(projectRes, "$.id");
        this.projectId = projIdNum.longValue();

        TaskRequest taskRequest = new TaskRequest("Task For Comments", "Desc", TaskStatus.TODO, null, null);
        String taskRes = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(taskRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number taskIdNum = com.jayway.jsonpath.JsonPath.read(taskRes, "$.id");
        this.taskId = taskIdNum.longValue();
    }

    @Test
    @WithMockUser(username = "user_alice", roles = {"MEMBER"})
    public void testCreateCommentSuccess() throws Exception {
        CommentRequest request = new CommentRequest("Looks good to me");

        mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.taskId", is(taskId.intValue())))
                .andExpect(jsonPath("$.content", is("Looks good to me")))
                .andExpect(jsonPath("$.authorUsername", is("user_alice")))
                .andExpect(jsonPath("$.createdAt", notNullValue()));
    }

    @Test
    @WithMockUser(username = "user_alice", roles = {"MEMBER"})
    public void testCreateCommentValidationFailureReturns400() throws Exception {
        CommentRequest request = new CommentRequest("");

        mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    @WithMockUser(username = "user_alice", roles = {"MEMBER"})
    public void testCreateCommentNonExistentTaskReturns404() throws Exception {
        CommentRequest request = new CommentRequest("Valid comment text");

        mockMvc.perform(post("/api/tasks/999999/comments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    @WithMockUser(username = "user_alice", roles = {"MEMBER"})
    public void testGetCommentsListByTaskId() throws Exception {
        mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CommentRequest("Comment 1"))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CommentRequest("Comment 2"))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/tasks/" + taskId + "/comments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].content", is("Comment 1")))
                .andExpect(jsonPath("$[1].content", is("Comment 2")));
    }

    @Test
    @WithMockUser(username = "user_alice", roles = {"MEMBER"})
    public void testGetCommentById() throws Exception {
        String createRes = mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CommentRequest("Fetch me"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number commentIdNum = com.jayway.jsonpath.JsonPath.read(createRes, "$.id");
        Long commentId = commentIdNum.longValue();

        mockMvc.perform(get("/api/tasks/" + taskId + "/comments/" + commentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(commentId.intValue())))
                .andExpect(jsonPath("$.content", is("Fetch me")));
    }

    @Test
    @WithMockUser(username = "user_alice", roles = {"MEMBER"})
    public void testUpdateCommentByAuthor() throws Exception {
        String createRes = mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CommentRequest("Before edit"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number commentIdNum = com.jayway.jsonpath.JsonPath.read(createRes, "$.id");
        Long commentId = commentIdNum.longValue();

        mockMvc.perform(put("/api/tasks/" + taskId + "/comments/" + commentId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CommentRequest("After edit"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", is("After edit")));
    }

    @Test
    @WithMockUser(username = "user_bob", roles = {"MEMBER"})
    public void testUpdateCommentByOtherMemberForbiddenReturns403() throws Exception {
        String createRes = mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("user_alice").roles("MEMBER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CommentRequest("Alice note"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number commentIdNum = com.jayway.jsonpath.JsonPath.read(createRes, "$.id");
        Long commentId = commentIdNum.longValue();

        mockMvc.perform(put("/api/tasks/" + taskId + "/comments/" + commentId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CommentRequest("Bob editing Alice note"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
    public void testUpdateCommentByAdminAllowedReturns200() throws Exception {
        String createRes = mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("user_alice").roles("MEMBER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CommentRequest("Alice note"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number commentIdNum = com.jayway.jsonpath.JsonPath.read(createRes, "$.id");
        Long commentId = commentIdNum.longValue();

        mockMvc.perform(put("/api/tasks/" + taskId + "/comments/" + commentId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CommentRequest("Admin edited note"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", is("Admin edited note")));
    }

    @Test
    @WithMockUser(username = "user_bob", roles = {"MEMBER"})
    public void testDeleteCommentByOtherMemberForbiddenReturns403() throws Exception {
        String createRes = mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("user_alice").roles("MEMBER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CommentRequest("Alice note"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number commentIdNum = com.jayway.jsonpath.JsonPath.read(createRes, "$.id");
        Long commentId = commentIdNum.longValue();

        mockMvc.perform(delete("/api/tasks/" + taskId + "/comments/" + commentId))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }

    @Test
    @WithMockUser(username = "user_alice", roles = {"MEMBER"})
    public void testDeleteCommentByAuthorReturns204() throws Exception {
        String createRes = mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CommentRequest("Alice delete me"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number commentIdNum = com.jayway.jsonpath.JsonPath.read(createRes, "$.id");
        Long commentId = commentIdNum.longValue();

        mockMvc.perform(delete("/api/tasks/" + taskId + "/comments/" + commentId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/" + taskId + "/comments/" + commentId))
                .andExpect(status().isNotFound());
    }

    @Test
    public void testMentionTriggersNotificationAndEmailEndpoints() throws Exception {
        RegisterRequest targetUser = new RegisterRequest("notify_dev", "notify_dev@example.com", "password123", "MEMBER");
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(targetUser)))
                .andExpect(status().isCreated());

        RegisterRequest authorUser = new RegisterRequest("author_lead", "author_lead@example.com", "password123", "MEMBER");
        String authorRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(authorUser)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String authorToken = com.jayway.jsonpath.JsonPath.read(authorRes, "$.token");

        CommentRequest commentReq = new CommentRequest("Please check this bug @notify_dev ASAP!");
        mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                .header("Authorization", "Bearer " + authorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(commentReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mentionedUsernames", hasItem("notify_dev")));

        mockMvc.perform(get("/api/notifications")
                .header("Authorization", "Bearer " + authorToken)
                .param("recipientEmail", "notify_dev@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$[0].type", is("COMMENT_MENTION")))
                .andExpect(jsonPath("$[0].relatedTaskId", is(taskId.intValue())));

        mockMvc.perform(get("/api/notifications/emails")
                .header("Authorization", "Bearer " + authorToken)
                .param("recipient", "notify_dev@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(1)));
    }

    @Test
    public void testUnauthenticatedCannotAccessComments() throws Exception {
        mockMvc.perform(get("/api/tasks/" + taskId + "/comments"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CommentRequest("Unauthenticated"))))
                .andExpect(status().isUnauthorized());
    }
}
