package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.AttachmentRequest;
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
public class AttachmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private Long projectId;
    private Long taskId;

    @BeforeEach
    public void setup() throws Exception {
        RegisterRequest adminReg = new RegisterRequest("admin_att", "admin_att@example.com", "password123", "ADMIN");
        String adminRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(adminReg)))
                .andReturn().getResponse().getContentAsString();
        String adminToken = com.jayway.jsonpath.JsonPath.read(adminRes, "$.token");

        ProjectRequest projectRequest = new ProjectRequest("Attachment Web Project", "For attachment endpoints");
        String projectRes = mockMvc.perform(post("/api/projects")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number projIdNum = com.jayway.jsonpath.JsonPath.read(projectRes, "$.id");
        this.projectId = projIdNum.longValue();

        TaskRequest taskRequest = new TaskRequest("Task For Attachments", "Desc", TaskStatus.TODO, null, null);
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
    @WithMockUser(username = "user_uploader", roles = {"MEMBER"})
    public void testAddAttachmentSuccess() throws Exception {
        AttachmentRequest request = new AttachmentRequest("diagram.png", 2048L, "image/png", "a1b2c3d4");

        mockMvc.perform(post("/api/tasks/" + taskId + "/attachments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.taskId", is(taskId.intValue())))
                .andExpect(jsonPath("$.filename", is("diagram.png")))
                .andExpect(jsonPath("$.size", is(2048)))
                .andExpect(jsonPath("$.mimeType", is("image/png")))
                .andExpect(jsonPath("$.checksum", is("a1b2c3d4")))
                .andExpect(jsonPath("$.uploader", is("user_uploader")));
    }

    @Test
    @WithMockUser(username = "user_uploader", roles = {"MEMBER"})
    public void testAddAttachmentValidationFailureReturns400() throws Exception {
        AttachmentRequest invalidRequest = new AttachmentRequest("", -5L);

        mockMvc.perform(post("/api/tasks/" + taskId + "/attachments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    @WithMockUser(username = "user_uploader", roles = {"MEMBER"})
    public void testAddAttachmentNonExistentTaskReturns404() throws Exception {
        AttachmentRequest request = new AttachmentRequest("doc.pdf", 1024L);

        mockMvc.perform(post("/api/tasks/999999/attachments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    @WithMockUser(username = "user_uploader", roles = {"MEMBER"})
    public void testGetAttachmentsListAndById() throws Exception {
        mockMvc.perform(post("/api/tasks/" + taskId + "/attachments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new AttachmentRequest("f1.txt", 100L))))
                .andExpect(status().isCreated());

        String createRes = mockMvc.perform(post("/api/tasks/" + taskId + "/attachments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new AttachmentRequest("f2.txt", 200L))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number f2IdNum = com.jayway.jsonpath.JsonPath.read(createRes, "$.id");
        Long f2Id = f2IdNum.longValue();

        mockMvc.perform(get("/api/tasks/" + taskId + "/attachments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get("/api/tasks/" + taskId + "/attachments/" + f2Id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(f2Id.intValue())))
                .andExpect(jsonPath("$.filename", is("f2.txt")));
    }

    @Test
    @WithMockUser(username = "user_uploader", roles = {"MEMBER"})
    public void testDeleteAttachmentByAuthorReturns204() throws Exception {
        String createRes = mockMvc.perform(post("/api/tasks/" + taskId + "/attachments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new AttachmentRequest("delete_me.txt", 500L))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number attIdNum = com.jayway.jsonpath.JsonPath.read(createRes, "$.id");
        Long attId = attIdNum.longValue();

        mockMvc.perform(delete("/api/tasks/" + taskId + "/attachments/" + attId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/" + taskId + "/attachments/" + attId))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "other_member", roles = {"MEMBER"})
    public void testDeleteAttachmentByOtherMemberForbiddenReturns403() throws Exception {
        String createRes = mockMvc.perform(post("/api/tasks/" + taskId + "/attachments")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("user_uploader").roles("MEMBER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new AttachmentRequest("private.pdf", 1000L))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number attIdNum = com.jayway.jsonpath.JsonPath.read(createRes, "$.id");
        Long attId = attIdNum.longValue();

        mockMvc.perform(delete("/api/tasks/" + taskId + "/attachments/" + attId))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }

    @Test
    @WithMockUser(username = "user_uploader", roles = {"MEMBER"})
    public void testProjectStorageQuotaEndpoint() throws Exception {
        mockMvc.perform(post("/api/tasks/" + taskId + "/attachments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new AttachmentRequest("log1.txt", 1024L))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/projects/" + projectId + "/storage-quota"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())))
                .andExpect(jsonPath("$.usedBytes", is(1024)))
                .andExpect(jsonPath("$.maxBytes", is(52428800)))
                .andExpect(jsonPath("$.remainingBytes", is(52428800 - 1024)))
                .andExpect(jsonPath("$.fileCount", is(1)));
    }

    @Test
    public void testUnauthenticatedCannotAccessAttachments() throws Exception {
        mockMvc.perform(get("/api/tasks/" + taskId + "/attachments"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/tasks/" + taskId + "/attachments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new AttachmentRequest("unauth.txt", 100L))))
                .andExpect(status().isUnauthorized());
    }
}
