package com.research.tasktracker.service;

import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.security.JwtService;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EntityAuditLoggingTest {

    @Mock
    private AuditLogService auditLogService;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private AuthenticationManager authenticationManager;

    @Test
    void projectService_createUpdateDelete_shouldRecordAuditLogs() {
        ProjectService projectService = new ProjectService(projectRepository, auditLogService);
        Project created = new Project("Alpha", "Initial");
        created.setId(10L);

        when(projectRepository.save(any(Project.class))).thenReturn(created);
        when(projectRepository.findById(10L)).thenReturn(Optional.of(created));

        projectService.createProject(new ProjectRequest("Alpha", "Initial"));
        verify(auditLogService).record(eq("Project"), eq(10L), eq(AuditAction.CREATE), contains("Alpha"));

        projectService.updateProject(10L, new ProjectRequest("Alpha v2", "Updated"));
        verify(auditLogService).record(eq("Project"), eq(10L), eq(AuditAction.UPDATE), contains("Alpha v2"));

        projectService.deleteProject(10L);
        verify(auditLogService).record(eq("Project"), eq(10L), eq(AuditAction.DELETE), contains("Alpha v2"));
    }

    @Test
    void taskService_createUpdateAssignDelete_shouldRecordAuditLogs() {
        ProjectService projectService = new ProjectService(projectRepository, auditLogService);
        TaskService taskService = new TaskService(taskRepository, projectService, auditLogService);

        Project project = new Project("Proj", "Desc");
        project.setId(1L);
        LocalDate dueDate = LocalDate.of(2025, 12, 1);
        Task task = new Task(project, "Build API", "Details", TaskStatus.TODO, dueDate, null);
        task.setId(20L);

        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(taskRepository.save(any(Task.class))).thenReturn(task);
        when(taskRepository.findById(20L)).thenReturn(Optional.of(task));

        taskService.createTask(1L, new TaskRequest("Build API", "Details", TaskStatus.TODO, dueDate, null));
        verify(auditLogService).record(eq("Task"), eq(20L), eq(AuditAction.CREATE), contains("Build API"));

        taskService.assignTask(20L, "dev@team.com");
        verify(auditLogService).record(eq("Task"), eq(20L), eq(AuditAction.UPDATE), contains("dev@team.com"));

        taskService.updateTask(20L, new TaskRequest("Build API v2", "Details", TaskStatus.DONE, dueDate, "dev@team.com"));
        verify(auditLogService).record(eq("Task"), eq(20L), eq(AuditAction.UPDATE), contains("Build API v2"));

        taskService.deleteTask(20L);
        verify(auditLogService).record(eq("Task"), eq(20L), eq(AuditAction.DELETE), contains("Build API v2"));
    }

    @Test
    void userAndAuthService_registerAndUpdateRole_shouldRecordAuditLogs() {
        AuthService authService = new AuthService(userRepository, passwordEncoder, jwtService, authenticationManager, auditLogService);
        UserService userService = new UserService(userRepository, auditLogService);

        User user = new User("Alice", "alice@team.com", "hashed", Role.MEMBER);
        user.setId(30L);

        when(userRepository.existsByEmailIgnoreCase("alice@team.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenReturn(user);
        when(jwtService.generateToken(any(UserDetails.class))).thenReturn("jwt");
        when(userRepository.findById(30L)).thenReturn(Optional.of(user));

        authService.register(new RegisterRequest("Alice", "alice@team.com", "password123"));
        verify(auditLogService).record(
                eq("User"),
                eq(30L),
                eq(AuditAction.CREATE),
                eq("alice@team.com"),
                eq("ROLE_MEMBER"),
                contains("alice@team.com")
        );

        userService.updateUserRole(30L, Role.ADMIN);
        verify(auditLogService).record(eq("User"), eq(30L), eq(AuditAction.UPDATE), contains("ADMIN"));
    }
}
