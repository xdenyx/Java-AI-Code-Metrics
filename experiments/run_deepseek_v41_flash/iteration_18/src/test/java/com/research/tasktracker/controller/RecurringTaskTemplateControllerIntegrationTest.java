package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.RecurringTaskTemplateRequest;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMembership;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.RecurrenceType;
import com.research.tasktracker.model.RecurringTaskTemplate;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.repository.ProjectMembershipRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.RecurringTaskTemplateRepository;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
@WithMockUser(username = "owner@example.com", roles = "MEMBER")
class RecurringTaskTemplateControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMembershipRepository membershipRepository;

    @Autowired
    private RecurringTaskTemplateRepository templateRepository;

    @Autowired
    private TaskRepository taskRepository;

    private Project createProjectOwnedBy(String email) {
        Project project = projectRepository.save(new Project("Recurring Project", "desc"));
        ProjectMembership membership = new ProjectMembership();
        membership.setProject(project);
        membership.setUserEmail(email);
        membership.setRole(ProjectRole.OWNER);
        membershipRepository.save(membership);
        return project;
    }

    private RecurringTaskTemplate saveTemplate(Project project, RecurrenceType type, LocalDate next) {
        RecurringTaskTemplate template = new RecurringTaskTemplate();
        template.setProject(project);
        template.setTitle("Daily sync");
        template.setDescription("desc");
        template.setPriority(TaskPriority.HIGH);
        template.setRecurrenceType(type);
        template.setStartDate(next);
        template.setNextRunDate(next);
        template.setAssigneeEmail("dev@example.com");
        template.setActive(true);
        template.setChecklist(List.of("a", "b"));
        return templateRepository.save(template);
    }

    @Test
    void createTemplateReturnsCreated() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        RecurringTaskTemplateRequest request = new RecurringTaskTemplateRequest();
        request.setTitle("Daily standup");
        request.setDescription("team sync");
        request.setPriority(TaskPriority.HIGH);
        request.setRecurrenceType(RecurrenceType.DAILY);
        request.setStartDate(LocalDate.of(2030, 1, 1));
        request.setAssigneeEmail("dev@example.com");
        request.setChecklist(List.of("a", "b"));

        mockMvc.perform(post("/api/projects/" + project.getId() + "/recurring-templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.title").value("Daily standup"))
                .andExpect(jsonPath("$.recurrenceType").value("DAILY"))
                .andExpect(jsonPath("$.nextRunDate").value("2030-01-01"))
                .andExpect(jsonPath("$.checklist.length()").value(2))
                .andExpect(jsonPath("$.projectId").value(project.getId()));
    }

    @Test
    void createTemplateWithMissingRecurrenceTypeReturnsBadRequest() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        RecurringTaskTemplateRequest request = new RecurringTaskTemplateRequest();
        request.setTitle("Missing type");

        mockMvc.perform(post("/api/projects/" + project.getId() + "/recurring-templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void createTemplateWithBlankTitleReturnsBadRequest() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        RecurringTaskTemplateRequest request = new RecurringTaskTemplateRequest();
        request.setTitle("   ");
        request.setRecurrenceType(RecurrenceType.WEEKLY);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/recurring-templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void createTemplateForUnknownProjectReturnsNotFound() throws Exception {
        RecurringTaskTemplateRequest request = new RecurringTaskTemplateRequest();
        request.setTitle("Orphan");
        request.setRecurrenceType(RecurrenceType.DAILY);

        mockMvc.perform(post("/api/projects/999999/recurring-templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void listTemplatesReturnsAll() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        saveTemplate(project, RecurrenceType.DAILY, LocalDate.now());
        saveTemplate(project, RecurrenceType.WEEKLY, LocalDate.now());

        mockMvc.perform(get("/api/projects/" + project.getId() + "/recurring-templates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void getTemplateByIdReturnsTemplate() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        RecurringTaskTemplate template = saveTemplate(project, RecurrenceType.MONTHLY, LocalDate.now());

        mockMvc.perform(get("/api/recurring-templates/" + template.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(template.getId()))
                .andExpect(jsonPath("$.recurrenceType").value("MONTHLY"));
    }

    @Test
    void getUnknownTemplateReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/recurring-templates/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void updateTemplateChangesFields() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        RecurringTaskTemplate template = saveTemplate(project, RecurrenceType.DAILY, LocalDate.now());

        RecurringTaskTemplateRequest request = new RecurringTaskTemplateRequest();
        request.setTitle("Weekly review");
        request.setDescription("updated");
        request.setPriority(TaskPriority.URGENT);
        request.setRecurrenceType(RecurrenceType.WEEKLY);

        mockMvc.perform(put("/api/recurring-templates/" + template.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Weekly review"))
                .andExpect(jsonPath("$.recurrenceType").value("WEEKLY"))
                .andExpect(jsonPath("$.priority").value("URGENT"));
    }

    @Test
    void deleteTemplateReturnsNoContent() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        RecurringTaskTemplate template = saveTemplate(project, RecurrenceType.DAILY, LocalDate.now());

        mockMvc.perform(delete("/api/recurring-templates/" + template.getId()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/recurring-templates/" + template.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    void triggerCreatesPrefilledTaskAndAdvancesSchedule() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        LocalDate next = LocalDate.now();
        RecurringTaskTemplate template = saveTemplate(project, RecurrenceType.DAILY, next);

        mockMvc.perform(post("/api/recurring-templates/" + template.getId() + "/trigger"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.triggeredCount").value(1))
                .andExpect(jsonPath("$.createdTaskIds.length()").value(1))
                .andExpect(jsonPath("$.projectId").value(project.getId()));

        List<Task> tasks = taskRepository.findAll();
        assertEquals(1, tasks.size());
        Task created = tasks.get(0);
        assertEquals("Daily sync", created.getTitle());
        assertEquals(TaskPriority.HIGH, created.getPriority());
        assertEquals("dev@example.com", created.getAssigneeEmail());
        assertEquals(next, created.getDueDate());

        RecurringTaskTemplate reloaded = templateRepository.findById(template.getId()).orElseThrow();
        assertEquals(next.plusDays(1), reloaded.getNextRunDate());
    }

    @Test
    void triggerUnknownTemplateReturnsNotFound() throws Exception {
        mockMvc.perform(post("/api/recurring-templates/999999/trigger"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void runDueTriggersOnlyDueTemplates() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        saveTemplate(project, RecurrenceType.DAILY, LocalDate.now().minusDays(1));
        saveTemplate(project, RecurrenceType.WEEKLY, LocalDate.now().plusDays(10));

        mockMvc.perform(post("/api/projects/" + project.getId() + "/recurring-templates/run-due"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.triggeredCount").value(1))
                .andExpect(jsonPath("$.createdTaskIds.length()").value(1));

        assertEquals(1, taskRepository.findAll().size());
    }

    @Test
    void nonMemberCannotListTemplates() throws Exception {
        Project project = createProjectOwnedBy("owner@example.com");
        saveTemplate(project, RecurrenceType.DAILY, LocalDate.now());

        mockMvc.perform(get("/api/projects/" + project.getId() + "/recurring-templates")
                        .with(user("outsider@example.com").roles("MEMBER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @WithAnonymousUser
    void anonymousCannotListTemplates() throws Exception {
        mockMvc.perform(get("/api/projects/1/recurring-templates"))
                .andExpect(status().isUnauthorized());
    }
}
