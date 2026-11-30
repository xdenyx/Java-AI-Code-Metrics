package com.research.tasktracker.service;

import com.research.tasktracker.dto.UserResponse;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final AuditService auditService;

    public UserService(UserRepository userRepository, AuditService auditService) {
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional
    public UserResponse updateRole(String username, Role role) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
        Role previous = user.getRole();
        user.setRole(role);
        userRepository.save(user);
        auditService.record("User", user.getId(), "ROLE_CHANGE",
                "username=" + username + ", " + previous + "->" + role);
        return new UserResponse(user.getUsername(), user.getRole().name());
    }
}
