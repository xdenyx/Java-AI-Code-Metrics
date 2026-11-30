package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.WebhookSubscriptionRequest;
import com.research.tasktracker.service.WebhookDispatchClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class WebhookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private WebhookDispatchClient dispatchClient;

    private Long projectId;
    private String ownerToken;
    private String memberToken;
    private String adminToken;

    @BeforeEach
    public void setup() throws Exception {
        dispatchClient.reset();

        RegisterRequest ownerReg = new RegisterRequest("owner_web", "owner_web@corp.com", "password123", "MEMBER");
        String oRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(ownerReg)))
                .andReturn().getResponse().getContentAsString();
        this.ownerToken = com.jayway.jsonpath.JsonPath.read(oRes, "$.token");

        RegisterRequest memberReg = new RegisterRequest("other_member_web", "other_member_web@corp.com", "password123", "MEMBER");
        String mRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(memberReg)))
                .andReturn().getResponse().getContentAsString();
        this.memberToken = com.jayway.jsonpath.JsonPath.read(mRes, "$.token");

        RegisterRequest adminReg = new RegisterRequest("admin_web", "admin_web@corp.com", "password123", "ADMIN");
        String aRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(adminReg)))
                .andReturn().getResponse().getContentAsString();
        this.adminToken = com.jayway.jsonpath.JsonPath.read(aRes, "$.token");

        ProjectRequest projectRequest = new ProjectRequest("Webhooks Controller Project", "Endpoints test", "owner_web@corp.com");
        String projectRes = mockMvc.perform(post("/api/projects")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        this.projectId = ((Number) com.jayway.jsonpath.JsonPath.read(projectRes, "$.id")).longValue();
    }

    @AfterEach
    public void tearDown() {
        dispatchClient.reset();
    }

    @Test
    public void testProjectOwnerCanRegisterWebhookSuccess() throws Exception {
        WebhookSubscriptionRequest request = new WebhookSubscriptionRequest(
                "https://api.external.com/webhooks/listener",
                "client-secret-999",
                Arrays.asList("TASK_CREATED", "TASK_UPDATED")
        );

        mockMvc.perform(post("/api/projects/" + projectId + "/webhooks")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.projectId", is(projectId.intValue())))
                .andExpect(jsonPath("$.url", is("https://api.external.com/webhooks/listener")))
                .andExpect(jsonPath("$.secret", is("client-secret-999")))
                .andExpect(jsonPath("$.events", hasSize(2)))
                .andExpect(jsonPath("$.active", is(true)));
    }

    @Test
    public void testNonOwnerMemberCannotRegisterWebhookReturns403() throws Exception {
        WebhookSubscriptionRequest request = new WebhookSubscriptionRequest("https://api.external.com/hook");

        mockMvc.perform(post("/api/projects/" + projectId + "/webhooks")
                .header("Authorization", "Bearer " + memberToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }

    @Test
    public void testRegisterWebhookInvalidUrlReturns400() throws Exception {
        WebhookSubscriptionRequest request = new WebhookSubscriptionRequest("not-a-valid-http-url");

        mockMvc.perform(post("/api/projects/" + projectId + "/webhooks")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    public void testRegisterWebhookNonExistentProjectReturns404() throws Exception {
        WebhookSubscriptionRequest request = new WebhookSubscriptionRequest("https://api.external.com/hook");

        mockMvc.perform(post("/api/projects/999999/webhooks")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    public void testGetAndModifyWebhooks() throws Exception {
        WebhookSubscriptionRequest req = new WebhookSubscriptionRequest("https://api.external.com/v1");
        String createRes = mockMvc.perform(post("/api/projects/" + projectId + "/webhooks")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long webhookId = ((Number) com.jayway.jsonpath.JsonPath.read(createRes, "$.id")).longValue();

        mockMvc.perform(get("/api/projects/" + projectId + "/webhooks")
                .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        WebhookSubscriptionRequest updateReq = new WebhookSubscriptionRequest(
                "https://api.external.com/v2",
                null,
                List.of("*"),
                false,
                "Updated description"
        );
        mockMvc.perform(put("/api/projects/" + projectId + "/webhooks/" + webhookId)
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url", is("https://api.external.com/v2")))
                .andExpect(jsonPath("$.active", is(false)));

        mockMvc.perform(delete("/api/projects/" + projectId + "/webhooks/" + webhookId)
                .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/projects/" + projectId + "/webhooks/" + webhookId)
                .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isNotFound());
    }

    @Test
    public void testTestWebhookPingEndpointAndDeliveriesList() throws Exception {
        WebhookSubscriptionRequest req = new WebhookSubscriptionRequest("https://api.external.com/ping-test");
        String createRes = mockMvc.perform(post("/api/projects/" + projectId + "/webhooks")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long webhookId = ((Number) com.jayway.jsonpath.JsonPath.read(createRes, "$.id")).longValue();

        // Test ping
        mockMvc.perform(post("/api/projects/" + projectId + "/webhooks/" + webhookId + "/test")
                .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventType", is("PING")))
                .andExpect(jsonPath("$.status", is("SUCCESS")))
                .andExpect(jsonPath("$.statusCode", is(200)))
                .andExpect(jsonPath("$.signature", containsString("sha256=")));

        // Deliveries query
        mockMvc.perform(get("/api/projects/" + projectId + "/webhooks/" + webhookId + "/deliveries")
                .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].eventType", is("PING")));
    }

    @Test
    public void testRetryQueueEndpoints() throws Exception {
        WebhookSubscriptionRequest req = new WebhookSubscriptionRequest("https://api.external.com/fail-hook");
        String createRes = mockMvc.perform(post("/api/projects/" + projectId + "/webhooks")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long webhookId = ((Number) com.jayway.jsonpath.JsonPath.read(createRes, "$.id")).longValue();

        // Trigger test to fail
        String pingRes = mockMvc.perform(post("/api/projects/" + projectId + "/webhooks/" + webhookId + "/test")
                .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("FAILED")))
                .andReturn().getResponse().getContentAsString();
        Long deliveryId = ((Number) com.jayway.jsonpath.JsonPath.read(pingRes, "$.id")).longValue();

        // Check pending retry queue
        mockMvc.perform(get("/api/webhooks/retry-queue")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", org.hamcrest.Matchers.greaterThanOrEqualTo(1)));

        // Process retry queue endpoint
        mockMvc.perform(post("/api/webhooks/retry-queue/process")
                .header("Authorization", "Bearer " + adminToken)
                .param("asOf", LocalDateTime.now().plusHours(1).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processedCount", org.hamcrest.Matchers.greaterThanOrEqualTo(1)));

        // Manual retry endpoint
        dispatchClient.setCustomDispatcher(url -> new WebhookDispatchClient.ClientResponse(200, "manual ok", true, null));
        mockMvc.perform(post("/api/webhooks/deliveries/" + deliveryId + "/retry")
                .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("SUCCESS")));
    }

    @Test
    public void testUnauthenticatedCannotAccessWebhooksReturns401() throws Exception {
        mockMvc.perform(get("/api/projects/" + projectId + "/webhooks"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/projects/" + projectId + "/webhooks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new WebhookSubscriptionRequest("https://api.external.com/hook"))))
                .andExpect(status().isUnauthorized());
    }
}
