package com.research.tasktracker.service;

import com.research.tasktracker.dto.AuthResponse;
import com.research.tasktracker.dto.LoginRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.exception.InvalidCredentialsException;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    @Test
    void registerHashesPasswordAndReturnsToken() {
        RegisterRequest request = new RegisterRequest("alice@example.com", "secret123");
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("hashed-password");
        when(jwtService.generateToken("alice@example.com")).thenReturn("jwt-token");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(1L);
            return user;
        });

        AuthResponse response = authService.register(request);

        assertEquals("jwt-token", response.getToken());
        assertEquals("Bearer", response.getTokenType());
        assertEquals("alice@example.com", response.getEmail());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertEquals("alice@example.com", captor.getValue().getEmail());
        assertEquals("hashed-password", captor.getValue().getPassword());
    }

    @Test
    void registerDefaultsToMemberRole() {
        RegisterRequest request = new RegisterRequest("member@example.com", "secret123");
        when(userRepository.existsByEmail("member@example.com")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("hashed");
        when(jwtService.generateToken("member@example.com")).thenReturn("tkn");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(2L);
            return user;
        });

        AuthResponse response = authService.register(request);

        assertEquals(Role.MEMBER, response.getRole());
    }

    @Test
    void registerWithAdminRoleAssignsAdmin() {
        RegisterRequest request = new RegisterRequest("admin@example.com", "secret123", Role.ADMIN);
        when(userRepository.existsByEmail("admin@example.com")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("hashed");
        when(jwtService.generateToken("admin@example.com")).thenReturn("tkn");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(3L);
            return user;
        });

        AuthResponse response = authService.register(request);

        assertEquals(Role.ADMIN, response.getRole());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertEquals(Role.ADMIN, captor.getValue().getRole());
    }

    @Test
    void registerThrowsWhenEmailAlreadyExists() {
        RegisterRequest request = new RegisterRequest("dup@example.com", "secret123");
        when(userRepository.existsByEmail("dup@example.com")).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> authService.register(request));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void loginSucceedsWithValidCredentials() {
        User user = new User();
        user.setId(2L);
        user.setEmail("bob@example.com");
        user.setPassword("stored-hash");
        user.setRole(Role.MEMBER);
        LoginRequest request = new LoginRequest("bob@example.com", "secret123");

        when(userRepository.findByEmail("bob@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("secret123", "stored-hash")).thenReturn(true);
        when(jwtService.generateToken("bob@example.com")).thenReturn("jwt-token");

        AuthResponse response = authService.login(request);

        assertEquals("jwt-token", response.getToken());
        assertEquals("bob@example.com", response.getEmail());
        assertEquals(Role.MEMBER, response.getRole());
    }

    @Test
    void loginReturnsAdminRoleForAdminUser() {
        User user = new User();
        user.setId(4L);
        user.setEmail("admin-login@example.com");
        user.setPassword("stored-hash");
        user.setRole(Role.ADMIN);
        LoginRequest request = new LoginRequest("admin-login@example.com", "secret123");

        when(userRepository.findByEmail("admin-login@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("secret123", "stored-hash")).thenReturn(true);
        when(jwtService.generateToken("admin-login@example.com")).thenReturn("jwt-token");

        AuthResponse response = authService.login(request);

        assertEquals(Role.ADMIN, response.getRole());
    }

    @Test
    void loginThrowsWhenPasswordDoesNotMatch() {
        User user = new User();
        user.setEmail("bob@example.com");
        user.setPassword("stored-hash");
        LoginRequest request = new LoginRequest("bob@example.com", "wrong");

        when(userRepository.findByEmail("bob@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "stored-hash")).thenReturn(false);

        assertThrows(InvalidCredentialsException.class, () -> authService.login(request));
    }

    @Test
    void loginThrowsWhenEmailUnknown() {
        LoginRequest request = new LoginRequest("ghost@example.com", "secret123");
        when(userRepository.findByEmail("ghost@example.com")).thenReturn(Optional.empty());

        assertThrows(InvalidCredentialsException.class, () -> authService.login(request));
    }
}
