package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.config.SecurityConfig;
import com.research.tasktracker.dto.TaskAttachmentDto;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskAttachment;
import com.research.tasktracker.security.CustomUserDetailsService;
import com.research.tasktracker.security.JwtTokenProvider;
import com.research.tasktracker.service.TaskAttachmentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TaskAttachmentController.class)
@Import(SecurityConfig.class)
class TaskAttachmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TaskAttachmentService attachmentService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @WithMockUser(username = "user@research.com")
    void testGetAttachmentsByTaskId() throws Exception {
        Project project = new Project("Project", "Desc");
        project.setId(1L);
        Task task = new Task();
        task.setId(10L);
        task.setProject(project);

        TaskAttachment attachment = new TaskAttachment(task, "doc.pdf", 2048L, "application/pdf", "abc123checksum", "user@research.com");
        attachment.setId(100L);

        when(attachmentService.getAttachmentsByTaskId(10L)).thenReturn(Arrays.asList(attachment));

        mockMvc.perform(get("/api/tasks/10/attachments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(100))
                .andExpect(jsonPath("$[0].filename").value("doc.pdf"))
                .andExpect(jsonPath("$[0].fileSize").value(2048));
    }

    @Test
    @WithMockUser(username = "user@research.com")
    void testAddAttachmentSuccess() throws Exception {
        TaskAttachmentDto dto = new TaskAttachmentDto();
        dto.setFilename("report.pdf");
        dto.setFileSize(1024L);
        dto.setMimeType("application/pdf");
        dto.setChecksum("xyz789");

        Project project = new Project("Project", "Desc");
        project.setId(1L);
        Task task = new Task();
        task.setId(10L);
        task.setProject(project);

        TaskAttachment saved = new TaskAttachment(task, "report.pdf", 1024L, "application/pdf", "xyz789", "user@research.com");
        saved.setId(55L);

        when(attachmentService.addAttachment(anyLong(), anyString(), anyLong(), anyString(), anyString()))
                .thenReturn(saved);

        mockMvc.perform(post("/api/tasks/10/attachments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(55))
                .andExpect(jsonPath("$.filename").value("report.pdf"));
    }

    @Test
    @WithMockUser(username = "user@research.com")
    void testAddAttachmentTaskQuotaExceededBadRequest() throws Exception {
        TaskAttachmentDto dto = new TaskAttachmentDto();
        dto.setFilename("extra.pdf");
        dto.setFileSize(500L);
        dto.setMimeType("application/pdf");
        dto.setChecksum("sum123");

        when(attachmentService.addAttachment(anyLong(), anyString(), anyLong(), anyString(), anyString()))
                .thenThrow(new IllegalStateException("Task has reached the maximum limit of 10 attachments"));

        mockMvc.perform(post("/api/tasks/10/attachments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("maximum limit of 10 attachments")));
    }
}
