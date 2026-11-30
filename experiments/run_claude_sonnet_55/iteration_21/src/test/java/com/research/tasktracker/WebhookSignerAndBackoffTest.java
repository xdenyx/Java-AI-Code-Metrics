package com.research.tasktracker;

import com.research.tasktracker.service.WebhookService;
import com.research.tasktracker.webhook.WebhookSigner;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebhookSignerAndBackoffTest {

    @Test
    void signatureMatchesKnownHmacVector() {
        String sig = WebhookSigner.sign("key", "The quick brown fox jumps over the lazy dog");
        assertEquals("sha256=f7bc83f430538424b13298e6aa6fb143ef4d59a14946175997479dbc2d1a3cd8", sig);
    }

    @Test
    void verifyDetectsTampering() {
        String sig = WebhookSigner.sign("secret-1", "payload");
        assertTrue(WebhookSigner.verify("secret-1", "payload", sig));
        assertFalse(WebhookSigner.verify("secret-1", "payload2", sig));
        assertFalse(WebhookSigner.verify("secret-2", "payload", sig));
        assertFalse(WebhookSigner.verify("secret-1", "payload", null));
        assertNotEquals(sig, WebhookSigner.sign("secret-1", "other"));
    }

    @Test
    void backoffDoublesAndIsCapped() {
        assertEquals(30, WebhookService.computeDelaySeconds(1));
        assertEquals(60, WebhookService.computeDelaySeconds(2));
        assertEquals(120, WebhookService.computeDelaySeconds(3));
        assertEquals(480, WebhookService.computeDelaySeconds(5));
        assertEquals(3600, WebhookService.computeDelaySeconds(10));
        assertEquals(3600, WebhookService.computeDelaySeconds(500));
        assertEquals(30, WebhookService.computeDelaySeconds(0));
    }
}
