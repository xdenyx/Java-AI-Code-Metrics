package com.research.tasktracker.security;

import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    private static final String TEST_SECRET =
            "dGhpcy1pcy1hLXZlcnktc2VjdXJlLTI1Ni1iaXQtc2VjcmV0LWtleS1mb3ItdGFzay10cmFja2VyLWFwcA==";

    @Test
    void generateAndValidateToken_shouldSucceedForMatchingUser() {
        JwtService jwtService = new JwtService(TEST_SECRET, 3600000L);
        UserDetails userDetails = new User(
                "alice@example.com",
                "encodedPass",
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER"))
        );

        String token = jwtService.generateToken(userDetails);

        assertNotNull(token);
        assertEquals("alice@example.com", jwtService.extractUsername(token));
        assertTrue(jwtService.isTokenValid(token, userDetails));
    }

    @Test
    void isTokenValid_whenDifferentUser_shouldReturnFalse() {
        JwtService jwtService = new JwtService(TEST_SECRET, 3600000L);
        UserDetails alice = new User(
                "alice@example.com",
                "encodedPass",
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER"))
        );
        UserDetails bob = new User(
                "bob@example.com",
                "encodedPass",
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER"))
        );

        String token = jwtService.generateToken(alice);

        assertFalse(jwtService.isTokenValid(token, bob));
    }

    @Test
    void isTokenValid_whenTokenExpired_shouldReturnFalse() {
        JwtService jwtService = new JwtService(TEST_SECRET, -1000L);
        UserDetails userDetails = new User(
                "alice@example.com",
                "encodedPass",
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER"))
        );

        String expiredToken = jwtService.generateToken(userDetails);

        assertFalse(jwtService.isTokenValid(expiredToken, userDetails));
    }

    @Test
    void isTokenValid_whenTokenMalformed_shouldReturnFalse() {
        JwtService jwtService = new JwtService(TEST_SECRET, 3600000L);
        UserDetails userDetails = new User(
                "alice@example.com",
                "encodedPass",
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER"))
        );

        assertFalse(jwtService.isTokenValid("not.a.valid.jwt", userDetails));
    }
}
