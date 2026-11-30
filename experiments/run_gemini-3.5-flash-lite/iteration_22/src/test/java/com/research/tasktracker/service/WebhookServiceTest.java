package com.research.tasktracker.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.WebhookDeliveryLog;
import com.research.tasktracker.model.WebhookSubscription;
import com.research.tasktracker.repository.WebhookDeliveryLogRepository;
import com.research.tasktracker.repository.WebhookSubscriptionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WebhookServiceTest {

    @Mock
    private WebhookSubscriptionRepository subscriptionRepository;

    @Mock
    private WebhookDeliveryLogRepository deliveryLogRepository;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private WebhookService webhookService;

    @Test
    void testComputeHmacSha256Signature() {
        String payload = "{\"test\":true}";
        String secret = "secret123";
        String signature = webhookService.computeHmacSha256(payload, secret);

        assertNotNull(signature);
        assertFalse(signature.isEmpty());
    }

    @Test
    void testDispatchEventSuccessLogsDelivery() {
        Project project = new Project("Project", "Desc");
        project.setId(1L);

        WebhookSubscription sub = new WebhookSubscription(project, "https://example.com/hook", "secret", true);
        sub.setId(10L);

        when(subscriptionRepository.findByProjectIdAndActiveTrue(1L)).thenReturn(Arrays.asList(sub));

        webhookService.dispatchEvent(1L, "TASK_CREATED", Collections.singletonMap("id", 1));

        ArgumentCaptor<WebhookDeliveryLog> captor = ArgumentCaptor.forClass(WebhookDeliveryLog.class);
        verify(deliveryLogRepository, times(1)).save(captor.capture());

        WebhookDeliveryLog savedLog = captor.getValue();
        assertTrue(savedLog.isSuccess());
        assertEquals("TASK_CREATED", savedLog.getEventType());
        assertEquals(1, savedLog.getAttemptCount());
    }

    @Test
    void testProcessRetryQueueRetriesFailedDeliveries() {
        Project project = new Project("Project", "Desc");
        project.setId(1L);

        WebhookSubscription sub = new WebhookSubscription(project, "https://example.com/hook", "secret", true);
        sub.setId(10L);

        WebhookDeliveryLog failedLog = new WebhookDeliveryLog(sub, "TASK_UPDATED", "{}", false, 500, "Error", 1, LocalDateTime.now().minusMinutes(5));
        failedLog.setId(50L);

        when(deliveryLogRepository.findBySuccessFalseAndNextRetryTimeLessThanEqual(any(LocalDateTime.class)))
                .thenReturn(Arrays.asList(failedLog));

        int retried = webhookService.processRetryQueue();
        assertEquals(1, retried);
        assertTrue(failedLog.isSuccess());
        assertEquals(2, failedLog.getAttemptCount());
        verify(deliveryLogRepository, times(1)).save(failedLog);
    }
}
