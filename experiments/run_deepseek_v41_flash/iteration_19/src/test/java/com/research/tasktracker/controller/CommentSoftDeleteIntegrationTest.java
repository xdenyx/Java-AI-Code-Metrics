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
class CommentSoftDeleteIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskCommentRepository commentRepository;

    private Task createTask() {
        Project project = projectRepository.save(new Project("Comments", "d"));
        Task task = new Task(project, "T");
        task.setStatus(TaskStatus.TODO);
        return taskRepository.save(task);
    }

    private TaskComment seedComment(Task task, String author, String content) {
        return commentRepository.save(new TaskComment(task, author, content));
    }

    @Test
    void softDeleteHidesComment() throws Exception {
        Task task = createTask();
        TaskComment comment = seedComment(task, "author@example.com", "hello");

        mockMvc.perform(delete("/api/comments/" + comment.getId())
                        .with(user("author@example.com").roles("MEMBER")))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/comments/" + comment.getId())
                        .with(user("author@example.com").roles("MEMBER")))
                .andExpect(status().isNotFound());
    }

    @Test
    void listExcludesDeletedByDefault() throws Exception {
        Task task = createTask();
        TaskComment keep = seedComment(task, "a@example.com", "keep");
        TaskComment gone = seedComment(task, "a@example.com", "gone");

        mockMvc.perform(delete("/api/comments/" + gone.getId())
                        .with(user("a@example.com").roles("MEMBER")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/" + task.getId() + "/comments")
                        .with(user("a@example.com").roles("MEMBER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(keep.getId()));
    }

    @Test
    void listWithIncludeDeletedShowsAllForAdmin() throws Exception {
        Task task = createTask();
        seedComment(task, "a@example.com", "keep");
        TaskComment gone = seedComment(task, "a@example.com", "gone");

        mockMvc.perform(delete("/api/comments/" + gone.getId())
                        .with(user("a@example.com").roles("MEMBER")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/" + task.getId() + "/comments")
                        .param("includeDeleted", "true")
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void memberCannotListWithIncludeDeleted() throws Exception {
        Task task = createTask();
        mockMvc.perform(get("/api/tasks/" + task.getId() + "/comments")
                        .param("includeDeleted", "true")
                        .with(user("member@example.com").roles("MEMBER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void restoreBringsCommentBack() throws Exception {
        Task task = createTask();
        TaskComment comment = seedComment(task, "a@example.com", "hello");

        mockMvc.perform(delete("/api/comments/" + comment.getId())
                        .with(user("a@example.com").roles("MEMBER")))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/comments/" + comment.getId() + "/restore")
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(comment.getId()));
        mockMvc.perform(get("/api/comments/" + comment.getId())
                        .with(user("a@example.com").roles("MEMBER")))
                .andExpect(status().isOk());
    }

    @Test
    void nonAdminCannotRestore() throws Exception {
        Task task = createTask();
        TaskComment comment = seedComment(task, "a@example.com", "hello");

        mockMvc.perform(delete("/api/comments/" + comment.getId())
                        .with(user("a@example.com").roles("MEMBER")))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/comments/" + comment.getId() + "/restore")
                        .with(user("member@example.com").roles("MEMBER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void restoreUnknownReturns404() throws Exception {
        mockMvc.perform(post("/api/comments/999999/restore")
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNotFound());
    }
}
