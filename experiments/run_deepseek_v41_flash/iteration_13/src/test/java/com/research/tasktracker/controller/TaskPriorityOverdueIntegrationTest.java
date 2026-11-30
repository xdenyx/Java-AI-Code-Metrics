package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "priority@example.com", roles = "MEMBER")
class TaskPriorityOverdueIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    private Project createProject(String name) {
        return projectRepository.save(new Project(name, name + " description"));
    }

    @Test
    void createTaskWithExplicitPriorityReturnsPriority() throws Exception {
        Project project = createProject("Priority Project");
        TaskRequest request = new TaskRequest("Urgent release", "ship it", TaskStatus.TODO,
                TaskPriority.URGENT, LocalDate.now().plusDays(3));

        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priority").value("URGENT"))
                .andExpect(jsonPath("$.overdue").value(false));
    }

    @Test
    void createTaskWithoutPriorityDefaultsToMedium() throws Exception {
        Project project = createProject("Default Priority Project");
        TaskRequest request = new TaskRequest("Plain task", "desc", TaskStatus.TODO, null);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priority").value("MEDIUM"));
    }

    @Test
    void createTaskWithInvalidPriorityReturnsBadRequest() throws Exception {
        Project project = createProject("Bad Priority Project");
        String body = "{\"title\":\"Bad\",\"priority\":\"SUPER_HIGH\"}";

        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void createTaskForUnknownProjectReturnsNotFound() throws Exception {
        TaskRequest request = new TaskRequest("Ghost", "desc", TaskStatus.TODO, TaskPriority.HIGH, null);

        mockMvc.perform(post("/api/projects/999999/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void getTaskFlagsOverdueWhenDueDateIsInThePast() throws Exception {
        Project project = createProject("Overdue Flag Project");
        Task task = new Task(project, "Late task");
        task.setStatus(TaskStatus.IN_PROGRESS);
        task.setPriority(TaskPriority.HIGH);
        task.setDueDate(LocalDate.now().minusDays(4));
        Task saved = taskRepository.save(task);

        mockMvc.perform(get("/api/tasks/" + saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.overdue").value(true));
    }

    @Test
    void getTaskDoesNotFlagOverdueWhenTaskIsDone() throws Exception {
        Project project = createProject("Done Flag Project");
        Task task = new Task(project, "Finished task");
        task.setStatus(TaskStatus.DONE);
        task.setDueDate(LocalDate.now().minusDays(4));
        Task saved = taskRepository.save(task);

        mockMvc.perform(get("/api/tasks/" + saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overdue").value(false));
    }

    @Test
    void overdueEndpointReturnsOnlyOverdueTasks() throws Exception {
        Project project = createProject("Overdue Listing Project");

        Task overdue = new Task(project, "Late task");
        overdue.setStatus(TaskStatus.IN_PROGRESS);
        overdue.setDueDate(LocalDate.now().minusDays(3));
        taskRepository.save(overdue);

        Task done = new Task(project, "Done task");
        done.setStatus(TaskStatus.DONE);
        done.setDueDate(LocalDate.now().minusDays(3));
        taskRepository.save(done);

        Task future = new Task(project, "Future task");
        future.setStatus(TaskStatus.TODO);
        future.setDueDate(LocalDate.now().plusDays(5));
        taskRepository.save(future);

        taskRepository.flush();

        mockMvc.perform(get("/api/tasks/overdue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Late task"))
                .andExpect(jsonPath("$[0].overdue").value(true));
    }

    @Test
    void updateTaskWithPastDeadlineReturnsBadRequest() throws Exception {
        Project project = createProject("Shift Rejected Project");
        Task task = new Task(project, "Shift me");
        task.setStatus(TaskStatus.TODO);
        task.setDueDate(LocalDate.now().plusDays(10));
        Task saved = taskRepository.save(task);

        TaskRequest request = new TaskRequest("Shift me", "desc", TaskStatus.TODO, TaskPriority.LOW,
                LocalDate.now().minusDays(1));

        mockMvc.perform(put("/api/tasks/" + saved.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void updateTaskWithFutureDeadlineSucceeds() throws Exception {
        Project project = createProject("Shift Accepted Project");
        Task task = new Task(project, "Shift me later");
        task.setStatus(TaskStatus.TODO);
        task.setDueDate(LocalDate.now().plusDays(2));
        Task saved = taskRepository.save(task);

        LocalDate newDate = LocalDate.now().plusDays(25);
        TaskRequest request = new TaskRequest("Shift me later", "desc", TaskStatus.TODO,
                TaskPriority.URGENT, newDate);

        mockMvc.perform(put("/api/tasks/" + saved.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").value("URGENT"))
                .andExpect(jsonPath("$.overdue").value(false));
    }

    @Test
    void updateCompletedTaskDeadlineReturnsBadRequest() throws Exception {
        Project project = createProject("Completed Shift Project");
        Task task = new Task(project, "Finished");
        task.setStatus(TaskStatus.DONE);
        task.setDueDate(LocalDate.now().plusDays(5));
        Task saved = taskRepository.save(task);

        TaskRequest request = new TaskRequest("Finished", "desc", TaskStatus.DONE, null,
                LocalDate.now().plusDays(40));

        mockMvc.perform(put("/api/tasks/" + saved.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void updateUnknownTaskReturnsNotFound() throws Exception {
        TaskRequest request = new TaskRequest("Ghost", "desc", TaskStatus.TODO, null,
                LocalDate.now().minusDays(1));

        mockMvc.perform(put("/api/tasks/999999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @WithAnonymousUser
    void anonymousCannotReadOverdueTasks() throws Exception {
        mockMvc.perform(get("/api/tasks/overdue"))
                .andExpect(status().isUnauthorized());
    }
}
