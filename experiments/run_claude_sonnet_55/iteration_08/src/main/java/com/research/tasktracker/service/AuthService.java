package com.research.tasktracker.service;

import com.research.tasktracker.dto.AuthResponse;
import com.research.tasktracker.dto.LoginRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.security.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;
    private final List<String> adminUsernames = new ArrayList<>();

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       JwtService jwtService, AuditService auditService,
                       @Value("${app.rbac.admin-usernames:}") String adminUsernamesCsv) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
        if (adminUsernamesCsv != null) {
            for (String name : adminUsernamesCsv.split(",")) {
                String trimmed = name.trim();
                if (!trimmed.isEmpty()) {
                    adminUsernames.add(trimmed);
                }
            }
        }
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new DuplicateResourceException("Username already taken: " + request.getUsername());
        }
        User user = new User();
        user.setUsername(request.getUsername());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRole(adminUsernames.contains(request.getUsername()) ? Role.ADMIN : Role.MEMBER);
        userRepository.save(user);
        auditService.recordAs(user.getUsername(), "User", user.getId(), "CREATE",
                "username=" + user.getUsername() + ", role=" + user.getRole());
        return new AuthResponse(jwtService.generateToken(user.getUsername(), user.getRole()),
                user.getUsername(), user.getRole().name());
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new InvalidCredentialsException("Invalid username or password"));
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new InvalidCredentialsException("Invalid username or password");
        }
        Role role = user.getRole() == null ? Role.MEMBER : user.getRole();
        return new AuthResponse(jwtService.generateToken(user.getUsername(), role),
                user.getUsername(), role.name());
    }
}
