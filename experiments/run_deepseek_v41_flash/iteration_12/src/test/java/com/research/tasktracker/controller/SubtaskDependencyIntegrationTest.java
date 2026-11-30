package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "dev@example.com", roles = "MEMBER")
class SubtaskDependencyIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    private Project createProject(String name) {
        return projectRepository.save(new Project(name, name + " description"));
    }

    private Task createTask(Project project, String title, TaskStatus status) {
        Task task = new Task(project, title);
        task.setStatus(status);
        return taskRepository.save(task);
    }

    @Test
    void createSubtaskReturnsCreatedWithParentId() throws Exception {
        Project project = createProject("Subtask Project");
        Task parent = createTask(project, "Parent", TaskStatus.TODO);

        TaskRequest request = new TaskRequest("Child", "child description", TaskStatus.TODO, null);

        mockMvc.perform(post("/api/tasks/" + parent.getId() + "/subtasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Child"))
                .andExpect(jsonPath("$.parentTaskId").value(parent.getId()))
                .andExpect(jsonPath("$.projectId").value(project.getId()));
    }

    @Test
    void createSubtaskForUnknownParentReturnsNotFound() throws Exception {
        TaskRequest request = new TaskRequest("Ghost", null, TaskStatus.TODO, null);

        mockMvc.perform(post("/api/tasks/999999/subtasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void listSubtasksReturnsChildren() throws Exception {
        Project project = createProject("Listing Subtasks");
        Task parent = createTask(project, "Parent", TaskStatus.TODO);

        mockMvc.perform(post("/api/tasks/" + parent.getId() + "/subtasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TaskRequest("Child A", null, TaskStatus.TODO, null))))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/tasks/" + parent.getId() + "/subtasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TaskRequest("Child B", null, TaskStatus.TODO, null))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/tasks/" + parent.getId() + "/subtasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void listSubtasksForUnknownParentReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/tasks/999999/subtasks"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void addBlockerReturnsBlockerIds() throws Exception {
        Project project = createProject("Blocker Project");
        Task target = createTask(project, "Target", TaskStatus.TODO);
        Task blocker = createTask(project, "Blocker", TaskStatus.TODO);

        mockMvc.perform(post("/api/tasks/" + target.getId() + "/blockers/" + blocker.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(target.getId()))
                .andExpect(jsonPath("$.blockerIds[0]").value(blocker.getId()));

        mockMvc.perform(get("/api/tasks/" + target.getId() + "/blockers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(blocker.getId()));
    }

    @Test
    void addSelfBlockerReturnsBadRequest() throws Exception {
        Project project = createProject("Self Project");
        Task task = createTask(project, "Self", TaskStatus.TODO);

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/blockers/" + task.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void addUnknownBlockerReturnsNotFound() throws Exception {
        Project project = createProject("Missing Blocker Project");
        Task task = createTask(project, "Target", TaskStatus.TODO);

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/blockers/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void addBlockerRejectsDirectCycle() throws Exception {
        Project project = createProject("Cycle Project");
        Task a = createTask(project, "A", TaskStatus.TODO);
        Task b = createTask(project, "B", TaskStatus.TODO);

        mockMvc.perform(post("/api/tasks/" + a.getId() + "/blockers/" + b.getId()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/tasks/" + b.getId() + "/blockers/" + a.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void addBlockerRejectsTransitiveCycle() throws Exception {
        Project project = createProject("Transitive Cycle Project");
        Task a = createTask(project, "A", TaskStatus.TODO);
        Task b = createTask(project, "B", TaskStatus.TODO);
        Task c = createTask(project, "C", TaskStatus.TODO);

        mockMvc.perform(post("/api/tasks/" + a.getId() + "/blockers/" + b.getId()))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/tasks/" + b.getId() + "/blockers/" + c.getId()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/tasks/" + c.getId() + "/blockers/" + a.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void updatingToDoneWithOpenBlockerReturnsBadRequest() throws Exception {
        Project project = createProject("Done Rule Project");
        Task target = createTask(project, "Target", TaskStatus.TODO);
        Task blocker = createTask(project, "Blocker", TaskStatus.TODO);

        mockMvc.perform(post("/api/tasks/" + target.getId() + "/blockers/" + blocker.getId()))
                .andExpect(status().isOk());

        TaskRequest request = new TaskRequest("Target", "desc", TaskStatus.DONE, null);

        mockMvc.perform(put("/api/tasks/" + target.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void updatingToDoneAfterBlockerDoneSucceeds() throws Exception {
        Project project = createProject("Done Success Project");
        Task target = createTask(project, "Target", TaskStatus.TODO);
        Task blocker = createTask(project, "Blocker", TaskStatus.DONE);

        mockMvc.perform(post("/api/tasks/" + target.getId() + "/blockers/" + blocker.getId()))
                .andExpect(status().isOk());

        TaskRequest request = new TaskRequest("Target", "desc", TaskStatus.DONE, null);

        mockMvc.perform(put("/api/tasks/" + target.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.blockerIds[0]").value(blocker.getId()));
    }

    @Test
    void removeBlockerReturnsNoContent() throws Exception {
        Project project = createProject("Remove Blocker Project");
        Task target = createTask(project, "Target", TaskStatus.TODO);
        Task blocker = createTask(project, "Blocker", TaskStatus.TODO);

        mockMvc.perform(post("/api/tasks/" + target.getId() + "/blockers/" + blocker.getId()))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/tasks/" + target.getId() + "/blockers/" + blocker.getId()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/" + target.getId() + "/blockers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void removeMissingBlockerReturnsNotFound() throws Exception {
        Project project = createProject("Remove Missing Project");
        Task target = createTask(project, "Target", TaskStatus.TODO);
        Task blocker = createTask(project, "Blocker", TaskStatus.TODO);

        mockMvc.perform(delete("/api/tasks/" + target.getId() + "/blockers/" + blocker.getId()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @WithAnonymousUser
    void anonymousCannotListSubtasks() throws Exception {
        mockMvc.perform(get("/api/tasks/1/subtasks"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithAnonymousUser
    void anonymousCannotAddBlocker() throws Exception {
        mockMvc.perform(post("/api/tasks/1/blockers/2"))
                .andExpect(status().isUnauthorized());
    }
}
