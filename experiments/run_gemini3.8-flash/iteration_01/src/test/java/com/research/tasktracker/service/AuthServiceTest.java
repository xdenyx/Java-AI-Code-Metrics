package com.research.tasktracker.service;

import com.research.tasktracker.dto.AuthResponse;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
public class AuthServiceTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Test
    public void testRegisterHashesPassword() {
        RegisterRequest request = new RegisterRequest("hashuser", "hash@example.com", "myplainpassword");
        AuthResponse response = authService.register(request);

        assertNotNull(response.getToken());
        Optional<User> savedUser = userRepository.findByUsername("hashuser");
        assertTrue(savedUser.isPresent());
        assertNotEquals("myplainpassword", savedUser.get().getPassword());
        assertTrue(passwordEncoder.matches("myplainpassword", savedUser.get().getPassword()));
    }

    @Test
    public void testRegisterThrowsOnMissingUsernameAndEmail() {
        RegisterRequest request = new RegisterRequest("", "", "validpass");
        assertThrows(IllegalArgumentException.class, () -> authService.register(request));
    }

    @Test
    public void testTokenGenerationAndValidation() {
        String username = "jwt_test_user";
        String token = tokenProvider.generateToken(username);

        assertNotNull(token);
        assertTrue(tokenProvider.validateToken(token));
        assertEquals(username, tokenProvider.getUsernameFromToken(token));
    }

    @Test
    public void testTokenValidationInvalidToken() {
        assertFalse(tokenProvider.validateToken("this.is.an.invalid.token"));
    }
}
