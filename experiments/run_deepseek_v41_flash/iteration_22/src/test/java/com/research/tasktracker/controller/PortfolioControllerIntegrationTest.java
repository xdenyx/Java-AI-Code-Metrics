package com.research.tasktracker.controller;

import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.WorkLog;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.WorkLogRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PortfolioControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private WorkLogRepository workLogRepository;

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    void emptyPortfolioReturnsZeros() throws Exception {
        mockMvc.perform(get("/api/portfolio/report"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProjects").value(0))
                .andExpect(jsonPath("$.totalTasks").value(0))
                .andExpect(jsonPath("$.projects.length()").value(0));
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    void portfolioAggregatesAcrossProjects() throws Exception {
        Project p1 = projectRepository.save(new Project("Alpha", "d"));
        Project p2 = projectRepository.save(new Project("Beta", "d"));

        Task done = new Task(p1, "Done task");
        done.setStatus(TaskStatus.DONE);
        done.setEstimatedHours(3.0);
        Task open = new Task(p1, "Open task");
        open.setStatus(TaskStatus.TODO);
        open.setEstimatedHours(2.0);
        open.setDueDate(LocalDate.now().minusDays(2));
        Task saved = taskRepository.save(open);
        taskRepository.save(done);

        Task betaTask = new Task(p2, "Beta task");
        betaTask.setStatus(TaskStatus.IN_PROGRESS);
        betaTask.setEstimatedHours(4.0);
        taskRepository.save(betaTask);

        WorkLog workLog = new WorkLog(saved, "dev@example.com", LocalDate.now(), 1.5, "work");
        workLogRepository.save(workLog);

        mockMvc.perform(get("/api/portfolio/report"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProjects").value(2))
                .andExpect(jsonPath("$.totalTasks").value(3))
                .andExpect(jsonPath("$.completedTasks").value(1))
                .andExpect(jsonPath("$.openTasks").value(2))
                .andExpect(jsonPath("$.overdueTasks").value(1))
                .andExpect(jsonPath("$.estimatedHours").value(9.0))
                .andExpect(jsonPath("$.loggedHours").value(1.5))
                .andExpect(jsonPath("$.projects.length()").value(2));
    }

    @Test
    @WithMockUser(username = "member@example.com", roles = "MEMBER")
    void memberCannotReadPortfolioReport() throws Exception {
        mockMvc.perform(get("/api/portfolio/report"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithAnonymousUser
    void anonymousCannotReadPortfolioReport() throws Exception {
        mockMvc.perform(get("/api/portfolio/report"))
                .andExpect(status().isUnauthorized());
    }
}
