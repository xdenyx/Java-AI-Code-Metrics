package com.research.tasktracker;

import com.research.tasktracker.model.Role;
import com.research.tasktracker.security.JwtService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JwtRoleTest {

    private static final String SECRET = "unit-test-secret-key-that-is-long-enough-123456";

    @Test
    void adminRoleRoundTrips() {
        JwtService service = new JwtService(SECRET, 60000L);
        String token = service.generateToken("alice", Role.ADMIN);
        assertEquals("ADMIN", service.extractRole(token));
        assertEquals("alice", service.extractUsername(token));
    }

    @Test
    void defaultTokenHasMemberRole() {
        JwtService service = new JwtService(SECRET, 60000L);
        assertEquals("MEMBER", service.extractRole(service.generateToken("bob")));
    }
}
