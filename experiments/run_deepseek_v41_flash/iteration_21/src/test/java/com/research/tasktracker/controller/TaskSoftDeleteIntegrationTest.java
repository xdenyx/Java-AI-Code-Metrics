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
class TaskSoftDeleteIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskCommentRepository commentRepository;

    private Project project() {
        return projectRepository.save(new Project("Tasks", "d"));
    }

    @Test
    void softDeleteHidesTask() throws Exception {
        Project project = project();
        Task task = new Task(project, "T");
        task.setStatus(TaskStatus.TODO);
        Task saved = taskRepository.save(task);

        mockMvc.perform(delete("/api/tasks/" + saved.getId())
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/tasks/" + saved.getId())
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNotFound());
    }

    @Test
    void softDeleteCascadesToComments() throws Exception {
        Project project = project();
        Task task = new Task(project, "T");
        task.setStatus(TaskStatus.TODO);
        Task saved = taskRepository.save(task);
        TaskComment comment = new TaskComment(saved, "a@example.com", "hi");
        TaskComment savedComment = commentRepository.save(comment);

        mockMvc.perform(delete("/api/tasks/" + saved.getId())
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/comments/" + savedComment.getId())
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNotFound());
    }

    @Test
    void restoreBringsTaskBack() throws Exception {
        Project project = project();
        Task task = new Task(project, "T");
        task.setStatus(TaskStatus.TODO);
        Task saved = taskRepository.save(task);

        mockMvc.perform(delete("/api/tasks/" + saved.getId())
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/tasks/" + saved.getId() + "/restore")
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(saved.getId()));
        mockMvc.perform(get("/api/tasks/" + saved.getId())
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void nonAdminCannotRestore() throws Exception {
        Project project = project();
        Task task = new Task(project, "T");
        task.setStatus(TaskStatus.TODO);
        Task saved = taskRepository.save(task);

        mockMvc.perform(delete("/api/tasks/" + saved.getId())
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/tasks/" + saved.getId() + "/restore")
                        .with(user("member@example.com").roles("MEMBER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void restoreUnknownReturns404() throws Exception {
        mockMvc.perform(post("/api/tasks/999999/restore")
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNotFound());
    }

    @Test
    void listExcludesDeletedByDefault() throws Exception {
        Project project = project();
        Task keep = new Task(project, "Keep");
        keep.setStatus(TaskStatus.TODO);
        Task savedKeep = taskRepository.save(keep);
        Task gone = new Task(project, "Gone");
        gone.setStatus(TaskStatus.TODO);
        Task savedGone = taskRepository.save(gone);

        mockMvc.perform(delete("/api/tasks/" + savedGone.getId())
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks")
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(savedKeep.getId()));
    }

    @Test
    void listWithIncludeDeletedShowsAll() throws Exception {
        Project project = project();
        Task keep = new Task(project, "Keep");
        keep.setStatus(TaskStatus.TODO);
        taskRepository.save(keep);
        Task gone = new Task(project, "Gone");
        gone.setStatus(TaskStatus.TODO);
        Task savedGone = taskRepository.save(gone);

        mockMvc.perform(delete("/api/tasks/" + savedGone.getId())
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks").param("includeDeleted", "true")
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void memberCannotListWithIncludeDeleted() throws Exception {
        mockMvc.perform(get("/api/tasks").param("includeDeleted", "true")
                        .with(user("member@example.com").roles("MEMBER")))
                .andExpect(status().isForbidden());
    }
}
