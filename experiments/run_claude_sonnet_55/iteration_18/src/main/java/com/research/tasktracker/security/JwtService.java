package com.research.tasktracker.security;

import com.research.tasktracker.model.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Service
public class JwtService {

    private final SecretKey key;
    private final long expirationMs;

    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.expiration-ms}") long expirationMs) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
    }

    public String generateToken(String username) {
        return generateToken(username, Role.MEMBER);
    }

    public String generateToken(String username, Role role) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject(username)
                .claim("role", role.name())
                .issuedAt(new Date(now))
                .expiration(new Date(now + expirationMs))
                .signWith(key)
                .compact();
    }

    private Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * Returns the username in the token; throws a JwtException if invalid or expired.
     */
    public String extractUsername(String token) {
        return parse(token).getSubject();
    }

    /**
     * Returns the role name in the token (defaults to MEMBER when absent or unknown).
     */
    public String extractRole(String token) {
        String role = parse(token).get("role", String.class);
        if (role == null) {
            return Role.MEMBER.name();
        }
        try {
            return Role.valueOf(role).name();
        } catch (IllegalArgumentException e) {
            return Role.MEMBER.name();
        }
    }
}
