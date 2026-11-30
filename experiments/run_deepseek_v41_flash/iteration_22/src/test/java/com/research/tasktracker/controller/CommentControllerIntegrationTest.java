package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.CommentRequest;
import com.research.tasktracker.model.Notification;
import com.research.tasktracker.model.NotificationType;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskComment;
import com.research.tasktracker.repository.NotificationRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskCommentRepository;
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

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
@WithMockUser(username = "author@example.com", roles = "MEMBER")
class CommentControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskCommentRepository commentRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    private Task createTask(String title) {
        Project project = projectRepository.save(new Project("Comments Project", "desc"));
        return taskRepository.save(new Task(project, title));
    }

    private TaskComment seedComment(Task task, String authorEmail, String content) {
        TaskComment comment = new TaskComment();
        comment.setTask(task);
        comment.setAuthorEmail(authorEmail);
        comment.setContent(content);
        return commentRepository.save(comment);
    }

    @Test
    void createReturns201() throws Exception {
        Task task = createTask("Task 1");

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CommentRequest("First comment"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.content").value("First comment"))
                .andExpect(jsonPath("$.authorEmail").value("author@example.com"))
                .andExpect(jsonPath("$.taskId").value(task.getId()));
    }

    @Test
    void createWithBlankContentReturns400() throws Exception {
        Task task = createTask("Task 2");

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CommentRequest("   "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void createForUnknownTaskReturns404() throws Exception {
        mockMvc.perform(post("/api/tasks/999999/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CommentRequest("hey"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void createWithMentionsCreatesNotifications() throws Exception {
        Task task = createTask("Task 3");

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CommentRequest("@alice and @bob please review"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mentions.length()").value(2));

        List<Notification> notifications = notificationRepository.findAll();
        assertEquals(2, notifications.size());
        for (Notification notification : notifications) {
            assertEquals(NotificationType.MENTION, notification.getType());
        }
    }

    @Test
    void updateByAuthorSucceeds() throws Exception {
        Task task = createTask("Task 4");
        TaskComment saved = seedComment(task, "author@example.com", "old");

        mockMvc.perform(put("/api/comments/" + saved.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CommentRequest("new"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("new"));
    }

    @Test
    void updateByOtherUserReturns403() throws Exception {
        Task task = createTask("Task 5");
        TaskComment saved = seedComment(task, "author@example.com", "old");

        mockMvc.perform(put("/api/comments/" + saved.getId())
                        .with(user("other@example.com").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CommentRequest("hacked"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void updateUnknownCommentReturns404() throws Exception {
        mockMvc.perform(put("/api/comments/999999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CommentRequest("x"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void updateWithInvalidContentReturns400() throws Exception {
        Task task = createTask("Task 5b");
        TaskComment saved = seedComment(task, "author@example.com", "old");

        mockMvc.perform(put("/api/comments/" + saved.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CommentRequest(""))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void deleteByAuthorReturns204() throws Exception {
        Task task = createTask("Task 6");
        TaskComment saved = seedComment(task, "author@example.com", "old");

        mockMvc.perform(delete("/api/comments/" + saved.getId()))
                .andExpect(status().isNoContent());

        assertFalse(commentRepository.findById(saved.getId()).isPresent());
    }

    @Test
    void deleteByOtherUserReturns403() throws Exception {
        Task task = createTask("Task 7");
        TaskComment saved = seedComment(task, "author@example.com", "old");

        mockMvc.perform(delete("/api/comments/" + saved.getId())
                        .with(user("other@example.com").roles("MEMBER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        assertTrue(commentRepository.findById(saved.getId()).isPresent());
    }

    @Test
    void deleteByAdminReturns204() throws Exception {
        Task task = createTask("Task 8");
        TaskComment saved = seedComment(task, "author@example.com", "old");

        mockMvc.perform(delete("/api/comments/" + saved.getId())
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteUnknownCommentReturns404() throws Exception {
        mockMvc.perform(delete("/api/comments/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void listCommentsForTaskReturnsList() throws Exception {
        Task task = createTask("Task 9");
        seedComment(task, "a@example.com", "first");
        seedComment(task, "b@example.com", "second");

        mockMvc.perform(get("/api/tasks/" + task.getId() + "/comments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void listCommentsForUnknownTaskReturns404() throws Exception {
        mockMvc.perform(get("/api/tasks/999999/comments"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void getCommentByIdReturnsComment() throws Exception {
        Task task = createTask("Task 11");
        TaskComment saved = seedComment(task, "a@example.com", "hello @zoe");

        mockMvc.perform(get("/api/comments/" + saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(saved.getId()))
                .andExpect(jsonPath("$.content").value("hello @zoe"));
    }

    @Test
    void getUnknownCommentReturns404() throws Exception {
        mockMvc.perform(get("/api/comments/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @WithAnonymousUser
    void createCommentWithoutAuthenticationReturns401() throws Exception {
        Task task = createTask("Task 10");

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CommentRequest("hey"))))
                .andExpect(status().isUnauthorized());
    }
}
