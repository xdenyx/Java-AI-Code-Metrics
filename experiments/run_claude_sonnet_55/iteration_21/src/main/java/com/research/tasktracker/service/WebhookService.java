package com.research.tasktracker.service;

import com.fasterxml.jackson.core.JsonProcessingException;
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
import com.research.tasktracker.webhook.WebhookSender;
import com.research.tasktracker.webhook.WebhookSigner;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class WebhookService {

    public static final int MAX_SUBSCRIPTIONS_PER_PROJECT = 10;
    public static final int MAX_ATTEMPTS = 5;
    public static final long BASE_DELAY_SECONDS = 30;
    public static final long MAX_DELAY_SECONDS = 3600;

    private final WebhookSubscriptionRepository subs;
    private final WebhookDeliveryRepository deliveries;
    private final ProjectRepository projects;
    private final MembershipService membership;
    private final AuditService auditService;
    private final WebhookSender sender;
    private final ObjectMapper mapper;
    private final SecureRandom random = new SecureRandom();

    public WebhookService(WebhookSubscriptionRepository subs, WebhookDeliveryRepository deliveries,
                          ProjectRepository projects, MembershipService membership,
                          AuditService auditService, WebhookSender sender, ObjectMapper mapper) {
        this.subs = subs;
        this.deliveries = deliveries;
        this.projects = projects;
        this.membership = membership;
        this.auditService = auditService;
        this.sender = sender;
        this.mapper = mapper;
    }

    /**
     * Exponential backoff: 30s, 60s, 120s, ... capped at one hour. The argument is the
     * number of failed attempts so far (1 for the first failure).
     */
    public static long computeDelaySeconds(int failedAttempts) {
        if (failedAttempts < 1) {
            return BASE_DELAY_SECONDS;
        }
        if (failedAttempts >= 12) {
            return MAX_DELAY_SECONDS;
        }
        long delay = BASE_DELAY_SECONDS * (1L << (failedAttempts - 1));
        return Math.min(delay, MAX_DELAY_SECONDS);
    }

    @Transactional
    public WebhookResponse create(Long projectId, WebhookRequest request) {
        requireProject(projectId);
        membership.requireOwnerOrAdmin(projectId);
        String url = cleanUrl(request.getUrl());
        List<WebhookEventType> events = cleanEvents(request.getEvents());
        String secret = request.getSecret() == null || request.getSecret().trim().isEmpty()
                ? generateSecret() : cleanSecret(request.getSecret());
        if (subs.findByProjectIdAndUrl(projectId, url).isPresent()) {
            throw new DuplicateResourceException("A webhook for this URL already exists");
        }
        if (subs.countByProjectId(projectId) >= MAX_SUBSCRIPTIONS_PER_PROJECT) {
            throw new QuotaExceededException("A project can have at most "
                    + MAX_SUBSCRIPTIONS_PER_PROJECT + " webhooks");
        }
        WebhookSubscription s = new WebhookSubscription();
        s.setProjectId(projectId);
        s.setUrl(url);
        s.setSecret(secret);
        s.setEventTypes(join(events));
        s.setActive(request.getActive() == null || request.getActive());
        s.setCreatedBy(auditService.currentPrincipal());
        s.setCreatedAt(LocalDateTime.now());
        WebhookSubscription saved = subs.save(s);
        auditService.record("Webhook", saved.getId(), "CREATE", "projectId=" + projectId + ", url=" + url);
        WebhookResponse r = toResponse(saved);
        r.setSecret(secret);
        return r;
    }

    @Transactional(readOnly = true)
    public List<WebhookResponse> list(Long projectId) {
        requireProject(projectId);
        membership.requireOwnerOrAdmin(projectId);
        List<WebhookResponse> result = new ArrayList<>();
        for (WebhookSubscription s : subs.findByProjectIdOrderByIdAsc(projectId)) {
            result.add(toResponse(s));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public WebhookResponse get(Long projectId, Long id) {
        requireProject(projectId);
        membership.requireOwnerOrAdmin(projectId);
        return toResponse(getSub(projectId, id));
    }

    @Transactional
    public WebhookResponse update(Long projectId, Long id, WebhookRequest request) {
        requireProject(projectId);
        membership.requireOwnerOrAdmin(projectId);
        WebhookSubscription s = getSub(projectId, id);
        String url = cleanUrl(request.getUrl());
        List<WebhookEventType> events = cleanEvents(request.getEvents());
        WebhookSubscription clash = subs.findByProjectIdAndUrl(projectId, url).orElse(null);
        if (clash != null && !clash.getId().equals(id)) {
            throw new DuplicateResourceException("A webhook for this URL already exists");
        }
        s.setUrl(url);
        s.setEventTypes(join(events));
        if (request.getActive() != null) {
            s.setActive(request.getActive());
        }
        WebhookSubscription saved = subs.save(s);
        auditService.record("Webhook", id, "UPDATE", "url=" + url);
        return toResponse(saved);
    }

    @Transactional
    public void delete(Long projectId, Long id) {
        requireProject(projectId);
        membership.requireOwnerOrAdmin(projectId);
        WebhookSubscription s = getSub(projectId, id);
        deliveries.deleteBySubscriptionId(id);
        subs.delete(s);
        auditService.record("Webhook", id, "DELETE", "url=" + s.getUrl());
    }

    @Transactional
    public void removeAllForProject(Long projectId) {
        deliveries.deleteByProjectId(projectId);
        subs.deleteByProjectId(projectId);
    }

    /**
     * Queues a delivery for every active subscription of the project listening to the event.
     */
    @Transactional
    public int publish(Long projectId, WebhookEventType type, Map<String, Object> data) {
        return publish(projectId, type, data, LocalDateTime.now());
    }

    @Transactional
    public int publish(Long projectId, WebhookEventType type, Map<String, Object> data, LocalDateTime now) {
        int count = 0;
        for (WebhookSubscription s : subs.findByProjectIdOrderByIdAsc(projectId)) {
            if (!s.isActive() || !parseEvents(s.getEventTypes()).contains(type)) {
                continue;
            }
            queue(s, type, data, now);
            count++;
        }
        return count;
    }

    @Transactional
    public WebhookDeliveryResponse ping(Long projectId, Long id) {
        requireProject(projectId);
        membership.requireOwnerOrAdmin(projectId);
        WebhookSubscription s = getSub(projectId, id);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("message", "ping");
        return toResponse(queue(s, WebhookEventType.PING, data, LocalDateTime.now()));
    }

    @Transactional(readOnly = true)
    public List<WebhookDeliveryResponse> deliveries(Long projectId, Long id) {
        requireProject(projectId);
        membership.requireOwnerOrAdmin(projectId);
        getSub(projectId, id);
        List<WebhookDeliveryResponse> result = new ArrayList<>();
        for (WebhookDelivery d : deliveries.findBySubscriptionIdOrderByIdDesc(id)) {
            result.add(toResponse(d));
        }
        return result;
    }

    @Transactional
    public WebhookDeliveryResponse retry(Long projectId, Long deliveryId) {
        requireProject(projectId);
        membership.requireOwnerOrAdmin(projectId);
        WebhookDelivery d = deliveries.findById(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found with id " + deliveryId));
        if (!projectId.equals(d.getProjectId())) {
            throw new ResourceNotFoundException("Delivery not found with id " + deliveryId);
        }
        if (d.getStatus() != WebhookDeliveryStatus.EXHAUSTED) {
            throw new InvalidRequestException("Only exhausted deliveries can be retried manually");
        }
        d.setStatus(WebhookDeliveryStatus.PENDING);
        d.setAttempts(0);
        d.setNextAttemptAt(LocalDateTime.now());
        return toResponse(deliveries.save(d));
    }

    @Transactional
    public WebhookProcessResponse process(Long projectId) {
        return process(projectId, LocalDateTime.now());
    }

    /**
     * Attempts every pending delivery of the project that is due. Failures are rescheduled
     * with exponential backoff until the attempt limit is reached.
     */
    @Transactional
    public WebhookProcessResponse process(Long projectId, LocalDateTime now) {
        requireProject(projectId);
        membership.requireOwnerOrAdmin(projectId);
        WebhookProcessResponse response = new WebhookProcessResponse();
        response.setProjectId(projectId);
        List<WebhookDelivery> due = deliveries
                .findByProjectIdAndStatusAndNextAttemptAtLessThanEqualOrderByIdAsc(
                        projectId, WebhookDeliveryStatus.PENDING, now);
        for (WebhookDelivery d : due) {
            attempt(d, now);
            deliveries.save(d);
            response.setProcessed(response.getProcessed() + 1);
            if (d.getStatus() == WebhookDeliveryStatus.SUCCESS) {
                response.setSucceeded(response.getSucceeded() + 1);
            } else if (d.getStatus() == WebhookDeliveryStatus.EXHAUSTED) {
                response.setExhausted(response.getExhausted() + 1);
            } else {
                response.setRetryScheduled(response.getRetryScheduled() + 1);
            }
        }
        return response;
    }

    private void attempt(WebhookDelivery d, LocalDateTime now) {
        WebhookSubscription s = subs.findById(d.getSubscriptionId()).orElse(null);
        int code = 0;
        String error = null;
        if (s == null || !s.isActive()) {
            error = "Subscription missing or inactive";
        } else {
            try {
                code = sender.send(s.getUrl(), d.getPayload(), d.getSignature(), d.getEventType().name());
                if (code < 200 || code >= 300) {
                    error = "HTTP " + code;
                }
            } catch (RuntimeException e) {
                error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            }
        }
        d.setAttempts(d.getAttempts() + 1);
        d.setLastAttemptAt(now);
        d.setResponseCode(code);
        if (error == null) {
            d.setStatus(WebhookDeliveryStatus.SUCCESS);
            d.setLastError(null);
            d.setNextAttemptAt(null);
        } else {
            d.setLastError(error.length() > 1000 ? error.substring(0, 1000) : error);
            if (d.getAttempts() >= MAX_ATTEMPTS) {
                d.setStatus(WebhookDeliveryStatus.EXHAUSTED);
                d.setNextAttemptAt(null);
            } else {
                d.setStatus(WebhookDeliveryStatus.PENDING);
                d.setNextAttemptAt(now.plusSeconds(computeDelaySeconds(d.getAttempts())));
            }
        }
    }

    private WebhookDelivery queue(WebhookSubscription s, WebhookEventType type, Map<String, Object> data,
                                  LocalDateTime now) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("event", type.name());
        body.put("projectId", s.getProjectId());
        body.put("timestamp", now.toString());
        body.put("data", data);
        String payload;
        try {
            payload = mapper.writeValueAsString(body);
        } catch (JsonProcessingException e) {
            throw new InvalidRequestException("Cannot serialize webhook payload");
        }
        WebhookDelivery d = new WebhookDelivery();
        d.setSubscriptionId(s.getId());
        d.setProjectId(s.getProjectId());
        d.setEventType(type);
        d.setPayload(payload);
        d.setSignature(WebhookSigner.sign(s.getSecret(), payload));
        d.setStatus(WebhookDeliveryStatus.PENDING);
        d.setAttempts(0);
        d.setNextAttemptAt(now);
        d.setCreatedAt(now);
        return deliveries.save(d);
    }

    private String cleanUrl(String raw) {
        String url = raw == null ? "" : raw.trim();
        if (url.isEmpty() || url.length() > 500) {
            throw new InvalidRequestException("url must be 1-500 characters");
        }
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
                    || uri.getHost() == null) {
                throw new InvalidRequestException("url must be a valid http or https URL");
            }
        } catch (java.net.URISyntaxException e) {
            throw new InvalidRequestException("url must be a valid http or https URL");
        }
        return url;
    }

    private List<WebhookEventType> cleanEvents(List<WebhookEventType> events) {
        if (events == null || events.isEmpty()) {
            throw new InvalidRequestException("events must not be empty");
        }
        Set<WebhookEventType> distinct = new LinkedHashSet<>();
        for (WebhookEventType e : events) {
            if (e == null) {
                throw new InvalidRequestException("events must not contain null");
            }
            distinct.add(e);
        }
        return new ArrayList<>(distinct);
    }

    private String cleanSecret(String secret) {
        String s = secret.trim();
        if (s.length() < 8 || s.length() > 128) {
            throw new InvalidRequestException("secret must be 8-128 characters");
        }
        return s;
    }

    private String generateSecret() {
        byte[] raw = new byte[24];
        random.nextBytes(raw);
        return HexFormat.of().formatHex(raw);
    }

    private String join(List<WebhookEventType> events) {
        StringBuilder sb = new StringBuilder();
        for (WebhookEventType e : events) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(e.name());
        }
        return sb.toString();
    }

    private List<WebhookEventType> parseEvents(String csv) {
        List<WebhookEventType> result = new ArrayList<>();
        if (csv != null) {
            for (String part : csv.split(",")) {
                String p = part.trim();
                if (!p.isEmpty()) {
                    result.add(WebhookEventType.valueOf(p));
                }
            }
        }
        return result;
    }

    private void requireProject(Long projectId) {
        if (!projects.existsById(projectId)) {
            throw new ResourceNotFoundException("Project not found with id " + projectId);
        }
    }

    private WebhookSubscription getSub(Long projectId, Long id) {
        WebhookSubscription s = subs.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Webhook not found with id " + id));
        if (!projectId.equals(s.getProjectId())) {
            throw new ResourceNotFoundException("Webhook not found with id " + id);
        }
        return s;
    }

    private WebhookResponse toResponse(WebhookSubscription s) {
        WebhookResponse r = new WebhookResponse();
        r.setId(s.getId());
        r.setProjectId(s.getProjectId());
        r.setUrl(s.getUrl());
        r.setEvents(parseEvents(s.getEventTypes()));
        r.setActive(s.isActive());
        r.setCreatedBy(s.getCreatedBy());
        r.setCreatedAt(s.getCreatedAt());
        return r;
    }

    private WebhookDeliveryResponse toResponse(WebhookDelivery d) {
        WebhookDeliveryResponse r = new WebhookDeliveryResponse();
        r.setId(d.getId());
        r.setSubscriptionId(d.getSubscriptionId());
        r.setEventType(d.getEventType());
        r.setStatus(d.getStatus());
        r.setAttempts(d.getAttempts());
        r.setSignature(d.getSignature());
        r.setPayload(d.getPayload());
        r.setResponseCode(d.getResponseCode());
        r.setLastError(d.getLastError());
        r.setNextAttemptAt(d.getNextAttemptAt());
        r.setLastAttemptAt(d.getLastAttemptAt());
        r.setCreatedAt(d.getCreatedAt());
        return r;
    }
}
