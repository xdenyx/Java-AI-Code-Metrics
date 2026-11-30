package com.research.tasktracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.WebhookDeliveryResponse;
import com.research.tasktracker.dto.WebhookProcessResponse;
import com.research.tasktracker.dto.WebhookRequest;
import com.research.tasktracker.dto.WebhookResponse;
import com.research.tasktracker.model.WebhookDelivery;
import com.research.tasktracker.model.WebhookDeliveryStatus;
import com.research.tasktracker.model.WebhookEventType;
import com.research.tasktracker.model.WebhookSubscription;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.WebhookDeliveryRepository;
import com.research.tasktracker.repository.WebhookSubscriptionRepository;
import com.research.tasktracker.service.AuditService;
import com.research.tasktracker.service.DuplicateResourceException;
import com.research.tasktracker.service.ForbiddenOperationException;
import com.research.tasktracker.service.InvalidRequestException;
import com.research.tasktracker.service.MembershipService;
import com.research.tasktracker.service.QuotaExceededException;
import com.research.tasktracker.service.ResourceNotFoundException;
import com.research.tasktracker.service.WebhookService;
import com.research.tasktracker.webhook.WebhookSender;
import com.research.tasktracker.webhook.WebhookSigner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebhookServiceTest {

    private WebhookSubscriptionRepository subs;
    private WebhookDeliveryRepository deliveries;
    private ProjectRepository projects;
    private MembershipService membership;
    private WebhookSender sender;
    private WebhookService service;
    private final LocalDateTime now = LocalDateTime.of(2030, 1, 1, 12, 0);

    @BeforeEach
    void setUp() {
        subs = Mockito.mock(WebhookSubscriptionRepository.class);
        deliveries = Mockito.mock(WebhookDeliveryRepository.class);
        projects = Mockito.mock(ProjectRepository.class);
        membership = Mockito.mock(MembershipService.class);
        sender = Mockito.mock(WebhookSender.class);
        service = new WebhookService(subs, deliveries, projects, membership,
                Mockito.mock(AuditService.class), sender, new ObjectMapper());
        Mockito.when(projects.existsById(1L)).thenReturn(true);
        Mockito.when(subs.save(Mockito.any(WebhookSubscription.class))).thenAnswer(inv -> {
            WebhookSubscription s = inv.getArgument(0);
            if (s.getId() == null) {
                s.setId(3L);
            }
            return s;
        });
        Mockito.when(deliveries.save(Mockito.any(WebhookDelivery.class))).thenAnswer(inv -> {
            WebhookDelivery d = inv.getArgument(0);
            if (d.getId() == null) {
                d.setId(8L);
            }
            return d;
        });
    }

    private WebhookRequest req(String url, WebhookEventType... events) {
        WebhookRequest r = new WebhookRequest();
        r.setUrl(url);
        r.setEvents(new ArrayList<>(Arrays.asList(events)));
        return r;
    }

    private WebhookSubscription sub(long id, boolean active, String events) {
        WebhookSubscription s = new WebhookSubscription();
        s.setId(id);
        s.setProjectId(1L);
        s.setUrl("https://example.com/" + id);
        s.setSecret("secret-" + id + "-xx");
        s.setEventTypes(events);
        s.setActive(active);
        Mockito.when(subs.findById(id)).thenReturn(Optional.of(s));
        return s;
    }

    private WebhookDelivery delivery(int attempts) {
        WebhookDelivery d = new WebhookDelivery();
        d.setId(8L);
        d.setSubscriptionId(3L);
        d.setProjectId(1L);
        d.setEventType(WebhookEventType.PING);
        d.setPayload("{}");
        d.setSignature("sig");
        d.setAttempts(attempts);
        d.setStatus(WebhookDeliveryStatus.PENDING);
        d.setNextAttemptAt(now);
        Mockito.when(deliveries.findByProjectIdAndStatusAndNextAttemptAtLessThanEqualOrderByIdAsc(
                1L, WebhookDeliveryStatus.PENDING, now)).thenReturn(Collections.singletonList(d));
        return d;
    }

    @Test
    void createGeneratesSecretAndDedupesEvents() {
        WebhookResponse r = service.create(1L, req(" https://example.com/hook ",
                WebhookEventType.TASK_ASSIGNED, WebhookEventType.TASK_ASSIGNED));
        assertEquals("https://example.com/hook", r.getUrl());
        assertEquals(1, r.getEvents().size());
        assertNotNull(r.getSecret());
        assertEquals(48, r.getSecret().length());
        assertTrue(r.isActive());
    }

    @Test
    void createValidation() {
        assertThrows(InvalidRequestException.class, () -> service.create(1L, req("ftp://x.com/a", WebhookEventType.PING)));
        assertThrows(InvalidRequestException.class, () -> service.create(1L, req("not a url", WebhookEventType.PING)));
        assertThrows(InvalidRequestException.class, () -> service.create(1L, req("https://x.com")));
        WebhookRequest shortSecret = req("https://x.com", WebhookEventType.PING);
        shortSecret.setSecret("abc");
        assertThrows(InvalidRequestException.class, () -> service.create(1L, shortSecret));
        assertThrows(ResourceNotFoundException.class, () -> service.create(2L, req("https://x.com", WebhookEventType.PING)));
    }

    @Test
    void duplicateUrlAndQuota() {
        Mockito.when(subs.findByProjectIdAndUrl(1L, "https://x.com")).thenReturn(Optional.of(new WebhookSubscription()));
        assertThrows(DuplicateResourceException.class, () -> service.create(1L, req("https://x.com", WebhookEventType.PING)));
        Mockito.when(subs.countByProjectId(1L)).thenReturn(10L);
        assertThrows(QuotaExceededException.class, () -> service.create(1L, req("https://y.com", WebhookEventType.PING)));
    }

    @Test
    void nonOwnerIsForbidden() {
        Mockito.doThrow(new ForbiddenOperationException("no")).when(membership).requireOwnerOrAdmin(1L);
        assertThrows(ForbiddenOperationException.class, () -> service.create(1L, req("https://x.com", WebhookEventType.PING)));
        assertThrows(ForbiddenOperationException.class, () -> service.list(1L));
        assertThrows(ForbiddenOperationException.class, () -> service.process(1L, now));
    }

    @Test
    void publishQueuesOnlyForMatchingActiveSubscriptions() {
        WebhookSubscription a = sub(1L, true, "TASK_ASSIGNED,PING");
        WebhookSubscription b = sub(2L, true, "TASK_OVERDUE");
        WebhookSubscription c = sub(4L, false, "TASK_ASSIGNED");
        Mockito.when(subs.findByProjectIdOrderByIdAsc(1L)).thenReturn(Arrays.asList(a, b, c));
        LinkedHashMap<String, Object> data = new LinkedHashMap<>();
        data.put("taskId", 5);
        assertEquals(1, service.publish(1L, WebhookEventType.TASK_ASSIGNED, data, now));
        ArgumentCaptor<WebhookDelivery> cap = ArgumentCaptor.forClass(WebhookDelivery.class);
        Mockito.verify(deliveries).save(cap.capture());
        WebhookDelivery d = cap.getValue();
        assertEquals(WebhookDeliveryStatus.PENDING, d.getStatus());
        assertTrue(d.getPayload().contains("TASK_ASSIGNED"));
        assertTrue(WebhookSigner.verify(a.getSecret(), d.getPayload(), d.getSignature()));
    }

    @Test
    void successfulDelivery() {
        sub(3L, true, "PING");
        WebhookDelivery d = delivery(0);
        Mockito.when(sender.send(Mockito.anyString(), Mockito.anyString(), Mockito.anyString(), Mockito.anyString()))
                .thenReturn(204);
        WebhookProcessResponse r = service.process(1L, now);
        assertEquals(1, r.getSucceeded());
        assertEquals(WebhookDeliveryStatus.SUCCESS, d.getStatus());
        assertEquals(1, d.getAttempts());
        assertNull(d.getNextAttemptAt());
    }

    @Test
    void failureSchedulesExponentialRetry() {
        sub(3L, true, "PING");
        WebhookDelivery d = delivery(1);
        Mockito.when(sender.send(Mockito.anyString(), Mockito.anyString(), Mockito.anyString(), Mockito.anyString()))
                .thenReturn(500);
        WebhookProcessResponse r = service.process(1L, now);
        assertEquals(1, r.getRetryScheduled());
        assertEquals(2, d.getAttempts());
        assertEquals(now.plusSeconds(60), d.getNextAttemptAt());
        assertEquals("HTTP 500", d.getLastError());
    }

    @Test
    void exceptionsExhaustAfterMaxAttempts() {
        sub(3L, true, "PING");
        WebhookDelivery d = delivery(WebhookService.MAX_ATTEMPTS - 1);
        Mockito.when(sender.send(Mockito.anyString(), Mockito.anyString(), Mockito.anyString(), Mockito.anyString()))
                .thenThrow(new RuntimeException("boom"));
        WebhookProcessResponse r = service.process(1L, now);
        assertEquals(1, r.getExhausted());
        assertEquals(WebhookDeliveryStatus.EXHAUSTED, d.getStatus());
        assertEquals("boom", d.getLastError());
        assertNull(d.getNextAttemptAt());
    }

    @Test
    void inactiveSubscriptionFailsDelivery() {
        sub(3L, false, "PING");
        WebhookDelivery d = delivery(0);
        service.process(1L, now);
        Mockito.verifyNoInteractions(sender);
        assertEquals(1, d.getAttempts());
        assertEquals("Subscription missing or inactive", d.getLastError());
    }

    @Test
    void retryOnlyForExhaustedDeliveries() {
        WebhookDelivery d = new WebhookDelivery();
        d.setId(8L);
        d.setProjectId(1L);
        d.setEventType(WebhookEventType.PING);
        d.setStatus(WebhookDeliveryStatus.PENDING);
        Mockito.when(deliveries.findById(8L)).thenReturn(Optional.of(d));
        assertThrows(InvalidRequestException.class, () -> service.retry(1L, 8L));
        d.setStatus(WebhookDeliveryStatus.EXHAUSTED);
        d.setAttempts(5);
        WebhookDeliveryResponse r = service.retry(1L, 8L);
        assertEquals(WebhookDeliveryStatus.PENDING, r.getStatus());
        assertEquals(0, r.getAttempts());
        Mockito.when(deliveries.findById(9L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.retry(1L, 9L));
        d.setProjectId(7L);
        assertThrows(ResourceNotFoundException.class, () -> service.retry(1L, 8L));
    }

    @Test
    void webhookOfOtherProjectIsNotFound() {
        WebhookSubscription s = sub(3L, true, "PING");
        s.setProjectId(9L);
        assertThrows(ResourceNotFoundException.class, () -> service.get(1L, 3L));
        assertThrows(ResourceNotFoundException.class, () -> service.delete(1L, 3L));
    }
}
