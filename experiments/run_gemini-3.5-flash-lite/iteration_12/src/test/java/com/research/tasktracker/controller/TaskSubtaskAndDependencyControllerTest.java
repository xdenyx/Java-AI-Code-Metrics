package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.config.SecurityConfig;
import com.research.tasktracker.dto.AddBlockerRequest;
import com.research.tasktracker.dto.TaskDto;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.security.CustomUserDetailsService;
import com.research.tasktracker.security.JwtTokenProvider;
import com.research.tasktracker.service.TaskService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TaskController.class)
@Import(SecurityConfig.class)
class TaskSubtaskAndDependencyControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TaskService taskService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @WithMockUser(username = "user@research.com")
    void testCreateSubtaskSuccess() throws Exception {
        TaskDto dto = new TaskDto();
        dto.setTitle("Subtask 1");
        dto.setStatus(TaskStatus.TODO);
        dto.setPriority(TaskPriority.LOW);

        Project p = new Project("Project", "Desc");
        p.setId(1L);

        Task parent = new Task("Parent Task", "Desc", TaskStatus.TODO, null, null);
        parent.setId(10L);
        parent.setProject(p);

        Task subtask = new Task("Subtask 1", "Desc", TaskStatus.TODO, TaskPriority.LOW, null, null);
        subtask.setId(11L);
        subtask.setParentTask(parent);
        subtask.setProject(p);

        when(taskService.createSubtask(eq(10L), any(Task.class))).thenReturn(subtask);

        mockMvc.perform(post("/api/tasks/10/subtasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(11))
                .andExpect(jsonPath("$.parentTaskId").value(10))
                .andExpect(jsonPath("$.title").value("Subtask 1"));
    }

    @Test
    @WithMockUser(username = "user@research.com")
    void testAddBlockerSuccess() throws Exception {
        AddBlockerRequest req = new AddBlockerRequest(5L);

        Project p = new Project("Project", "Desc");
        p.setId(1L);

        Task blocker = new Task("Blocker Task", "Desc", TaskStatus.TODO, null, null);
        blocker.setId(5L);

        Task task = new Task("Target Task", "Desc", TaskStatus.TODO, null, null);
        task.setId(6L);
        task.getBlockers().add(blocker);

        when(taskService.addBlocker(eq(6L), eq(5L))).thenReturn(task);

        mockMvc.perform(post("/api/tasks/6/blockers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(6));
    }

    @Test
    @WithMockUser(username = "user@research.com")
    void testUpdateTaskBlockedBadRequest() throws Exception {
        TaskDto dto = new TaskDto();
        dto.setTitle("Target Task");
        dto.setStatus(TaskStatus.DONE);

        when(taskService.updateTask(eq(6L), any(Task.class)))
                .thenThrow(new IllegalStateException("Task cannot be marked as DONE because blocker task 'Blocker Task' (ID: 5) is not DONE"));

        mockMvc.perform(put("/api/tasks/6")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Task cannot be marked as DONE")));
    }
}
