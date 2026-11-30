package com.research.tasktracker;

import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMember;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.ProjectMemberRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AnalyticsApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private ProjectMemberRepository memberRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    private Project project;
    private Project other;

    private final RequestPostProcessor alice = user("alice").roles("MEMBER");

    @BeforeEach
    void setUp() {
        memberRepository.deleteAll();
        taskRepository.deleteAll();
        sprintRepository.deleteAll();
        projectRepository.deleteAll();
        auditLogRepository.deleteAll();
        project = saveProject("P1");
        other = saveProject("P2");
    }

    private Project saveProject(String name) {
        Project p = new Project();
        p.setName(name);
        return projectRepository.save(p);
    }

    private Sprint saveSprint(Project p, SprintStatus st, LocalDate start, LocalDate end) {
        Sprint s = new Sprint();
        s.setProjectId(p.getId());
        s.setName("Sprint");
        s.setStatus(st);
        s.setStartDate(start);
        s.setEndDate(end);
        s.setCreatedAt(LocalDateTime.now());
        return sprintRepository.save(s);
    }

    private Task saveTask(Project p, TaskStatus st, String assignee, Long sprintId,
                          LocalDateTime created, LocalDateTime completed, Double est) {
        Task t = new Task();
        t.setProject(p);
        t.setTitle("T");
        t.setStatus(st);
        t.setAssigneeEmail(assignee);
        t.setSprintId(sprintId);
        t.setEstimatedHours(est);
        if (created != null) {
            t.setCreatedAt(created);
        }
        t.setCompletedAt(completed);
        return taskRepository.save(t);
    }

    private String base(Project p) {
        return "/api/projects/" + p.getId() + "/analytics";
    }

    @Test
    void velocityReportsCompletedSprints() throws Exception {
        Sprint s = saveSprint(project, SprintStatus.COMPLETED, LocalDate.now().minusDays(20), LocalDate.now().minusDays(6));
        saveSprint(project, SprintStatus.ACTIVE, LocalDate.now().minusDays(5), LocalDate.now().plusDays(5));
        saveTask(project, TaskStatus.DONE, null, s.getId(), null, null, null);
        saveTask(project, TaskStatus.DONE, null, s.getId(), null, null, null);
        saveTask(project, TaskStatus.DONE, null, s.getId(), null, null, null);
        mockMvc.perform(get(base(project) + "/velocity").with(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedSprintCount").value(1))
                .andExpect(jsonPath("$.averageVelocity").value(3.0))
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.sprints[0].completedTasks").value(3));
    }

    @Test
    void burndownReturnsDailyPoints() throws Exception {
        LocalDate today = LocalDate.now();
        Sprint s = saveSprint(project, SprintStatus.ACTIVE, today.minusDays(4), today.plusDays(5));
        saveTask(project, TaskStatus.DONE, null, s.getId(), null, today.minusDays(2).atTime(12, 0), null);
        saveTask(project, TaskStatus.DONE, null, s.getId(), null, today.minusDays(1).atTime(12, 0), null);
        saveTask(project, TaskStatus.IN_PROGRESS, null, s.getId(), null, null, null);
        mockMvc.perform(get(base(project) + "/sprints/" + s.getId() + "/burndown").with(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTasks").value(3))
                .andExpect(jsonPath("$.points", hasSize(5)))
                .andExpect(jsonPath("$.points[0].remaining").value(3))
                .andExpect(jsonPath("$.points[0].ideal").value(3.0))
                .andExpect(jsonPath("$.points[2].remaining").value(2))
                .andExpect(jsonPath("$.points[4].remaining").value(1));
    }

    @Test
    void burndownErrors() throws Exception {
        Sprint foreign = saveSprint(other, SprintStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusDays(3));
        mockMvc.perform(get(base(project) + "/sprints/" + foreign.getId() + "/burndown").with(alice))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(base(project) + "/sprints/99999/burndown").with(alice))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(base(project) + "/sprints/abc/burndown").with(alice))
                .andExpect(status().isBadRequest());
    }

    @Test
    void leadTimeAverage() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        saveTask(project, TaskStatus.DONE, null, null, now.minusHours(10), now.minusHours(4), null);
        saveTask(project, TaskStatus.DONE, null, null, now.minusHours(4), now.minusHours(2), null);
        saveTask(project, TaskStatus.TODO, null, null, now.minusHours(30), null, null);
        mockMvc.perform(get(base(project) + "/lead-time").with(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sampleSize").value(2))
                .andExpect(jsonPath("$.averageHours").value(4.0))
                .andExpect(jsonPath("$.minHours").value(2.0))
                .andExpect(jsonPath("$.maxHours").value(6.0));
    }

    @Test
    void leadTimeEmptyProject() throws Exception {
        mockMvc.perform(get(base(project) + "/lead-time").with(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sampleSize").value(0))
                .andExpect(jsonPath("$.averageHours").value(0.0));
    }

    @Test
    void workloadPerAssignee() throws Exception {
        saveTask(project, TaskStatus.TODO, "a@x.com", null, null, null, 2.0);
        saveTask(project, TaskStatus.IN_PROGRESS, "a@x.com", null, null, null, 3.0);
        saveTask(project, TaskStatus.DONE, "b@x.com", null, null, null, 4.0);
        saveTask(project, TaskStatus.TODO, null, null, null, null, null);
        saveTask(other, TaskStatus.TODO, "z@x.com", null, null, null, null);
        mockMvc.perform(get(base(project) + "/workload").with(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].assignee").value("a@x.com"))
                .andExpect(jsonPath("$[0].openTasks").value(2))
                .andExpect(jsonPath("$[0].remainingEstimatedHours").value(5.0));
    }

    @Test
    void missingProjectIs404() throws Exception {
        mockMvc.perform(get("/api/projects/99999/analytics/velocity").with(alice)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/projects/99999/analytics/lead-time").with(alice)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/projects/99999/analytics/workload").with(alice)).andExpect(status().isNotFound());
    }

    @Test
    void nonMemberIsForbidden() throws Exception {
        memberRepository.save(new ProjectMember(project.getId(), "owner", ProjectRole.OWNER));
        mockMvc.perform(get(base(project) + "/velocity").with(alice)).andExpect(status().isForbidden());
        mockMvc.perform(get(base(project) + "/workload").with(alice)).andExpect(status().isForbidden());
        mockMvc.perform(get(base(project) + "/velocity").with(user("owner").roles("MEMBER")))
                .andExpect(status().isOk());
    }

    @Test
    void anonymousIs401() throws Exception {
        mockMvc.perform(get(base(project) + "/velocity")).andExpect(status().isUnauthorized());
    }
}