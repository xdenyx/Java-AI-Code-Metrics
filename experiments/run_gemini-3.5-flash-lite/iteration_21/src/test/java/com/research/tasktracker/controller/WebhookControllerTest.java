package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.config.SecurityConfig;
import com.research.tasktracker.dto.WebhookSubscriptionDto;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.WebhookDeliveryLog;
import com.research.tasktracker.model.WebhookSubscription;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.WebhookDeliveryLogRepository;
import com.research.tasktracker.repository.WebhookSubscriptionRepository;
import com.research.tasktracker.security.CustomUserDetailsService;
import com.research.tasktracker.security.JwtTokenProvider;
import com.research.tasktracker.service.AuditService;
import com.research.tasktracker.service.ProjectService;
import com.research.tasktracker.service.WebhookService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(WebhookController.class)
@Import(SecurityConfig.class)
class WebhookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private WebhookSubscriptionRepository subscriptionRepository;

    @MockBean
    private WebhookDeliveryLogRepository deliveryLogRepository;

    @MockBean
    private ProjectRepository projectRepository;

    @MockBean
    private ProjectService projectService;

    @MockBean
    private WebhookService webhookService;

    @MockBean
    private AuditService auditService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @WithMockUser(username = "owner@research.com")
    void testCreateWebhookSubscriptionSuccess() throws Exception {
        WebhookSubscriptionDto dto = new WebhookSubscriptionDto();
        dto.setUrl("https://example.com/webhook");
        dto.setSecret("my-secret-key");

        Project project = new Project("Project", "Desc");
        project.setId(1L);

        WebhookSubscription saved = new WebhookSubscription(project, "https://example.com/webhook", "my-secret-key", true);
        saved.setId(10L);

        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(projectService.isUserOwner(eq(1L), eq("owner@research.com"))).thenReturn(true);
        when(subscriptionRepository.save(any(WebhookSubscription.class))).thenReturn(saved);

        mockMvc.perform(post("/api/projects/1/webhooks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.url").value("https://example.com/webhook"))
                .andExpect(jsonPath("$.secret").value("my-secret-key"));
    }

    @Test
    @WithMockUser(username = "contributor@research.com")
    void testCreateWebhookSubscriptionAsNonOwnerForbidden() throws Exception {
        WebhookSubscriptionDto dto = new WebhookSubscriptionDto();
        dto.setUrl("https://example.com/webhook");
        dto.setSecret("my-secret-key");

        Project project = new Project("Project", "Desc");
        project.setId(1L);

        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(projectService.isUserOwner(eq(1L), eq("contributor@research.com"))).thenReturn(false);

        mockMvc.perform(post("/api/projects/1/webhooks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "owner@research.com")
    void testGetDeliveryLogsSuccess() throws Exception {
        Project project = new Project("Project", "Desc");
        project.setId(1L);

        WebhookSubscription sub = new WebhookSubscription(project, "https://example.com/webhook", "secret", true);
        sub.setId(5L);

        WebhookDeliveryLog log = new WebhookDeliveryLog(sub, "TASK_CREATED", "{id:1}", true, 200, null, 1, null);
        log.setId(100L);

        when(subscriptionRepository.findById(5L)).thenReturn(Optional.of(sub));
        when(projectService.isUserOwner(eq(1L), eq("owner@research.com"))).thenReturn(true);
        when(deliveryLogRepository.findBySubscriptionId(5L)).thenReturn(Arrays.asList(log));

        mockMvc.perform(get("/api/webhooks/5/logs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(100))
                .andExpect(jsonPath("$[0].eventType").value("TASK_CREATED"))
                .andExpect(jsonPath("$[0].success").value(true));
    }
}
