package com.research.tasktracker;

import com.research.tasktracker.security.JwtService;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-key-that-is-long-enough-123456";

    @Test
    void generatedTokenRoundTripsUsername() {
        JwtService service = new JwtService(SECRET, 60000L);
        String token = service.generateToken("alice");
        assertNotNull(token);
        assertEquals("alice", service.extractUsername(token));
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService service = new JwtService(SECRET, -1000L);
        String token = service.generateToken("alice");
        assertThrows(JwtException.class, () -> service.extractUsername(token));
    }

    @Test
    void tokenSignedWithDifferentSecretIsRejected() {
        JwtService other = new JwtService("another-secret-key-that-is-long-enough-abcdef", 60000L);
        JwtService service = new JwtService(SECRET, 60000L);
        String token = other.generateToken("alice");
        assertThrows(JwtException.class, () -> service.extractUsername(token));
    }

    @Test
    void garbageTokenIsRejected() {
        JwtService service = new JwtService(SECRET, 60000L);
        assertThrows(JwtException.class, () -> service.extractUsername("not.a.jwt"));
    }
}
