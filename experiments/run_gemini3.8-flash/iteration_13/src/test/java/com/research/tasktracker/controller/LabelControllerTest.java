package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.LabelRequest;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.TaskLabelRequest;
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
@WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
public class LabelControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private Long projectId;
    private Long taskId;

    @BeforeEach
    public void setup() throws Exception {
        ProjectRequest projectRequest = new ProjectRequest("Label Web Project", "For testing label endpoints");
        String projectRes = mockMvc.perform(post("/api/projects")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number projIdNum = com.jayway.jsonpath.JsonPath.read(projectRes, "$.id");
        this.projectId = projIdNum.longValue();

        TaskRequest taskRequest = new TaskRequest("Labelled Task", "Desc", TaskStatus.TODO, null, null);
        String taskRes = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(taskRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number taskIdNum = com.jayway.jsonpath.JsonPath.read(taskRes, "$.id");
        this.taskId = taskIdNum.longValue();
    }

    @Test
    public void testCreateLabelEndpointSuccess() throws Exception {
        LabelRequest request = new LabelRequest("Backend", "#007ACC");

        mockMvc.perform(post("/api/projects/" + projectId + "/labels")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.name", is("Backend")))
                .andExpect(jsonPath("$.color", is("#007ACC")))
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())));
    }

    @Test
    public void testCreateLabelInvalidHexColorReturns400() throws Exception {
        LabelRequest request = new LabelRequest("Backend", "invalid-color");

        mockMvc.perform(post("/api/projects/" + projectId + "/labels")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    public void testCreateLabelDuplicateNameReturns400() throws Exception {
        LabelRequest r1 = new LabelRequest("QA", "#112233");
        mockMvc.perform(post("/api/projects/" + projectId + "/labels")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(r1)))
                .andExpect(status().isCreated());

        LabelRequest r2 = new LabelRequest("qa", "#445566");
        mockMvc.perform(post("/api/projects/" + projectId + "/labels")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(r2)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    public void testGetLabelsByProject() throws Exception {
        mockMvc.perform(post("/api/projects/" + projectId + "/labels")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LabelRequest("Label A", "#AAA"))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/projects/" + projectId + "/labels")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LabelRequest("Label B", "#BBB"))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/projects/" + projectId + "/labels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    public void testUpdateAndDeleteLabel() throws Exception {
        String createRes = mockMvc.perform(post("/api/projects/" + projectId + "/labels")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LabelRequest("Original", "#111"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long labelId = ((Number) com.jayway.jsonpath.JsonPath.read(createRes, "$.id")).longValue();

        mockMvc.perform(put("/api/labels/" + labelId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LabelRequest("Renamed", "#222222"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Renamed")))
                .andExpect(jsonPath("$.color", is("#222222")));

        mockMvc.perform(delete("/api/labels/" + labelId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/labels/" + labelId))
                .andExpect(status().isNotFound());
    }

    @Test
    public void testAssignAndRemoveLabelToTaskEndpoints() throws Exception {
        String createRes = mockMvc.perform(post("/api/projects/" + projectId + "/labels")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LabelRequest("UrgentTag", "#FF0000"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long labelId = ((Number) com.jayway.jsonpath.JsonPath.read(createRes, "$.id")).longValue();

        mockMvc.perform(post("/api/tasks/" + taskId + "/labels/" + labelId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.labelIds", hasItem(labelId.intValue())));

        mockMvc.perform(get("/api/tasks/" + taskId + "/labels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name", is("UrgentTag")));

        mockMvc.perform(delete("/api/tasks/" + taskId + "/labels/" + labelId))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/tasks/" + taskId + "/labels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    public void testTaskFilteringByMultipleLabelsAndAndOrModes() throws Exception {
        String l1Res = mockMvc.perform(post("/api/projects/" + projectId + "/labels")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LabelRequest("API", "#111111"))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Long l1Id = ((Number) com.jayway.jsonpath.JsonPath.read(l1Res, "$.id")).longValue();

        String l2Res = mockMvc.perform(post("/api/projects/" + projectId + "/labels")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LabelRequest("Security", "#222222"))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Long l2Id = ((Number) com.jayway.jsonpath.JsonPath.read(l2Res, "$.id")).longValue();

        // Task 1: API only
        mockMvc.perform(post("/api/tasks/" + taskId + "/labels/" + l1Id)).andExpect(status().isOk());

        // Task 2: API and Security
        TaskRequest t2Req = new TaskRequest("Second Task", "Desc", TaskStatus.TODO, null, null);
        String t2Res = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(t2Req)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Long t2Id = ((Number) com.jayway.jsonpath.JsonPath.read(t2Res, "$.id")).longValue();
        mockMvc.perform(post("/api/tasks/" + t2Id + "/labels/" + l1Id)).andExpect(status().isOk());
        mockMvc.perform(post("/api/tasks/" + t2Id + "/labels/" + l2Id)).andExpect(status().isOk());

        // Filter with OR mode: both tasks have at least one of (API, Security)
        mockMvc.perform(get("/api/tasks")
                .param("projectId", projectId.toString())
                .param("labels", "API,Security")
                .param("labelMode", "OR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(2)));

        // Filter with AND mode: only Task 2 has both API and Security
        mockMvc.perform(get("/api/tasks")
                .param("projectId", projectId.toString())
                .param("labels", "API,Security")
                .param("labelMode", "AND"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].id", is(t2Id.intValue())));
    }

    @Test
    public void testLabelUsageStatsEndpoint() throws Exception {
        String l1Res = mockMvc.perform(post("/api/projects/" + projectId + "/labels")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LabelRequest("DevOps", "#333333"))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Long labelId = ((Number) com.jayway.jsonpath.JsonPath.read(l1Res, "$.id")).longValue();

        mockMvc.perform(post("/api/tasks/" + taskId + "/labels/" + labelId)).andExpect(status().isOk());

        mockMvc.perform(get("/api/projects/" + projectId + "/labels/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].labelName", is("DevOps")))
                .andExpect(jsonPath("$[0].taskCount", is(1)))
                .andExpect(jsonPath("$[0].completedTaskCount", is(0)))
                .andExpect(jsonPath("$[0].openTaskCount", is(1)));
    }
}
