package com.research.tasktracker;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMember;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.NotificationRepository;
import com.research.tasktracker.repository.ProjectMemberRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.TaskTemplateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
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
class TaskTemplateApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskTemplateRepository templateRepository;

    @Autowired
    private ProjectMemberRepository memberRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    private Project project;

    private final RequestPostProcessor boss = user("boss").roles("ADMIN");
    private final RequestPostProcessor owner = user("olivia").roles("MEMBER");
    private final RequestPostProcessor alice = user("alice").roles("MEMBER");
    private final RequestPostProcessor outsider = user("outsider").roles("MEMBER");

    @BeforeEach
    void setUp() {
        templateRepository.deleteAll();
        notificationRepository.deleteAll();
        memberRepository.deleteAll();
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        auditLogRepository.deleteAll();
        Project p = new Project();
        p.setName("P");
        project = projectRepository.save(p);
        memberRepository.save(new ProjectMember(project.getId(), "olivia", ProjectRole.OWNER));
        memberRepository.save(new ProjectMember(project.getId(), "alice", ProjectRole.CONTRIBUTOR));
    }

    private String base() {
        return "/api/projects/" + project.getId() + "/task-templates";
    }

    private String body(String frequency, String startDate) {
        return "{\"name\":\"Report\",\"title\":\"Weekly report\",\"description\":\"d\","
                + "\"priority\":\"HIGH\",\"frequency\":" + (frequency == null ? "null" : "\"" + frequency + "\"")
                + ",\"assigneeEmail\":\"dev@x.com\",\"dueOffsetDays\":3,"
                + (startDate == null ? "" : "\"startDate\":\"" + startDate + "\",")
                + "\"checklist\":[\"draft\",\"review\"]}";
    }

    private long create(String frequency, String startDate) throws Exception {
        String res = mockMvc.perform(post(base()).with(owner)
                        .contentType(MediaType.APPLICATION_JSON).content(body(frequency, startDate)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("id").asLong();
    }

    @Test
    void ownerCreatesAndGetsTemplate() throws Exception {
        long id = create("WEEKLY", null);
        mockMvc.perform(get(base() + "/" + id).with(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.frequency").value("WEEKLY"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.checklist[1]").value("review"))
                .andExpect(jsonPath("$.nextRunDate").value(LocalDate.now().toString()))
                .andExpect(jsonPath("$.active").value(true));
        mockMvc.perform(get(base()).with(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void validationErrorsAre400() throws Exception {
        mockMvc.perform(post(base()).with(owner).contentType(MediaType.APPLICATION_JSON)
                        .content(body(null, null)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(base()).with(owner).contentType(MediaType.APPLICATION_JSON)
                        .content(body("YEARLY", null)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(base()).with(owner).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"a\",\"title\":\" \",\"frequency\":\"DAILY\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(base()).with(owner).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"a\",\"title\":\"t\",\"frequency\":\"DAILY\",\"assigneeEmail\":\"bad\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(base()).with(owner).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"a\",\"title\":\"t\",\"frequency\":\"DAILY\",\"dueOffsetDays\":-2}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(base()).with(owner).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"a\",\"title\":\"t\",\"frequency\":\"DAILY\",\"checklist\":[\" \"]}"))
                .andExpect(status().isBadRequest());
        assertEquals(0, templateRepository.count());
    }

    @Test
    void permissions() throws Exception {
        mockMvc.perform(post(base()).with(alice).contentType(MediaType.APPLICATION_JSON)
                        .content(body("DAILY", null)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(base()).with(outsider)).andExpect(status().isForbidden());
        mockMvc.perform(post(base() + "/run-due").with(alice)).andExpect(status().isForbidden());
        mockMvc.perform(get(base())).andExpect(status().isUnauthorized());
        mockMvc.perform(post(base()).with(boss).contentType(MediaType.APPLICATION_JSON)
                        .content(body("DAILY", null)))
                .andExpect(status().isCreated());
    }

    @Test
    void notFoundCases() throws Exception {
        mockMvc.perform(get(base() + "/99999").with(owner)).andExpect(status().isNotFound());
        mockMvc.perform(post(base() + "/99999/trigger").with(owner)).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/projects/99999/task-templates").with(boss)
                        .contentType(MediaType.APPLICATION_JSON).content(body("DAILY", null)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/projects/99999/task-templates").with(boss)).andExpect(status().isNotFound());
    }

    @Test
    void triggerCreatesTaskWithChecklistSubtasksAndAssignee() throws Exception {
        long id = create("DAILY", null);
        String res = mockMvc.perform(post(base() + "/" + id + "/trigger").with(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checklistTaskIds", hasSize(2)))
                .andReturn().getResponse().getContentAsString();
        JsonNode n = objectMapper.readTree(res);
        long taskId = n.get("taskId").asLong();
        Task task = taskRepository.findById(taskId).orElseThrow();
        assertEquals("Weekly report", task.getTitle());
        assertEquals("dev@x.com", task.getAssigneeEmail());
        assertEquals(LocalDate.now().plusDays(3), task.getDueDate());
        List<Task> subs = taskRepository.findByParentId(taskId);
        assertEquals(2, subs.size());
        assertEquals(3, taskRepository.count());
    }

    @Test
    void triggerInactiveTemplateIs400() throws Exception {
        long id = create("DAILY", null);
        mockMvc.perform(put(base() + "/" + id).with(owner).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"R\",\"title\":\"T\",\"frequency\":\"DAILY\",\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(post(base() + "/" + id + "/trigger").with(owner))
                .andExpect(status().isBadRequest());
        assertEquals(0, taskRepository.count());
    }

    @Test
    void runDueGeneratesOnlyDueTemplatesAndAdvances() throws Exception {
        create("DAILY", LocalDate.now().minusDays(3).toString());
        create("WEEKLY", LocalDate.now().plusDays(5).toString());
        mockMvc.perform(post(base() + "/run-due").with(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.generated").value(1));
        mockMvc.perform(get(base()).with(owner))
                .andExpect(jsonPath("$[0].nextRunDate").value(LocalDate.now().plusDays(1).toString()));
        mockMvc.perform(post(base() + "/run-due").with(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.generated").value(0));
        assertEquals(3, taskRepository.count());
    }

    @Test
    void updateAndDelete() throws Exception {
        long id = create("DAILY", null);
        mockMvc.perform(put(base() + "/" + id).with(owner).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Renamed\",\"title\":\"T2\",\"frequency\":\"MONTHLY\",\"checklist\":[\"x\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renamed"))
                .andExpect(jsonPath("$.frequency").value("MONTHLY"))
                .andExpect(jsonPath("$.checklist", hasSize(1)));
        mockMvc.perform(put(base() + "/" + id).with(alice).contentType(MediaType.APPLICATION_JSON)
                        .content(body("DAILY", null)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete(base() + "/" + id).with(alice)).andExpect(status().isForbidden());
        mockMvc.perform(delete(base() + "/" + id).with(owner)).andExpect(status().isNoContent());
        mockMvc.perform(get(base() + "/" + id).with(owner)).andExpect(status().isNotFound());
    }

    @Test
    void deletingProjectRemovesTemplates() throws Exception {
        create("DAILY", null);
        mockMvc.perform(delete("/api/projects/" + project.getId()).with(boss))
                .andExpect(status().isNoContent());
        assertEquals(0, templateRepository.count());
    }
}
