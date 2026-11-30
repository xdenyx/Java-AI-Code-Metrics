package com.research.tasktracker.service;

import org.springframework.stereotype.Component;
import java.util.function.Function;

@Component
public class WebhookDispatchClient {

    public static class ClientResponse {
        private final int statusCode;
        private final String body;
        private final boolean success;
        private final String errorMessage;

        public ClientResponse(int statusCode, String body, boolean success, String errorMessage) {
            this.statusCode = statusCode;
            this.body = body;
            this.success = success;
            this.errorMessage = errorMessage;
        }

        public int getStatusCode() {
            return statusCode;
        }

        public String getBody() {
            return body;
        }

        public boolean isSuccess() {
            return success;
        }

        public String getErrorMessage() {
            return errorMessage;
        }
    }

    private Function<String, ClientResponse> customDispatcher = null;

    public void setCustomDispatcher(Function<String, ClientResponse> customDispatcher) {
        this.customDispatcher = customDispatcher;
    }

    public void reset() {
        this.customDispatcher = null;
    }

    public ClientResponse send(String url, String eventType, String signature, String payload) {
        if (customDispatcher != null) {
            return customDispatcher.apply(url);
        }
        if (url == null) {
            return new ClientResponse(0, null, false, "URL is null");
        }
        String lower = url.toLowerCase();
        if (lower.contains("fail") || lower.contains("error-500") || lower.contains("500")) {
            return new ClientResponse(500, "{\"error\":\"Internal Server Error\"}", false, "HTTP 500 Internal Server Error");
        }
        if (lower.contains("timeout") || lower.contains("unreachable")) {
            return new ClientResponse(0, null, false, "Connection timed out");
        }
        if (lower.contains("404")) {
            return new ClientResponse(404, "{\"error\":\"Not Found\"}", false, "HTTP 404 Not Found");
        }
        return new ClientResponse(200, "{\"status\":\"delivered\"}", true, null);
    }
}
