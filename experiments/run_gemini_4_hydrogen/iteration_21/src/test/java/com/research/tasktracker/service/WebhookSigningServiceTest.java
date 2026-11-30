package com.research.tasktracker.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebhookSigningServiceTest {

    private final WebhookSigningService signingService = new WebhookSigningService();

    @Test
    void signAndVerifyPayload_shouldProduceValidHmacSha256AndDetectTampering() {
        String secret = "whsec_test_secret_123456";
        String payload = "{\"eventType\":\"TASK_CREATED\",\"taskId\":42}";

        String signature = signingService.signPayload(secret, payload);

        assertNotNull(signature);
        assertTrue(signature.startsWith("sha256="));
        assertEquals(71, signature.length());
        assertTrue(signingService.verifySignature(secret, payload, signature));
        assertFalse(signingService.verifySignature(secret, payload + " ", signature));
        assertFalse(signingService.verifySignature("wrong_secret", payload, signature));
        assertFalse(signingService.verifySignature(secret, payload, "sha256=deadbeef"));
        assertFalse(signingService.verifySignature(secret, payload, null));
    }

    @Test
    void generateAndMaskSecret_shouldWorkCorrectly() {
        String s1 = signingService.generateSecret();
        String s2 = signingService.generateSecret();

        assertTrue(s1.startsWith("whsec_"));
        assertNotEquals(s1, s2);
        assertEquals("whse****" + s1.substring(s1.length() - 4), signingService.maskSecret(s1));
        assertEquals("****", signingService.maskSecret("short"));
    }

    @Test
    void signPayload_whenSecretMissing_shouldThrowIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> signingService.signPayload("", "{}"));
        assertThrows(IllegalArgumentException.class, () -> signingService.signPayload(null, "{}"));
    }
}
