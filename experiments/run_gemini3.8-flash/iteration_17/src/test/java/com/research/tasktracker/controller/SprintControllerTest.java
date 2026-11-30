package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.SprintRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.SprintStatus;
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
import java.time.LocalDate;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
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
public class SprintControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private Long projectId;

    @BeforeEach
    public void setup() throws Exception {
        ProjectRequest projectRequest = new ProjectRequest("Sprint Web Project", "For sprint endpoints testing");
        String projectRes = mockMvc.perform(post("/api/projects")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number projIdNum = com.jayway.jsonpath.JsonPath.read(projectRes, "$.id");
        this.projectId = projIdNum.longValue();
    }

    @Test
    public void testCreateSprintSuccess() throws Exception {
        SprintRequest request = new SprintRequest("Sprint 1", "Implement MVP", LocalDate.now(), LocalDate.now().plusDays(14));

        mockMvc.perform(post("/api/projects/" + projectId + "/sprints")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())))
                .andExpect(jsonPath("$.name", is("Sprint 1")))
                .andExpect(jsonPath("$.goal", is("Implement MVP")))
                .andExpect(jsonPath("$.status", is("PLANNED")));
    }

    @Test
    public void testCreateSprintValidationFailure() throws Exception {
        SprintRequest request = new SprintRequest("", "Invalid empty name", null, null);

        mockMvc.perform(post("/api/projects/" + projectId + "/sprints")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    public void testCreateSprintNonExistentProjectReturns404() throws Exception {
        SprintRequest request = new SprintRequest("Sprint 404", "Goal", null, null);

        mockMvc.perform(post("/api/projects/999999/sprints")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    public void testOnlyOneActiveSprintAllowedReturns400() throws Exception {
        SprintRequest s1 = new SprintRequest("Sprint Active 1", "Goal 1", SprintStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusDays(14));
        mockMvc.perform(post("/api/projects/" + projectId + "/sprints")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(s1)))
                .andExpect(status().isCreated());

        SprintRequest s2 = new SprintRequest("Sprint Active 2", "Goal 2", SprintStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusDays(14));
        mockMvc.perform(post("/api/projects/" + projectId + "/sprints")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(s2)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", is("Project already has an active sprint")));
    }

    @Test
    public void testStartSprintSuccess() throws Exception {
        SprintRequest request = new SprintRequest("Sprint To Start", "Goal", LocalDate.now(), LocalDate.now().plusDays(14));
        String createRes = mockMvc.perform(post("/api/projects/" + projectId + "/sprints")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number sprintIdNum = com.jayway.jsonpath.JsonPath.read(createRes, "$.id");
        Long sprintId = sprintIdNum.longValue();

        mockMvc.perform(post("/api/sprints/" + sprintId + "/start"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("ACTIVE")));
    }

    @Test
    public void testCompleteSprintAutoMovesUnfinishedTasksToBacklog() throws Exception {
        SprintRequest sprintReq = new SprintRequest("Sprint With Tasks", "Sprint Goal", SprintStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusDays(14));
        String sprintRes = mockMvc.perform(post("/api/projects/" + projectId + "/sprints")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(sprintReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number sprintIdNum = com.jayway.jsonpath.JsonPath.read(sprintRes, "$.id");
        Long sprintId = sprintIdNum.longValue();

        TaskRequest todoTaskReq = new TaskRequest("Incomplete Task", "Not done", TaskStatus.IN_PROGRESS, null, null);
        String todoTaskRes = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(todoTaskReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long todoTaskId = ((Number) com.jayway.jsonpath.JsonPath.read(todoTaskRes, "$.id")).longValue();

        TaskRequest doneTaskReq = new TaskRequest("Complete Task", "Done", TaskStatus.DONE, null, null);
        String doneTaskRes = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(doneTaskReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long doneTaskId = ((Number) com.jayway.jsonpath.JsonPath.read(doneTaskRes, "$.id")).longValue();

        mockMvc.perform(post("/api/sprints/" + sprintId + "/tasks/" + todoTaskId)).andExpect(status().isOk());
        mockMvc.perform(post("/api/sprints/" + sprintId + "/tasks/" + doneTaskId)).andExpect(status().isOk());

        mockMvc.perform(post("/api/sprints/" + sprintId + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("COMPLETED")));

        mockMvc.perform(get("/api/tasks/" + todoTaskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", nullValue()));

        mockMvc.perform(get("/api/tasks/" + doneTaskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", is(sprintId.intValue())));
    }

    @Test
    public void testAssignAndRemoveTaskInSprintEndpoints() throws Exception {
        SprintRequest sprintReq = new SprintRequest("Sprint Manage Tasks", "Goal", LocalDate.now(), LocalDate.now().plusDays(14));
        String sprintRes = mockMvc.perform(post("/api/projects/" + projectId + "/sprints")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(sprintReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long sprintId = ((Number) com.jayway.jsonpath.JsonPath.read(sprintRes, "$.id")).longValue();

        TaskRequest taskReq = new TaskRequest("Assignable Task", "Desc", TaskStatus.TODO, null, null);
        String taskRes = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(taskReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long taskId = ((Number) com.jayway.jsonpath.JsonPath.read(taskRes, "$.id")).longValue();

        mockMvc.perform(post("/api/sprints/" + sprintId + "/tasks/" + taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", is(sprintId.intValue())));

        mockMvc.perform(get("/api/sprints/" + sprintId + "/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(taskId.intValue())));

        mockMvc.perform(delete("/api/sprints/" + sprintId + "/tasks/" + taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", nullValue()));

        mockMvc.perform(get("/api/sprints/" + sprintId + "/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    public void testAssignTaskDifferentProjectReturns400() throws Exception {
        ProjectRequest p2Req = new ProjectRequest("Second Project", "Other");
        String p2Res = mockMvc.perform(post("/api/projects")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(p2Req)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long p2Id = ((Number) com.jayway.jsonpath.JsonPath.read(p2Res, "$.id")).longValue();

        SprintRequest sprintReq = new SprintRequest("Sprint in P1", "Goal", LocalDate.now(), LocalDate.now().plusDays(14));
        String sprintRes = mockMvc.perform(post("/api/projects/" + projectId + "/sprints")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(sprintReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long sprintId = ((Number) com.jayway.jsonpath.JsonPath.read(sprintRes, "$.id")).longValue();

        TaskRequest taskReq = new TaskRequest("Task in P2", "Desc", TaskStatus.TODO, null, null);
        String taskRes = mockMvc.perform(post("/api/projects/" + p2Id + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(taskReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long taskIdInP2 = ((Number) com.jayway.jsonpath.JsonPath.read(taskRes, "$.id")).longValue();

        mockMvc.perform(post("/api/sprints/" + sprintId + "/tasks/" + taskIdInP2))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", is("Task and Sprint belong to different projects")));
    }

    @Test
    public void testDeleteSprintSuccess() throws Exception {
        SprintRequest sprintReq = new SprintRequest("Sprint To Delete", "Goal", LocalDate.now(), LocalDate.now().plusDays(14));
        String sprintRes = mockMvc.perform(post("/api/projects/" + projectId + "/sprints")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(sprintReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long sprintId = ((Number) com.jayway.jsonpath.JsonPath.read(sprintRes, "$.id")).longValue();

        mockMvc.perform(delete("/api/sprints/" + sprintId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/sprints/" + sprintId))
                .andExpect(status().isNotFound());
    }
}
