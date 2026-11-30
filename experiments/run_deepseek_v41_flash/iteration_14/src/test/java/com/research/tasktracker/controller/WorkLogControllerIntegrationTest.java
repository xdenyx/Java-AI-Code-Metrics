package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.WorkLogRequest;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.WorkLog;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.WorkLogRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "worker@example.com", roles = "MEMBER")
class WorkLogControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private WorkLogRepository workLogRepository;

    private Project createProject(String name) {
        return projectRepository.save(new Project(name, name + " description"));
    }

    private Task createTask(Project project, String title) {
        return taskRepository.save(new Task(project, title));
    }

    private WorkLog seedWorkLog(Task task, String author, double hours) {
        WorkLog workLog = new WorkLog();
        workLog.setTask(task);
        workLog.setAuthorEmail(author);
        workLog.setLoggedDate(LocalDate.now());
        workLog.setHours(hours);
        workLog.setDescription("seed");
        return workLogRepository.save(workLog);
    }

    @Test
    void createWorkLogReturnsCreated() throws Exception {
        Project project = createProject("Log Project");
        Task task = createTask(project, "Log Task");

        WorkLogRequest request = new WorkLogRequest(LocalDate.now(), 3.5, "worked on it");

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/worklogs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.taskId").value(task.getId()))
                .andExpect(jsonPath("$.authorEmail").value("worker@example.com"))
                .andExpect(jsonPath("$.hours").value(3.5))
                .andExpect(jsonPath("$.description").value("worked on it"));
    }

    @Test
    void createWorkLogWithZeroHoursReturnsBadRequest() throws Exception {
        Project project = createProject("Zero Hours");
        Task task = createTask(project, "Task");

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/worklogs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new WorkLogRequest(LocalDate.now(), 0.0, "none"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void createWorkLogWithTooManyHoursReturnsBadRequest() throws Exception {
        Project project = createProject("Too Many Hours");
        Task task = createTask(project, "Task");

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/worklogs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new WorkLogRequest(LocalDate.now(), 25.0, "too much"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void createWorkLogWithFutureDateReturnsBadRequest() throws Exception {
        Project project = createProject("Future Date");
        Task task = createTask(project, "Task");

        mockMvc.perform(post("/api/tasks/" + task.getId() + "/worklogs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new WorkLogRequest(LocalDate.now().plusDays(2), 1.0, "future"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void createWorkLogForUnknownTaskReturnsNotFound() throws Exception {
        mockMvc.perform(post("/api/tasks/999999/worklogs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new WorkLogRequest(LocalDate.now(), 1.0, "x"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void listWorkLogsReturnsEntries() throws Exception {
        Project project = createProject("List Project");
        Task task = createTask(project, "Task");
        seedWorkLog(task, "worker@example.com", 1.0);
        seedWorkLog(task, "worker@example.com", 2.0);

        mockMvc.perform(get("/api/tasks/" + task.getId() + "/worklogs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void listWorkLogsForUnknownTaskReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/tasks/999999/worklogs"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void getWorkLogByIdReturnsEntry() throws Exception {
        Project project = createProject("Get Project");
        Task task = createTask(project, "Task");
        WorkLog workLog = seedWorkLog(task, "worker@example.com", 2.5);

        mockMvc.perform(get("/api/worklogs/" + workLog.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(workLog.getId()))
                .andExpect(jsonPath("$.hours").value(2.5));
    }

    @Test
    void getUnknownWorkLogReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/worklogs/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void updateByAuthorSucceeds() throws Exception {
        Project project = createProject("Update Project");
        Task task = createTask(project, "Task");
        WorkLog workLog = seedWorkLog(task, "worker@example.com", 1.0);

        mockMvc.perform(put("/api/worklogs/" + workLog.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new WorkLogRequest(LocalDate.now(), 4.0, "updated"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hours").value(4.0))
                .andExpect(jsonPath("$.description").value("updated"));
    }

    @Test
    void updateByOtherUserReturnsForbidden() throws Exception {
        Project project = createProject("Update Other");
        Task task = createTask(project, "Task");
        WorkLog workLog = seedWorkLog(task, "worker@example.com", 1.0);

        mockMvc.perform(put("/api/worklogs/" + workLog.getId())
                        .with(user("other@example.com").roles("MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new WorkLogRequest(LocalDate.now(), 2.0, "hacked"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void updateByAdminSucceeds() throws Exception {
        Project project = createProject("Update Admin");
        Task task = createTask(project, "Task");
        WorkLog workLog = seedWorkLog(task, "worker@example.com", 1.0);

        mockMvc.perform(put("/api/worklogs/" + workLog.getId())
                        .with(user("admin@example.com").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new WorkLogRequest(LocalDate.now(), 5.0, "admin edit"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hours").value(5.0));
    }

    @Test
    void updateUnknownWorkLogReturnsNotFound() throws Exception {
        mockMvc.perform(put("/api/worklogs/999999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new WorkLogRequest(LocalDate.now(), 1.0, "x"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void deleteByAuthorReturnsNoContent() throws Exception {
        Project project = createProject("Delete Project");
        Task task = createTask(project, "Task");
        WorkLog workLog = seedWorkLog(task, "worker@example.com", 1.0);

        mockMvc.perform(delete("/api/worklogs/" + workLog.getId()))
                .andExpect(status().isNoContent());

        assertFalse(workLogRepository.findById(workLog.getId()).isPresent());
    }

    @Test
    void deleteByOtherUserReturnsForbidden() throws Exception {
        Project project = createProject("Delete Other");
        Task task = createTask(project, "Task");
        WorkLog workLog = seedWorkLog(task, "worker@example.com", 1.0);

        mockMvc.perform(delete("/api/worklogs/" + workLog.getId())
                        .with(user("other@example.com").roles("MEMBER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        assertTrue(workLogRepository.findById(workLog.getId()).isPresent());
    }

    @Test
    void deleteByAdminReturnsNoContent() throws Exception {
        Project project = createProject("Delete Admin");
        Task task = createTask(project, "Task");
        WorkLog workLog = seedWorkLog(task, "worker@example.com", 1.0);

        mockMvc.perform(delete("/api/worklogs/" + workLog.getId())
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteUnknownWorkLogReturnsNotFound() throws Exception {
        mockMvc.perform(delete("/api/worklogs/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void taskTimeSummaryComputesEstimateVersusLogged() throws Exception {
        Project project = createProject("Summary Project");
        Task task = new Task(project, "Summary Task");
        task.setEstimatedHours(8.0);
        Task saved = taskRepository.save(task);
        seedWorkLog(saved, "worker@example.com", 3.0);
        seedWorkLog(saved, "worker@example.com", 2.5);

        mockMvc.perform(get("/api/tasks/" + saved.getId() + "/time-summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId").value(saved.getId()))
                .andExpect(jsonPath("$.estimatedHours").value(8.0))
                .andExpect(jsonPath("$.totalLoggedHours").value(5.5))
                .andExpect(jsonPath("$.remainingHours").value(2.5))
                .andExpect(jsonPath("$.overEstimate").value(false));
    }

    @Test
    void taskTimeSummaryFlagsOverEstimate() throws Exception {
        Project project = createProject("Over Project");
        Task task = new Task(project, "Over Task");
        task.setEstimatedHours(2.0);
        Task saved = taskRepository.save(task);
        seedWorkLog(saved, "worker@example.com", 3.0);

        mockMvc.perform(get("/api/tasks/" + saved.getId() + "/time-summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overEstimate").value(true))
                .andExpect(jsonPath("$.remainingHours").value(-1.0));
    }

    @Test
    void taskTimeSummaryUnknownTaskReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/tasks/999999/time-summary"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void projectTimeSummaryAggregatesTasks() throws Exception {
        Project project = createProject("Aggregate Project");
        Task t1 = new Task(project, "T1");
        t1.setEstimatedHours(5.0);
        Task s1 = taskRepository.save(t1);
        Task t2 = new Task(project, "T2");
        t2.setEstimatedHours(3.0);
        Task s2 = taskRepository.save(t2);
        seedWorkLog(s1, "worker@example.com", 4.0);
        seedWorkLog(s2, "worker@example.com", 2.0);

        mockMvc.perform(get("/api/projects/" + project.getId() + "/time-summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(project.getId()))
                .andExpect(jsonPath("$.estimatedHours").value(8.0))
                .andExpect(jsonPath("$.totalLoggedHours").value(6.0))
                .andExpect(jsonPath("$.remainingHours").value(2.0))
                .andExpect(jsonPath("$.overEstimate").value(false));
    }

    @Test
    void projectTimeSummaryUnknownProjectReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/projects/999999/time-summary"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @WithAnonymousUser
    void anonymousCannotCreateWorkLog() throws Exception {
        mockMvc.perform(post("/api/tasks/1/worklogs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new WorkLogRequest(LocalDate.now(), 1.0, "x"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithAnonymousUser
    void anonymousCannotReadWorkLogs() throws Exception {
        mockMvc.perform(get("/api/tasks/1/worklogs"))
                .andExpect(status().isUnauthorized());
    }
}
