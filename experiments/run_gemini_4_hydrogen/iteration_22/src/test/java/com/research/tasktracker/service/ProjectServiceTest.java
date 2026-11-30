package com.research.tasktracker.service;

import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.repository.ProjectRepository;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @InjectMocks
    private ProjectService projectService;

    @Test
    void createProject_shouldSaveAndReturnResponse() {
        ProjectRequest request = new ProjectRequest("Alpha", "First project");
        Project saved = new Project("Alpha", "First project");
        saved.setId(1L);
        saved.setCreatedAt(LocalDateTime.now());

        when(projectRepository.save(any(Project.class))).thenReturn(saved);

        ProjectResponse response = projectService.createProject(request);

        assertNotNull(response);
        assertEquals(1L, response.getId());
        assertEquals("Alpha", response.getName());
        assertEquals("First project", response.getDescription());
        verify(projectRepository).save(any(Project.class));
    }

    @Test
    void getAllProjects_shouldReturnList() {
        Project p1 = new Project("P1", "D1");
        p1.setId(1L);
        Project p2 = new Project("P2", "D2");
        p2.setId(2L);

        when(projectRepository.findAll()).thenReturn(Arrays.asList(p1, p2));

        List<ProjectResponse> results = projectService.getAllProjects();

        assertEquals(2, results.size());
        assertEquals("P1", results.get(0).getName());
        assertEquals("P2", results.get(1).getName());
    }

    @Test
    void getProjectById_whenMissing_shouldThrowNotFound() {
        when(projectRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> projectService.getProjectById(99L));
    }

    @Test
    void updateProject_shouldUpdateFields() {
        Project existing = new Project("Old", "Old Desc");
        existing.setId(1L);
        ProjectRequest request = new ProjectRequest("New", "New Desc");

        when(projectRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(projectRepository.save(existing)).thenReturn(existing);

        ProjectResponse response = projectService.updateProject(1L, request);

        assertEquals("New", response.getName());
        assertEquals("New Desc", response.getDescription());
    }

    @Test
    void deleteProject_shouldDeleteEntity() {
        Project existing = new Project("DeleteMe", "Desc");
        existing.setId(1L);
        when(projectRepository.findById(1L)).thenReturn(Optional.of(existing));

        projectService.deleteProject(1L);

        verify(projectRepository).delete(existing);
    }
}
