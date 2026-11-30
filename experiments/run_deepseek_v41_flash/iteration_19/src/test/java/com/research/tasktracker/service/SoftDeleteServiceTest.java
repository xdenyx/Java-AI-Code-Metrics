package com.research.tasktracker.service;

import com.research.tasktracker.exception.ForbiddenOperationException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskCommentRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SoftDeleteServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private TaskCommentRepository commentRepository;

    @InjectMocks
    private ProjectService projectService;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void auth(String email, String authority) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(email, null,
                        AuthorityUtils.createAuthorityList(authority)));
    }

    @Test
    void restoreRequiresAdmin() {
        auth("user@example.com", "ROLE_MEMBER");

        assertThrows(ForbiddenOperationException.class, () -> projectService.restore(1L));
        verify(projectRepository, never()).restoreById(anyLong());
    }

    @Test
    void restoreUnknownProjectThrowsNotFound() {
        auth("admin@example.com", "ROLE_ADMIN");
        when(projectRepository.findByIdIncludingDeleted(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> projectService.restore(99L));
        verify(projectRepository, never()).restoreById(anyLong());
    }

    @Test
    void restoreInvokesNativeRestoreThenReloads() {
        auth("admin@example.com", "ROLE_ADMIN");
        Project deleted = new Project("Alpha", "d");
        deleted.setId(7L);
        when(projectRepository.findByIdIncludingDeleted(7L)).thenReturn(Optional.of(deleted));

        Project restored = new Project("Alpha", "d");
        restored.setId(7L);
        when(projectRepository.findById(7L)).thenReturn(Optional.of(restored));

        projectService.restore(7L);

        verify(projectRepository).restoreById(7L);
    }

    @Test
    void findAllIncludeDeletedRequiresAdmin() {
        auth("user@example.com", "ROLE_MEMBER");

        assertThrows(ForbiddenOperationException.class, () -> projectService.findAll(true));
    }

    @Test
    void findAllDefaultDoesNotRequireAdmin() {
        auth("user@example.com", "ROLE_MEMBER");
        when(projectRepository.findAll()).thenReturn(java.util.List.of());

        projectService.findAll(false);

        verify(projectRepository).findAll();
    }
}
