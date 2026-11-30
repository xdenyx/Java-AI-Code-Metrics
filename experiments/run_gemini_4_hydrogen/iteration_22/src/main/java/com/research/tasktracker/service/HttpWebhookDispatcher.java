package com.research.tasktracker.service;

import com.research.tasktracker.dto.WebhookDispatchResult;
import com.research.tasktracker.model.WebhookEventType;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.stereotype.Component;

@Component
public class HttpWebhookDispatcher implements WebhookDispatcher {

    private static final int MAX_RESPONSE_BODY_LENGTH = 2000;

    private final HttpClient httpClient;

    public HttpWebhookDispatcher() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    @Override
    public WebhookDispatchResult dispatch(
            String url,
            String payload,
            String signature,
            WebhookEventType eventType,
            String deliveryId) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .header("X-Webhook-Signature", signature)
                    .header("X-Webhook-Event", eventType.name())
                    .header("X-Webhook-Delivery", deliveryId)
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            int statusCode = response.statusCode();
            String body = truncate(response.body(), MAX_RESPONSE_BODY_LENGTH);
            if (statusCode >= 200 && statusCode < 300) {
                return WebhookDispatchResult.success(statusCode, body);
            }
            return WebhookDispatchResult.failure(statusCode, body, "HTTP status " + statusCode);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return WebhookDispatchResult.failure(null, null, "Delivery interrupted: " + ex.getMessage());
        } catch (Exception ex) {
            return WebhookDispatchResult.failure(null, null, ex.getMessage());
        }
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}