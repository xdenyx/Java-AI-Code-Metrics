package com.research.tasktracker;

import com.research.tasktracker.dto.AuditLogResponse;
import com.research.tasktracker.dto.PageResponse;
import com.research.tasktracker.model.AuditLog;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.service.AuditService;
import com.research.tasktracker.service.InvalidRequestException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "auditor", roles = "ADMIN")
class AuditLogTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private AuditService auditService;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void cleanUp() {
        auditLogRepository.deleteAll();
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();
        auditLogRepository.deleteAll();
    }

    private List<AuditLog> find(String type, String action) {
        List<AuditLog> out = new ArrayList<>();
        for (AuditLog log : auditLogRepository.findAll()) {
            if (log.getEntityType().equals(type) && log.getAction().equals(action)) {
                out.add(log);
            }
        }
        return out;
    }

    private long createProject() throws Exception {
        String res = mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Audited\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("id").asLong();
    }

    private long createTask(long projectId) throws Exception {
        String res = mockMvc.perform(post("/api/projects/" + projectId + "/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"T1\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("id").asLong();
    }

    @Test
    void projectCreateIsAudited() throws Exception {
        long id = createProject();
        List<AuditLog> logs = find("Project", "CREATE");
        assertEquals(1, logs.size());
        assertEquals(id, logs.get(0).getEntityId().longValue());
        assertEquals("auditor", logs.get(0).getPrincipal());
        assertNotNull(logs.get(0).getTimestamp());
    }

    @Test
    void projectUpdateAndDeleteAreAudited() throws Exception {
        long id = createProject();
        mockMvc.perform(put("/api/projects/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Renamed\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/projects/" + id)).andExpect(status().isNoContent());
        assertEquals(1, find("Project", "UPDATE").size());
        assertEquals(1, find("Project", "DELETE").size());
        assertEquals(id, find("Project", "DELETE").get(0).getEntityId().longValue());
    }

    @Test
    void taskLifecycleIsAudited() throws Exception {
        long pid = createProject();
        long tid = createTask(pid);
        mockMvc.perform(put("/api/tasks/" + tid)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"T1\",\"status\":\"DONE\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/tasks/" + tid + "/assignee")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@b.com\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/tasks/" + tid)).andExpect(status().isNoContent());
        assertEquals(1, find("Task", "CREATE").size());
        assertEquals(1, find("Task", "UPDATE").size());
        assertEquals(1, find("Task", "ASSIGN").size());
        assertEquals(1, find("Task", "DELETE").size());
        assertEquals("auditor", find("Task", "ASSIGN").get(0).getPrincipal());
    }

    @Test
    void readsDoNotCreateAuditRecords() throws Exception {
        long pid = createProject();
        long before = auditLogRepository.count();
        mockMvc.perform(get("/api/projects")).andExpect(status().isOk());
        mockMvc.perform(get("/api/projects/" + pid)).andExpect(status().isOk());
        assertEquals(before, auditLogRepository.count());
    }

    @Test
    void failedOperationsDoNotCreateAuditRecords() throws Exception {
        mockMvc.perform(put("/api/projects/99999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(delete("/api/tasks/99999")).andExpect(status().isNotFound());
        assertEquals(0, auditLogRepository.count());
    }

    @Test
    void registrationAndRoleChangeAreAudited() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dana\",\"password\":\"password123\"}"))
                .andExpect(status().isCreated());
        List<AuditLog> created = find("User", "CREATE");
        assertEquals(1, created.size());
        assertEquals("dana", created.get(0).getPrincipal());

        mockMvc.perform(put("/api/admin/users/dana/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk());
        List<AuditLog> changed = find("User", "ROLE_CHANGE");
        assertEquals(1, changed.size());
        assertEquals("auditor", changed.get(0).getPrincipal());
    }

    @Test
    @WithAnonymousUser
    void recordWithoutAuthenticationUsesAnonymous() {
        auditService.record("Thing", 1L, "CREATE", "x");
        assertEquals("anonymous", find("Thing", "CREATE").get(0).getPrincipal());
    }

    @Test
    void searchServiceRejectsBadPaging() {
        assertThrows(InvalidRequestException.class,
                () -> auditService.search(null, null, null, null, -1, 10));
        assertThrows(InvalidRequestException.class,
                () -> auditService.search(null, null, null, null, 0, 0));
        assertThrows(InvalidRequestException.class,
                () -> auditService.search(null, null, null, null, 0, 101));
    }

    @Test
    void searchServiceFiltersAndOrdersNewestFirst() {
        auditService.recordAs("u1", "Project", 1L, "CREATE", null);
        auditService.recordAs("u2", "Task", 2L, "DELETE", null);
        auditService.recordAs("u1", "Task", 3L, "CREATE", null);
        PageResponse<AuditLogResponse> all = auditService.search(null, null, null, null, 0, 10);
        assertEquals(3, all.getTotalElements());
        assertEquals(3L, all.getContent().get(0).getEntityId().longValue());
        assertEquals(2, auditService.search(null, null, "u1", null, 0, 10).getTotalElements());
        assertEquals(1, auditService.search("Task", null, "u1", null, 0, 10).getTotalElements());
        assertEquals(1, auditService.search(null, 2L, null, null, 0, 10).getTotalElements());
        assertEquals(1, auditService.search(null, null, null, "DELETE", 0, 10).getTotalElements());
    }

    @Test
    void adminEndpointListsAndFilters() throws Exception {
        long pid = createProject();
        createTask(pid);
        mockMvc.perform(get("/api/admin/audit-logs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].principal").value("auditor"))
                .andExpect(jsonPath("$.content[0].timestamp").isNotEmpty());
        mockMvc.perform(get("/api/admin/audit-logs").param("entityType", "Task"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].action").value("CREATE"));
        mockMvc.perform(get("/api/admin/audit-logs").param("principal", "nobody"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    void endpointRejectsInvalidParams() throws Exception {
        mockMvc.perform(get("/api/admin/audit-logs").param("size", "0"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/admin/audit-logs").param("page", "-1"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/admin/audit-logs").param("entityId", "abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "m", roles = "MEMBER")
    void memberCannotReadAuditLogs() throws Exception {
        mockMvc.perform(get("/api/admin/audit-logs"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithAnonymousUser
    void anonymousCannotReadAuditLogs() throws Exception {
        mockMvc.perform(get("/api/admin/audit-logs"))
                .andExpect(status().isUnauthorized());
    }
}
