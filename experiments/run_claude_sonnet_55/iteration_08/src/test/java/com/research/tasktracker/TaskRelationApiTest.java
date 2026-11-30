package com.research.tasktracker;

import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskDependencyRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "member", roles = "MEMBER")
class TaskRelationApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskDependencyRepository dependencyRepository;

    private Project project;
    private Project otherProject;
    private Task a;
    private Task b;
    private Task c;

    @BeforeEach
    void setUp() {
        dependencyRepository.deleteAll();
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        project = saveProject("P1");
        otherProject = saveProject("P2");
        a = saveTask(project, "A");
        b = saveTask(project, "B");
        c = saveTask(project, "C");
    }

    private Project saveProject(String name) {
        Project p = new Project();
        p.setName(name);
        return projectRepository.save(p);
    }

    private Task saveTask(Project p, String title) {
        Task t = new Task();
        t.setProject(p);
        t.setTitle(title);
        t.setStatus(TaskStatus.TODO);
        return taskRepository.save(t);
    }

    private void block(Task task, Task blocker) throws Exception {
        mockMvc.perform(post("/api/tasks/" + task.getId() + "/blockers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockerId\":" + blocker.getId() + "}"))
                .andExpect(status().isOk());
    }

    private org.springframework.test.web.servlet.ResultActions setStatus(Task t, String st) throws Exception {
        return mockMvc.perform(put("/api/tasks/" + t.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"X\",\"status\":\"" + st + "\"}"));
    }

    @Test
    void createSubtaskAndList() throws Exception {
        mockMvc.perform(post("/api/tasks/" + a.getId() + "/subtasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Sub\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.parentId").value(a.getId()))
                .andExpect(jsonPath("$.projectId").value(project.getId()));
        mockMvc.perform(get("/api/tasks/" + a.getId() + "/subtasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Sub"));
    }

    @Test
    void subtaskErrors() throws Exception {
        mockMvc.perform(post("/api/tasks/99999/subtasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Sub\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/tasks/" + a.getId() + "/subtasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/tasks/99999/subtasks")).andExpect(status().isNotFound());
    }

    @Test
    void setAndClearParent() throws Exception {
        mockMvc.perform(put("/api/tasks/" + b.getId() + "/parent")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":" + a.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parentId").value(a.getId()));
        mockMvc.perform(put("/api/tasks/" + b.getId() + "/parent")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parentId").doesNotExist());
    }

    @Test
    void parentCyclesAndCrossProjectRejected() throws Exception {
        b.setParentId(a.getId());
        taskRepository.save(b);
        mockMvc.perform(put("/api/tasks/" + a.getId() + "/parent")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":" + b.getId() + "}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/tasks/" + a.getId() + "/parent")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":" + a.getId() + "}"))
                .andExpect(status().isBadRequest());
        Task foreign = saveTask(otherProject, "F");
        mockMvc.perform(put("/api/tasks/" + c.getId() + "/parent")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":" + foreign.getId() + "}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/tasks/" + c.getId() + "/parent")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":99999}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void addAndListBlockers() throws Exception {
        mockMvc.perform(post("/api/tasks/" + a.getId() + "/blockers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockerId\":" + b.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.blockedByIds[0]").value(b.getId()));
        mockMvc.perform(get("/api/tasks/" + a.getId() + "/blockers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(b.getId()));
    }

    @Test
    void blockerValidation() throws Exception {
        mockMvc.perform(post("/api/tasks/" + a.getId() + "/blockers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockerId\":" + a.getId() + "}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/tasks/" + a.getId() + "/blockers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/tasks/" + a.getId() + "/blockers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockerId\":99999}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/tasks/99999/blockers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockerId\":" + b.getId() + "}"))
                .andExpect(status().isNotFound());
        Task foreign = saveTask(otherProject, "F");
        mockMvc.perform(post("/api/tasks/" + a.getId() + "/blockers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockerId\":" + foreign.getId() + "}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void duplicateBlockerIs409() throws Exception {
        block(a, b);
        mockMvc.perform(post("/api/tasks/" + a.getId() + "/blockers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockerId\":" + b.getId() + "}"))
                .andExpect(status().isConflict());
    }

    @Test
    void circularBlockersRejected() throws Exception {
        block(a, b);
        block(b, c);
        mockMvc.perform(post("/api/tasks/" + b.getId() + "/blockers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockerId\":" + a.getId() + "}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/tasks/" + c.getId() + "/blockers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockerId\":" + a.getId() + "}"))
                .andExpect(status().isBadRequest());
        assertEquals(2, dependencyRepository.count());
    }

    @Test
    void blockedTaskCannotBeDoneUntilBlockerDone() throws Exception {
        block(a, b);
        setStatus(a, "DONE").andExpect(status().isBadRequest());
        setStatus(a, "IN_PROGRESS").andExpect(status().isOk());
        setStatus(b, "DONE").andExpect(status().isOk());
        setStatus(a, "DONE").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));
    }

    @Test
    void removingBlockerAllowsCompletion() throws Exception {
        block(a, b);
        mockMvc.perform(delete("/api/tasks/" + a.getId() + "/blockers/" + b.getId()))
                .andExpect(status().isNoContent());
        setStatus(a, "DONE").andExpect(status().isOk());
    }

    @Test
    void removingMissingBlockerIs404() throws Exception {
        mockMvc.perform(delete("/api/tasks/" + a.getId() + "/blockers/" + b.getId()))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/tasks/99999/blockers/" + b.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletingBlockerTaskClearsDependency() throws Exception {
        block(a, b);
        mockMvc.perform(delete("/api/tasks/" + b.getId())).andExpect(status().isNoContent());
        assertEquals(0, dependencyRepository.count());
        setStatus(a, "DONE").andExpect(status().isOk());
    }

    @Test
    void deletingParentDetachesSubtasks() throws Exception {
        b.setParentId(a.getId());
        taskRepository.save(b);
        mockMvc.perform(delete("/api/tasks/" + a.getId())).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/tasks/" + b.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parentId").doesNotExist());
    }

    @Test
    @WithAnonymousUser
    void anonymousIs401() throws Exception {
        mockMvc.perform(get("/api/tasks/" + a.getId() + "/blockers"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/tasks/" + a.getId() + "/subtasks"))
                .andExpect(status().isUnauthorized());
    }
}
