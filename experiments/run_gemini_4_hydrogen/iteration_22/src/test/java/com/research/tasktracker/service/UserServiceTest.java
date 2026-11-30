package com.research.tasktracker.service;

import com.research.tasktracker.dto.UserResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserService userService;

    @Test
    void getAllUsers_shouldReturnAllUsers() {
        User admin = new User("Admin", "admin@team.com", "pw", Role.ADMIN);
        admin.setId(1L);
        admin.setCreatedAt(LocalDateTime.now());
        User member = new User("Member", "member@team.com", "pw", Role.MEMBER);
        member.setId(2L);
        member.setCreatedAt(LocalDateTime.now());

        when(userRepository.findAll()).thenReturn(Arrays.asList(admin, member));

        List<UserResponse> results = userService.getAllUsers();

        assertEquals(2, results.size());
        assertEquals(Role.ADMIN, results.get(0).getRole());
        assertEquals(Role.MEMBER, results.get(1).getRole());
    }

    @Test
    void getUserById_whenMissing_shouldThrowResourceNotFoundException() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> userService.getUserById(99L));
    }

    @Test
    void updateUserRole_shouldUpdateRoleAndSave() {
        User member = new User("Member", "member@team.com", "pw", Role.MEMBER);
        member.setId(2L);
        when(userRepository.findById(2L)).thenReturn(Optional.of(member));
        when(userRepository.save(member)).thenReturn(member);

        UserResponse updated = userService.updateUserRole(2L, Role.ADMIN);

        assertEquals(Role.ADMIN, updated.getRole());
        verify(userRepository).save(member);
    }

    @Test
    void updateUserRole_whenMissingUser_shouldThrowResourceNotFoundException() {
        when(userRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> userService.updateUserRole(404L, Role.ADMIN));
    }
}
