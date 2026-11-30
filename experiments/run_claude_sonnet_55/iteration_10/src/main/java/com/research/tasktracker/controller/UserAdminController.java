package com.research.tasktracker.controller;

import com.research.tasktracker.dto.RoleUpdateRequest;
import com.research.tasktracker.dto.UserResponse;
import com.research.tasktracker.service.UserService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/users")
public class UserAdminController {

    private final UserService userService;

    public UserAdminController(UserService userService) {
        this.userService = userService;
    }

    @PutMapping("/{username}/role")
    public UserResponse updateRole(@PathVariable String username,
                                   @Valid @RequestBody RoleUpdateRequest request) {
        return userService.updateRole(username, request.getRole());
    }
}
