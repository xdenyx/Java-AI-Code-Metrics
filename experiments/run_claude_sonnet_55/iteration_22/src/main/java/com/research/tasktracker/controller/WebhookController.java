package com.research.tasktracker.controller;

import com.research.tasktracker.dto.WebhookDeliveryResponse;
import com.research.tasktracker.dto.WebhookProcessResponse;
import com.research.tasktracker.dto.WebhookRequest;
import com.research.tasktracker.dto.WebhookResponse;
import com.research.tasktracker.service.WebhookService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/projects/{projectId}/webhooks")
public class WebhookController {

    private final WebhookService service;

    public WebhookController(WebhookService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WebhookResponse create(@PathVariable Long projectId, @Valid @RequestBody WebhookRequest request) {
        return service.create(projectId, request);
    }

    @GetMapping
    public List<WebhookResponse> list(@PathVariable Long projectId) {
        return service.list(projectId);
    }

    @GetMapping("/{id}")
    public WebhookResponse get(@PathVariable Long projectId, @PathVariable Long id) {
        return service.get(projectId, id);
    }

    @PutMapping("/{id}")
    public WebhookResponse update(@PathVariable Long projectId, @PathVariable Long id,
                                  @Valid @RequestBody WebhookRequest request) {
        return service.update(projectId, id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long projectId, @PathVariable Long id) {
        service.delete(projectId, id);
    }

    @PostMapping("/{id}/ping")
    @ResponseStatus(HttpStatus.CREATED)
    public WebhookDeliveryResponse ping(@PathVariable Long projectId, @PathVariable Long id) {
        return service.ping(projectId, id);
    }

    @GetMapping("/{id}/deliveries")
    public List<WebhookDeliveryResponse> deliveries(@PathVariable Long projectId, @PathVariable Long id) {
        return service.deliveries(projectId, id);
    }

    @PostMapping("/deliveries/process")
    public WebhookProcessResponse process(@PathVariable Long projectId) {
        return service.process(projectId);
    }

    @PostMapping("/deliveries/{deliveryId}/retry")
    public WebhookDeliveryResponse retry(@PathVariable Long projectId, @PathVariable Long deliveryId) {
        return service.retry(projectId, deliveryId);
    }
}
