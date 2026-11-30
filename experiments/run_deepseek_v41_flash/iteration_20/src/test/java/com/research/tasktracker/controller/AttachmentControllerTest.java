package com.research.tasktracker.controller;

import com.research.tasktracker.dto.AttachmentRequest;
import com.research.tasktracker.dto.AttachmentResponse;
import com.research.tasktracker.exception.ForbiddenOperationException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.service.AttachmentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AttachmentController.class)
@AutoConfigureMockMvc(addFilters = false)
class AttachmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AttachmentService attachmentService;

    private AttachmentResponse response() {
        return new AttachmentResponse(1L, 10L, 1L, "file.txt", 1024L,
                "text/plain", "checksum", "dev@example.com", LocalDateTime.now());
    }

    @Test
    void createAttachmentReturnsCreated() throws Exception {
        when(attachmentService.create(eq(10L), any(AttachmentRequest.class))).thenReturn(response());

        mockMvc.perform(post("/api/tasks/10/attachments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"filename\":\"file.txt\",\"sizeBytes\":1024,\"mimeType\":\"text/plain\",\"checksum\":\"checksum\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.taskId").value(10))
                .andExpect(jsonPath("$.filename").value("file.txt"));
    }

    @Test
    void createAttachmentValidationFailureReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/tasks/10/attachments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"filename\":\"\",\"sizeBytes\":0,\"mimeType\":\"\",\"checksum\":\"\"}"))
                .andExpect(status().isBadRequest());

        verify(attachmentService, never()).create(anyLong(), any(AttachmentRequest.class));
    }

    @Test
    void listAttachmentsReturnsList() throws Exception {
        when(attachmentService.findByTask(10L)).thenReturn(List.of(response()));

        mockMvc.perform(get("/api/tasks/10/attachments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].filename").value("file.txt"));
    }

    @Test
    void getAttachmentNotFoundReturns404() throws Exception {
        when(attachmentService.findById(99L))
                .thenThrow(new ResourceNotFoundException("Attachment not found: 99"));

        mockMvc.perform(get("/api/attachments/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteAttachmentForbiddenReturns403() throws Exception {
        doThrow(new ForbiddenOperationException("not allowed"))
                .when(attachmentService).delete(5L);

        mockMvc.perform(delete("/api/attachments/5"))
                .andExpect(status().isForbidden());
    }

    @Test
    void deleteAttachmentReturnsNoContent() throws Exception {
        mockMvc.perform(delete("/api/attachments/5"))
                .andExpect(status().isNoContent());

        verify(attachmentService).delete(5L);
    }
}
