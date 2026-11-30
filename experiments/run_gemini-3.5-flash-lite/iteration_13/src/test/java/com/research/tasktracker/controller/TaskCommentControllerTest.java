package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.config.SecurityConfig;
import com.research.tasktracker.dto.TaskCommentDto;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskComment;
import com.research.tasktracker.security.CustomUserDetailsService;
import com.research.tasktracker.security.JwtTokenProvider;
import com.research.tasktracker.service.TaskCommentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TaskCommentController.class)
@Import(SecurityConfig.class)
class TaskCommentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TaskCommentService commentService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @WithMockUser(username = "user@research.com")
    void testGetCommentsByTaskId() throws Exception {
        Task task = new Task();
        task.setId(1L);

        TaskComment comment = new TaskComment(task, "user@research.com", "Great progress!");
        comment.setId(10L);

        when(commentService.getCommentsByTaskId(1L)).thenReturn(Arrays.asList(comment));

        mockMvc.perform(get("/api/tasks/1/comments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].content").value("Great progress!"))
                .andExpect(jsonPath("$[0].authorEmail").value("user@research.com"));
    }

    @Test
    @WithMockUser(username = "user@research.com")
    void testAddCommentSuccess() throws Exception {
        TaskDtoForCommentTest dto = new TaskDtoForCommentTest("Please review @reviewer@research.com");

        Task task = new Task();
        task.setId(1L);

        TaskComment saved = new TaskComment(task, "user@research.com", "Please review @reviewer@research.com");
        saved.setId(15L);

        when(commentService.addComment(eq(1L), any(String.class))).thenReturn(saved);

        mockMvc.perform(post("/api/tasks/1/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(15))
                .andExpect(jsonPath("$.content").value("Please review @reviewer@research.com"));
    }

    @Test
    @WithMockUser(username = "other@research.com")
    void testUpdateCommentForbidden() throws Exception {
        TaskDtoForCommentTest dto = new TaskDtoForCommentTest("Unauthorized edit");

        when(commentService.updateComment(eq(10L), any(String.class)))
                .thenThrow(new SecurityException("Unauthorized to edit this comment"));

        mockMvc.perform(put("/api/comments/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isForbidden());
    }

    public static class TaskDtoForCommentTest {
        private String content;

        public TaskDtoForCommentTest() {}
        public TaskDtoForCommentTest(String content) { this.content = content; }
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
    }
}
