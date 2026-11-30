package com.research.tasktracker.controller;

import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMembership;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.WorkLog;
import com.research.tasktracker.repository.ProjectMembershipRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.WorkLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "analyst@example.com", roles = "MEMBER")
class AnalyticsControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private WorkLogRepository workLogRepository;

    @Autowired
    private ProjectMembershipRepository membershipRepository;

    private Project project;

    @BeforeEach
    void setUp() {
        project = projectRepository.save(new Project("Analytics Project", "desc"));
        ProjectMembership membership = new ProjectMembership();
        membership.setProject(project);
        membership.setUserEmail("analyst@example.com");
        membership.setRole(ProjectRole.OWNER);
        membershipRepository.save(membership);
    }

    @Test
    void velocityReturnsAveragesForCompletedSprints() throws Exception {
        Sprint completed = new Sprint(project, "Sprint C");
        completed.setStatus(SprintStatus.COMPLETED);
        sprintRepository.save(completed);

        Task done = taskRepository.save(newTask("Done task", TaskStatus.DONE, null, null));
        done.setSprint(completed);
        taskRepository.save(done);
        Task todo = taskRepository.save(newTask("Todo task", TaskStatus.TODO, null, null));
        todo.setSprint(completed);
        taskRepository.save(todo);

        mockMvc.perform(get("/api/projects/" + project.getId() + "/analytics/velocity"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(project.getId()))
                .andExpect(jsonPath("$.completedSprints").value(1))
                .andExpect(jsonPath("$.totalCompletedTasks").value(1))
                .andExpect(jsonPath("$.sprintVelocities.length()").value(1))
                .andExpect(jsonPath("$.sprintVelocities[0].completedTasks").value(1))
                .andExpect(jsonPath("$.sprintVelocities[0].totalTasks").value(2));
    }

    @Test
    void velocityWithNoCompletedSprintsReturnsZero() throws Exception {
        mockMvc.perform(get("/api/projects/" + project.getId() + "/analytics/velocity"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedSprints").value(0))
                .andExpect(jsonPath("$.averageVelocity").value(0.0))
                .andExpect(jsonPath("$.sprintVelocities.length()").value(0));
    }

    @Test
    void velocityUnknownProjectReturns404() throws Exception {
        mockMvc.perform(get("/api/projects/999999/analytics/velocity"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void velocityNonMemberReturns403() throws Exception {
        mockMvc.perform(get("/api/projects/" + project.getId() + "/analytics/velocity")
                        .with(user("outsider@example.com").roles("MEMBER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @WithAnonymousUser
    void velocityAnonymousReturns401() throws Exception {
        mockMvc.perform(get("/api/projects/1/analytics/velocity"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void burndownReturnsDailyPoints() throws Exception {
        Sprint sprint = new Sprint(project, "Burndown Sprint");
        sprint.setStatus(SprintStatus.ACTIVE);
        sprint.setStartDate(LocalDate.of(2025, 1, 1));
        sprint.setEndDate(LocalDate.of(2025, 1, 3));
        Sprint saved = sprintRepository.save(sprint);

        Task t1 = taskRepository.save(newTask("T1", TaskStatus.TODO, null, null));
        t1.setSprint(saved);
        taskRepository.save(t1);
        Task t2 = taskRepository.save(newTask("T2", TaskStatus.TODO, null, null));
        t2.setSprint(saved);
        taskRepository.save(t2);
        Task t3 = taskRepository.save(newTask("T3", TaskStatus.DONE, null, null));
        t3.setSprint(saved);
        t3.setCompletedAt(LocalDateTime.of(2025, 1, 2, 10, 0));
        taskRepository.save(t3);

        mockMvc.perform(get("/api/sprints/" + saved.getId() + "/analytics/burndown"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId").value(saved.getId()))
                .andExpect(jsonPath("$.totalTasks").value(3))
                .andExpect(jsonPath("$.points.length()").value(3))
                .andExpect(jsonPath("$.points[0].actualRemaining").value(3))
                .andExpect(jsonPath("$.points[0].idealRemaining").value(3))
                .andExpect(jsonPath("$.points[1].actualRemaining").value(2))
                .andExpect(jsonPath("$.points[2].idealRemaining").value(0));
    }

    @Test
    void burndownUnknownSprintReturns404() throws Exception {
        mockMvc.perform(get("/api/sprints/999999/analytics/burndown"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void burndownNonMemberReturns403() throws Exception {
        Sprint sprint = new Sprint(project, "S");
        sprint.setStartDate(LocalDate.of(2025, 1, 1));
        sprint.setEndDate(LocalDate.of(2025, 1, 2));
        Sprint saved = sprintRepository.save(sprint);

        mockMvc.perform(get("/api/sprints/" + saved.getId() + "/analytics/burndown")
                        .with(user("outsider@example.com").roles("MEMBER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void leadTimeAveragesCompletedTasks() throws Exception {
        Task t1 = newTask("L1", TaskStatus.DONE, null, null);
        t1.setCreatedAt(LocalDateTime.of(2025, 1, 1, 0, 0));
        t1.setCompletedAt(LocalDateTime.of(2025, 1, 2, 12, 0));
        taskRepository.save(t1);
        Task t2 = newTask("L2", TaskStatus.DONE, null, null);
        t2.setCreatedAt(LocalDateTime.of(2025, 1, 1, 0, 0));
        t2.setCompletedAt(LocalDateTime.of(2025, 1, 3, 0, 0));
        taskRepository.save(t2);
        taskRepository.save(newTask("L3", TaskStatus.TODO, null, null));

        mockMvc.perform(get("/api/projects/" + project.getId() + "/analytics/lead-time"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(project.getId()))
                .andExpect(jsonPath("$.completedTaskCount").value(2))
                .andExpect(jsonPath("$.averageLeadTimeHours").value(42.0))
                .andExpect(jsonPath("$.minLeadTimeHours").value(36.0))
                .andExpect(jsonPath("$.maxLeadTimeHours").value(48.0));
    }

    @Test
    void leadTimeUnknownProjectReturns404() throws Exception {
        mockMvc.perform(get("/api/projects/999999/analytics/lead-time"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void leadTimeNonMemberReturns403() throws Exception {
        mockMvc.perform(get("/api/projects/" + project.getId() + "/analytics/lead-time")
                        .with(user("outsider@example.com").roles("MEMBER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void workloadReturnsPerAssigneeBreakdown() throws Exception {
        Task t1 = newTask("Alice work", TaskStatus.TODO, "alice@example.com", 4.0);
        taskRepository.save(t1);
        Task t2 = newTask("Bob work", TaskStatus.DONE, "bob@example.com", 3.0);
        taskRepository.save(t2);

        WorkLog workLog = new WorkLog(t1, "alice@example.com", LocalDate.now(), 2.0, "worked");
        workLogRepository.save(workLog);

        mockMvc.perform(get("/api/projects/" + project.getId() + "/analytics/workload"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(project.getId()))
                .andExpect(jsonPath("$.totalTasks").value(2))
                .andExpect(jsonPath("$.entries.length()").value(2))
                .andExpect(jsonPath("$.entries[0].assigneeEmail").value("alice@example.com"))
                .andExpect(jsonPath("$.entries[0].taskCount").value(1))
                .andExpect(jsonPath("$.entries[0].openTaskCount").value(1))
                .andExpect(jsonPath("$.entries[0].estimatedHours").value(4.0))
                .andExpect(jsonPath("$.entries[0].loggedHours").value(2.0))
                .andExpect(jsonPath("$.entries[1].assigneeEmail").value("bob@example.com"))
                .andExpect(jsonPath("$.entries[1].openTaskCount").value(0));
    }

    @Test
    void workloadUnknownProjectReturns404() throws Exception {
        mockMvc.perform(get("/api/projects/999999/analytics/workload"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void workloadNonMemberReturns403() throws Exception {
        mockMvc.perform(get("/api/projects/" + project.getId() + "/analytics/workload")
                        .with(user("outsider@example.com").roles("MEMBER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    private Task newTask(String title, TaskStatus status, String assignee, Double estimatedHours) {
        Task task = new Task(project, title);
        task.setStatus(status);
        task.setAssigneeEmail(assignee);
        task.setEstimatedHours(estimatedHours);
        return task;
    }
}
