package com.research.tasktracker.webhook;

public interface WebhookSender {

    /**
     * Delivers the payload and returns the HTTP status code of the receiver.
     * May throw a RuntimeException when the receiver cannot be reached.
     */
    int send(String url, String payload, String signature, String eventType);
}
