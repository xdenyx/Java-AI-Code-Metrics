package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.SlaPolicyRequest;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMembership;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.SlaBreach;
import com.research.tasktracker.model.SlaBreachType;
import com.research.tasktracker.model.SlaPolicy;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectMembershipRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SlaBreachRepository;
import com.research.tasktracker.repository.SlaPolicyRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "owner@example.com", roles = "MEMBER")
class SlaControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMembershipRepository membershipRepository;

    @Autowired
    private SlaPolicyRepository slaPolicyRepository;

    @Autowired
    private SlaBreachRepository slaBreachRepository;

    @Autowired
    private TaskRepository taskRepository;

    private Project createProjectOwnedBy(String ownerEmail) {
        Project project = projectRepository.save(new Project("SLA Project", "desc"));
        ProjectMembership membership = new ProjectMembership();
        membership.setProject(project);
        membership.setUserEmail(ownerEmail);
        membership.setRole(ProjectRole.OWNER);
        membershipRepository.save(membership);
        return project;
    }

    private SlaPolicy createPolicy(Project project, TaskPriority priority, int start, int resolve) {
        SlaPolicy policy = new SlaPolicy();
        policy.setProject(project);
        policy.setPriority(priority);
        policy.setStartWithinHours(start);
        policy.setResolveWithinHours(resolve);
        policy.setCreatedAt(LocalDateTime.now());
        return slaPolicyRepository.save(policy);
    }

    @Test
    void createPolicyReturnsCreated() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        SlaPolicyRequest request = new SlaPolicyRequest(TaskPriority.URGENT, 2, 24);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/sla-policies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.projectId").value(project.getId()))
                .andExpect(jsonPath("$.priority").value("URGENT"))
                .andExpect(jsonPath("$.startWithinHours").value(2))
                .andExpect(jsonPath("$.resolveWithinHours").value(24));
    }

    @Test
    void createDuplicatePriorityPolicyReturnsBadRequest() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        createPolicy(project, TaskPriority.URGENT, 2, 24);

        SlaPolicyRequest request = new SlaPolicyRequest(TaskPriority.URGENT, 1, 12);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/sla-policies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void createPolicyWithZeroHoursReturnsBadRequest() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        SlaPolicyRequest request = new SlaPolicyRequest(TaskPriority.HIGH, 0, 24);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/sla-policies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void createPolicyWithResolveSmallerThanStartReturnsBadRequest() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        SlaPolicyRequest request = new SlaPolicyRequest(TaskPriority.MEDIUM, 10, 5);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/sla-policies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void createPolicyForUnknownProjectReturnsNotFound() throws Exception {
        SlaPolicyRequest request = new SlaPolicyRequest(TaskPriority.HIGH, 2, 24);

        mockMvc.perform(post("/api/projects/999999/sla-policies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void listPoliciesReturnsAll() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        createPolicy(project, TaskPriority.URGENT, 2, 24);
        createPolicy(project, TaskPriority.HIGH, 4, 48);

        mockMvc.perform(get("/api/projects/" + project.getId() + "/sla-policies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void getPolicyByIdReturnsPolicy() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        SlaPolicy policy = createPolicy(project, TaskPriority.HIGH, 2, 24);

        mockMvc.perform(get("/api/sla-policies/" + policy.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(policy.getId()))
                .andExpect(jsonPath("$.priority").value("HIGH"));
    }

    @Test
    void getUnknownPolicyReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/sla-policies/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void updatePolicyChangesWindows() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        SlaPolicy policy = createPolicy(project, TaskPriority.MEDIUM, 2, 24);

        SlaPolicyRequest request = new SlaPolicyRequest(TaskPriority.MEDIUM, 6, 48);

        mockMvc.perform(put("/api/sla-policies/" + policy.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startWithinHours").value(6))
                .andExpect(jsonPath("$.resolveWithinHours").value(48));
    }

    @Test
    void deletePolicyReturnsNoContent() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        SlaPolicy policy = createPolicy(project, TaskPriority.LOW, 2, 24);

        mockMvc.perform(delete("/api/sla-policies/" + policy.getId()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/sla-policies/" + policy.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    void nonManagerCannotCreatePolicy() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        ProjectMembership contributor = new ProjectMembership();
        contributor.setProject(project);
        contributor.setUserEmail("contrib@example.com");
        contributor.setRole(ProjectRole.CONTRIBUTOR);
        membershipRepository.save(contributor);

        SlaPolicyRequest request = new SlaPolicyRequest(TaskPriority.HIGH, 2, 24);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/sla-policies")
                        .with(user("contrib@example.com").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @WithAnonymousUser
    void anonymousCannotListPolicies() throws Exception {
        mockMvc.perform(get("/api/projects/1/sla-policies"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void scanDetectsStartBreachAndReassignsToOwner() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        createPolicy(project, TaskPriority.HIGH, 2, 24);

        Task task = new Task(project, "Late task");
        task.setStatus(TaskStatus.TODO);
        task.setPriority(TaskPriority.HIGH);
        task.setCreatedAt(LocalDateTime.now().minusHours(5));
        Task saved = taskRepository.saveAndFlush(task);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/sla-scan"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(project.getId()))
                .andExpect(jsonPath("$.breachesDetected").value(1))
                .andExpect(jsonPath("$.breaches[0].breachType").value("START"))
                .andExpect(jsonPath("$.breaches[0].previousPriority").value("HIGH"))
                .andExpect(jsonPath("$.breaches[0].escalatedPriority").value("URGENT"))
                .andExpect(jsonPath("$.breaches[0].reassignedTo").value("owner@example.com"));

        Task reloaded = taskRepository.findById(saved.getId()).orElseThrow();
        assertEquals(TaskPriority.URGENT, reloaded.getPriority());
        assertEquals("owner@example.com", reloaded.getAssigneeEmail());
    }

    @Test
    void scanWithNoBreachesReturnsZero() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        createPolicy(project, TaskPriority.HIGH, 2, 24);

        Task task = new Task(project, "On track");
        task.setStatus(TaskStatus.TODO);
        task.setPriority(TaskPriority.HIGH);
        task.setCreatedAt(LocalDateTime.now().minusMinutes(30));
        taskRepository.saveAndFlush(task);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/sla-scan"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.breachesDetected").value(0));
    }

    @Test
    void scanDetectsResolveBreachForInProgressTask() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        createPolicy(project, TaskPriority.MEDIUM, 2, 24);

        Task task = new Task(project, "Stuck task");
        task.setStatus(TaskStatus.IN_PROGRESS);
        task.setPriority(TaskPriority.MEDIUM);
        task.setCreatedAt(LocalDateTime.now().minusHours(30));
        Task saved = taskRepository.saveAndFlush(task);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/sla-scan"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.breachesDetected").value(1))
                .andExpect(jsonPath("$.breaches[0].breachType").value("RESOLVE"));

        Task reloaded = taskRepository.findById(saved.getId()).orElseThrow();
        assertEquals(TaskPriority.HIGH, reloaded.getPriority());
        assertEquals("owner@example.com", reloaded.getAssigneeEmail());
    }

    @Test
    void scanPersistsBreachRecord() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        createPolicy(project, TaskPriority.HIGH, 2, 24);

        Task task = new Task(project, "Task");
        task.setStatus(TaskStatus.TODO);
        task.setPriority(TaskPriority.HIGH);
        task.setCreatedAt(LocalDateTime.now().minusHours(5));
        taskRepository.saveAndFlush(task);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/sla-scan"))
                .andExpect(status().isOk());

        List<SlaBreach> breaches = slaBreachRepository.findByProjectIdOrderByIdDesc(project.getId());
        assertEquals(1, breaches.size());
        assertEquals(SlaBreachType.START, breaches.get(0).getBreachType());
        assertEquals("owner@example.com", breaches.get(0).getReassignedTo());
    }

    @Test
    void listBreachesReturnsDetectedBreaches() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        createPolicy(project, TaskPriority.HIGH, 2, 24);

        Task task = new Task(project, "Task");
        task.setStatus(TaskStatus.TODO);
        task.setPriority(TaskPriority.HIGH);
        task.setCreatedAt(LocalDateTime.now().minusHours(5));
        taskRepository.saveAndFlush(task);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/sla-scan"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/projects/" + project.getId() + "/sla-breaches"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].breachType").value("START"));
    }

    @Test
    void scanSkipsDuplicateDetectionOnSecondRun() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        createPolicy(project, TaskPriority.HIGH, 2, 24);

        Task task = new Task(project, "Task");
        task.setStatus(TaskStatus.TODO);
        task.setPriority(TaskPriority.HIGH);
        task.setCreatedAt(LocalDateTime.now().minusHours(5));
        taskRepository.saveAndFlush(task);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/sla-scan"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/projects/" + project.getId() + "/sla-scan"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.breachesDetected").value(0));

        assertEquals(1, slaBreachRepository.findByProjectIdOrderByIdDesc(project.getId()).size());
    }

    @Test
    void nonManagerCannotScan() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        ProjectMembership contributor = new ProjectMembership();
        contributor.setProject(project);
        contributor.setUserEmail("contrib@example.com");
        contributor.setRole(ProjectRole.CONTRIBUTOR);
        membershipRepository.save(contributor);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/sla-scan")
                        .with(user("contrib@example.com").roles("MEMBER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void scanForUnknownProjectReturnsNotFound() throws Exception {
        mockMvc.perform(post("/api/projects/999999/sla-scan"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
