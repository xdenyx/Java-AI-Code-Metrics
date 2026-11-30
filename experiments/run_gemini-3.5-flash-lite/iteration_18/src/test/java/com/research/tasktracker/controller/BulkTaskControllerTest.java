package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.config.SecurityConfig;
import com.research.tasktracker.dto.BulkAssignRequest;
import com.research.tasktracker.dto.BulkItemResultDto;
import com.research.tasktracker.dto.BulkOperationResponseDto;
import com.research.tasktracker.dto.BulkStatusUpdateRequest;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.security.CustomUserDetailsService;
import com.research.tasktracker.security.JwtTokenProvider;
import com.research.tasktracker.service.TaskBulkService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(BulkTaskController.class)
@Import(SecurityConfig.class)
class BulkTaskControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TaskBulkService taskBulkService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @WithMockUser(username = "user@research.com")
    void testBulkStatusUpdateSuccess() throws Exception {
        BulkStatusUpdateRequest req = new BulkStatusUpdateRequest(
                Arrays.asList(1L, 2L),
                TaskStatus.IN_PROGRESS,
                null,
                true
        );

        BulkOperationResponseDto responseDto = new BulkOperationResponseDto(
                2,
                2,
                0,
                Arrays.asList(
                        new BulkItemResultDto(1L, true, "OK"),
                        new BulkItemResultDto(2L, true, "OK")
                )
        );

        when(taskBulkService.bulkStatusUpdate(any(), eq(TaskStatus.IN_PROGRESS), any(), eq(true)))
                .thenReturn(responseDto);

        mockMvc.perform(patch("/api/tasks/bulk/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProcessed").value(2))
                .andExpect(jsonPath("$.successCount").value(2))
                .andExpect(jsonPath("$.failureCount").value(0));
    }

    @Test
    @WithMockUser(username = "user@research.com")
    void testBulkAssignBestEffortReport() throws Exception {
        BulkAssignRequest req = new BulkAssignRequest(
                Arrays.asList(10L, 11L),
                "dev@research.com",
                true
        );

        BulkOperationResponseDto responseDto = new BulkOperationResponseDto(
                2,
                1,
                1,
                Arrays.asList(
                        new BulkItemResultDto(10L, true, "Assigned"),
                        new BulkItemResultDto(11L, false, "Task not found")
                )
        );

        when(taskBulkService.bulkAssign(any(), eq("dev@research.com"), eq(true)))
                .thenReturn(responseDto);

        mockMvc.perform(patch("/api/tasks/bulk/assign")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProcessed").value(2))
                .andExpect(jsonPath("$.successCount").value(1))
                .andExpect(jsonPath("$.failureCount").value(1))
                .andExpect(jsonPath("$.results[1].success").value(false));
    }
}
