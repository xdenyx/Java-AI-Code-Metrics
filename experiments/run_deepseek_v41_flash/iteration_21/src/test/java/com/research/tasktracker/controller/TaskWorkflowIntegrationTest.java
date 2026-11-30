package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.StatusTransitionRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMembership;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectMembershipRepository;
import com.research.tasktracker.repository.ProjectRepository;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "workflow@example.com", roles = "MEMBER")
class TaskWorkflowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private ProjectMembershipRepository membershipRepository;

    private Project createProject(String name) {
        return projectRepository.save(new Project(name, name + " description"));
    }

    private Task createTask(Project project, String title, TaskStatus status) {
        Task task = new Task(project, title);
        task.setStatus(status);
        return taskRepository.save(task);
    }

    private StatusTransitionRequest transition(TaskStatus status, String comment) {
        StatusTransitionRequest request = new StatusTransitionRequest();
        request.setStatus(status);
        request.setResolutionComment(comment);
        return request;
    }

    @Test
    void validTransitionReturnsOk() throws Exception {
        Project project = createProject("WF-A");
        Task task = createTask(project, "T", TaskStatus.TODO);

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(transition(TaskStatus.IN_PROGRESS, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(task.getId()))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    void invalidTransitionReturnsBadRequest() throws Exception {
        Project project = createProject("WF-B");
        Task task = createTask(project, "T", TaskStatus.BACKLOG);

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(transition(TaskStatus.DONE, "done"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void todoToBlockedWithoutCommentReturnsBadRequest() throws Exception {
        Project project = createProject("WF-C");
        Task task = createTask(project, "T", TaskStatus.TODO);

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(transition(TaskStatus.BLOCKED, null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void todoToBlockedWithCommentSucceeds() throws Exception {
        Project project = createProject("WF-D");
        Task task = createTask(project, "T", TaskStatus.TODO);

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(transition(TaskStatus.BLOCKED, "awaiting approval"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BLOCKED"))
                .andExpect(jsonPath("$.resolutionComment").value("awaiting approval"));
    }

    @Test
    void inProgressToInReviewSucceeds() throws Exception {
        Project project = createProject("WF-E");
        Task task = createTask(project, "T", TaskStatus.IN_PROGRESS);

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(transition(TaskStatus.IN_REVIEW, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_REVIEW"));
    }

    @Test
    void inProgressToDoneWithoutCommentReturnsBadRequest() throws Exception {
        Project project = createProject("WF-F");
        Task task = createTask(project, "T", TaskStatus.IN_PROGRESS);

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(transition(TaskStatus.DONE, null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void inProgressToDoneWithCommentSucceeds() throws Exception {
        Project project = createProject("WF-G");
        Task task = createTask(project, "T", TaskStatus.IN_PROGRESS);

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(transition(TaskStatus.DONE, "all tests green"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.resolutionComment").value("all tests green"));
    }

    @Test
    void contributorCannotArchive() throws Exception {
        Project project = createProject("WF-H");
        ProjectMembership membership = new ProjectMembership();
        membership.setProject(project);
        membership.setUserEmail("workflow@example.com");
        membership.setRole(ProjectRole.CONTRIBUTOR);
        membershipRepository.save(membership);
        Task task = createTask(project, "T", TaskStatus.DONE);

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(transition(TaskStatus.ARCHIVED, null))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @WithMockUser(username = "admin-wf@example.com", roles = "ADMIN")
    void adminCanArchive() throws Exception {
        Project project = createProject("WF-I");
        Task task = createTask(project, "T", TaskStatus.DONE);

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(transition(TaskStatus.ARCHIVED, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
    }

    @Test
    void transitionUnknownTaskReturnsNotFound() throws Exception {
        mockMvc.perform(post("/api/tasks/999999/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(transition(TaskStatus.IN_PROGRESS, null))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void putUpdateFromInProgressToDoneWithoutCommentReturnsBadRequest() throws Exception {
        Project project = createProject("WF-J");
        Task task = createTask(project, "T", TaskStatus.IN_PROGRESS);
        TaskRequest request = new TaskRequest("T", "d", TaskStatus.DONE, null);

        mockMvc.perform(put("/api/tasks/" + task.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void putUpdateFromInProgressToDoneWithCommentSucceeds() throws Exception {
        Project project = createProject("WF-K");
        Task task = createTask(project, "T", TaskStatus.IN_PROGRESS);
        TaskRequest request = new TaskRequest("T", "d", TaskStatus.DONE, null);
        request.setResolutionComment("completed via PUT");

        mockMvc.perform(put("/api/tasks/" + task.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.resolutionComment").value("completed via PUT"));
    }

    @Test
    void fullLifecycleFlowIsSupported() throws Exception {
        Project project = createProject("WF-L");
        Task task = createTask(project, "T", TaskStatus.TODO);

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(transition(TaskStatus.IN_PROGRESS, null))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(transition(TaskStatus.IN_REVIEW, null))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(transition(TaskStatus.DONE, "reviewed"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));

        mockMvc.perform(get("/api/tasks/" + task.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.resolutionComment").value("reviewed"));
    }

    @Test
    @WithAnonymousUser
    void anonymousCannotTransition() throws Exception {
        mockMvc.perform(post("/api/tasks/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(transition(TaskStatus.IN_PROGRESS, null))))
                .andExpect(status().isUnauthorized());
    }
}
