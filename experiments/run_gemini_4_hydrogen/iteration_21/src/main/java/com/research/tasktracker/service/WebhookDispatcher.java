package com.research.tasktracker.service;

import com.research.tasktracker.dto.WebhookDispatchResult;
import com.research.tasktracker.model.WebhookEventType;

public interface WebhookDispatcher {

    WebhookDispatchResult dispatch(
            String url,
            String payload,
            String signature,
            WebhookEventType eventType,
            String deliveryId
    );
}