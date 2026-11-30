package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.TaskBlockerRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.TaskPriority;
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

import static org.hamcrest.Matchers.containsString;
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
public class SubtaskAndDependencyControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private Long projectId;
    private Long parentTaskId;

    @BeforeEach
    public void setup() throws Exception {
        ProjectRequest projectRequest = new ProjectRequest("Controller Dep Project", "For testing endpoints");
        String projectRes = mockMvc.perform(post("/api/projects")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number projIdNum = com.jayway.jsonpath.JsonPath.read(projectRes, "$.id");
        this.projectId = projIdNum.longValue();

        TaskRequest parentReq = new TaskRequest("Main Story Task", "Main story description", TaskStatus.TODO, TaskPriority.HIGH, LocalDate.now().plusDays(5), null);
        String parentRes = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(parentReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number parentIdNum = com.jayway.jsonpath.JsonPath.read(parentRes, "$.id");
        this.parentTaskId = parentIdNum.longValue();
    }

    @Test
    public void testCreateSubtaskEndpoint() throws Exception {
        TaskRequest subtaskReq = new TaskRequest("Subtask 1", "Implement backend schema", TaskStatus.TODO, TaskPriority.MEDIUM, LocalDate.now().plusDays(3), "dev1@example.com");

        mockMvc.perform(post("/api/tasks/" + parentTaskId + "/subtasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(subtaskReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.title", is("Subtask 1")))
                .andExpect(jsonPath("$.parentTaskId", is(parentTaskId.intValue())))
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())));

        mockMvc.perform(get("/api/tasks/" + parentTaskId + "/subtasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title", is("Subtask 1")));
    }

    @Test
    public void testCreateSubtaskOnNonExistentParentReturns404() throws Exception {
        TaskRequest subtaskReq = new TaskRequest("Subtask 404", "Desc", TaskStatus.TODO, null, null);

        mockMvc.perform(post("/api/tasks/999999/subtasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(subtaskReq)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    public void testAddAndGetBlockerEndpoints() throws Exception {
        TaskRequest blockerReq = new TaskRequest("Prerequisite Task", "Must finish first", TaskStatus.TODO, TaskPriority.URGENT, LocalDate.now().plusDays(1), null);
        String blockerRes = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(blockerReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number blockerIdNum = com.jayway.jsonpath.JsonPath.read(blockerRes, "$.id");
        Long blockerTaskId = blockerIdNum.longValue();

        mockMvc.perform(post("/api/tasks/" + parentTaskId + "/blockers/" + blockerTaskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.blockerTaskIds", hasItem(blockerTaskId.intValue())));

        mockMvc.perform(get("/api/tasks/" + parentTaskId + "/blockers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(blockerTaskId.intValue())))
                .andExpect(jsonPath("$[0].title", is("Prerequisite Task")));
    }

    @Test
    public void testAddBlockerWithRequestBody() throws Exception {
        TaskRequest blockerReq = new TaskRequest("Body Blocker", "Desc", TaskStatus.TODO, null, null);
        String blockerRes = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(blockerReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number blockerIdNum = com.jayway.jsonpath.JsonPath.read(blockerRes, "$.id");
        Long blockerTaskId = blockerIdNum.longValue();

        TaskBlockerRequest body = new TaskBlockerRequest(blockerTaskId);
        mockMvc.perform(post("/api/tasks/" + parentTaskId + "/blockers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.blockerTaskIds", hasItem(blockerTaskId.intValue())));
    }

    @Test
    public void testRemoveBlockerEndpoint() throws Exception {
        TaskRequest blockerReq = new TaskRequest("To Be Unblocked", "Desc", TaskStatus.TODO, null, null);
        String blockerRes = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(blockerReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number blockerIdNum = com.jayway.jsonpath.JsonPath.read(blockerRes, "$.id");
        Long blockerTaskId = blockerIdNum.longValue();

        mockMvc.perform(post("/api/tasks/" + parentTaskId + "/blockers/" + blockerTaskId))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/tasks/" + parentTaskId + "/blockers/" + blockerTaskId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/" + parentTaskId + "/blockers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    public void testCompletingTaskWithUnfinishedBlockerReturns400() throws Exception {
        TaskRequest blockerReq = new TaskRequest("Unfinished Blocker", "Desc", TaskStatus.TODO, null, null);
        String blockerRes = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(blockerReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number blockerIdNum = com.jayway.jsonpath.JsonPath.read(blockerRes, "$.id");
        Long blockerTaskId = blockerIdNum.longValue();

        mockMvc.perform(post("/api/tasks/" + parentTaskId + "/blockers/" + blockerTaskId))
                .andExpect(status().isOk());

        TaskRequest completeAttempt = new TaskRequest("Main Story Task", "Desc", TaskStatus.DONE, null, null);
        mockMvc.perform(put("/api/tasks/" + parentTaskId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(completeAttempt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", containsString("Cannot complete task because blocker task")));
    }

    @Test
    public void testCompletingTaskWhenBlockerIsDoneReturns200() throws Exception {
        TaskRequest blockerReq = new TaskRequest("Blocker To Finish", "Desc", TaskStatus.TODO, null, null);
        String blockerRes = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(blockerReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number blockerIdNum = com.jayway.jsonpath.JsonPath.read(blockerRes, "$.id");
        Long blockerTaskId = blockerIdNum.longValue();

        mockMvc.perform(post("/api/tasks/" + parentTaskId + "/blockers/" + blockerTaskId))
                .andExpect(status().isOk());

        TaskRequest finishBlocker = new TaskRequest("Blocker To Finish", "Desc", TaskStatus.DONE, null, null);
        mockMvc.perform(put("/api/tasks/" + blockerTaskId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(finishBlocker)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("DONE")));

        TaskRequest finishParent = new TaskRequest("Main Story Task", "Desc", TaskStatus.DONE, null, null);
        mockMvc.perform(put("/api/tasks/" + parentTaskId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(finishParent)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("DONE")));
    }

    @Test
    public void testSelfBlockerReturns400() throws Exception {
        mockMvc.perform(post("/api/tasks/" + parentTaskId + "/blockers/" + parentTaskId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", is("Task cannot block itself")));
    }

    @Test
    public void testCircularBlockerDependencyReturns400() throws Exception {
        TaskRequest otherTaskReq = new TaskRequest("Other Task", "Desc", TaskStatus.TODO, null, null);
        String otherRes = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(otherTaskReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number otherIdNum = com.jayway.jsonpath.JsonPath.read(otherRes, "$.id");
        Long otherTaskId = otherIdNum.longValue();

        mockMvc.perform(post("/api/tasks/" + parentTaskId + "/blockers/" + otherTaskId))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/tasks/" + otherTaskId + "/blockers/" + parentTaskId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", containsString("Circular blocker dependency detected")));
    }
}
