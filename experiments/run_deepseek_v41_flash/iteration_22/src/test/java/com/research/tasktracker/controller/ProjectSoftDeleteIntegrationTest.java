package com.research.tasktracker.controller;

import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskComment;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskCommentRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProjectSoftDeleteIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskCommentRepository commentRepository;

    @Test
    void softDeleteHidesProject() throws Exception {
        Project project = projectRepository.save(new Project("Alpha", "d"));
        mockMvc.perform(delete("/api/projects/" + project.getId())
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/projects/" + project.getId())
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNotFound());
    }

    @Test
    void softDeleteCascadesToTasksAndComments() throws Exception {
        Project project = projectRepository.save(new Project("Beta", "d"));
        Task task = new Task(project, "T");
        task.setStatus(TaskStatus.TODO);
        Task savedTask = taskRepository.save(task);
        TaskComment comment = new TaskComment(savedTask, "a@example.com", "hi");
        TaskComment savedComment = commentRepository.save(comment);

        mockMvc.perform(delete("/api/projects/" + project.getId())
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/" + savedTask.getId())
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/comments/" + savedComment.getId())
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNotFound());
    }

    @Test
    void restoreBringsProjectBack() throws Exception {
        Project project = projectRepository.save(new Project("Gamma", "d"));
        mockMvc.perform(delete("/api/projects/" + project.getId())
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/projects/" + project.getId() + "/restore")
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(project.getId()));

        mockMvc.perform(get("/api/projects/" + project.getId())
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void nonAdminCannotRestore() throws Exception {
        Project project = projectRepository.save(new Project("Delta", "d"));
        mockMvc.perform(delete("/api/projects/" + project.getId())
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/projects/" + project.getId() + "/restore")
                        .with(user("member@example.com").roles("MEMBER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void restoreUnknownProjectReturns404() throws Exception {
        mockMvc.perform(post("/api/projects/999999/restore")
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNotFound());
    }

    @Test
    void listExcludesDeletedByDefault() throws Exception {
        Project keep = projectRepository.save(new Project("Keep", "d"));
        Project gone = projectRepository.save(new Project("Gone", "d"));
        mockMvc.perform(delete("/api/projects/" + gone.getId())
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/projects")
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(keep.getId()));
    }

    @Test
    void listWithIncludeDeletedShowsAll() throws Exception {
        projectRepository.save(new Project("Keep", "d"));
        Project gone = projectRepository.save(new Project("Gone", "d"));
        mockMvc.perform(delete("/api/projects/" + gone.getId())
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/projects").param("includeDeleted", "true")
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void memberCannotListWithIncludeDeleted() throws Exception {
        mockMvc.perform(get("/api/projects").param("includeDeleted", "true")
                        .with(user("member@example.com").roles("MEMBER")))
                .andExpect(status().isForbidden());
    }
}
