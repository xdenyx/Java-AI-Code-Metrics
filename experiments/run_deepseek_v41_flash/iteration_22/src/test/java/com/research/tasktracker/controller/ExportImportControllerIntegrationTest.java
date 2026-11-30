package com.research.tasktracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.dto.CommentData;
import com.research.tasktracker.dto.ImportProjectRequest;
import com.research.tasktracker.dto.LabelData;
import com.research.tasktracker.dto.ProjectData;
import com.research.tasktracker.dto.ProjectSnapshot;
import com.research.tasktracker.dto.SprintData;
import com.research.tasktracker.dto.TaskData;
import com.research.tasktracker.model.ConflictStrategy;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMembership;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskComment;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectMembershipRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskCommentRepository;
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
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ExportImportControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private LabelRepository labelRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private TaskCommentRepository commentRepository;

    @Autowired
    private ProjectMembershipRepository membershipRepository;

    private Project seedPopulatedProject(String name) {
        Project project = projectRepository.save(new Project(name, name + " desc"));
        Label label = new Label();
        label.setProject(project);
        label.setName("Bug");
        label.setColor("#FF0000");
        Label saved = labelRepository.save(label);

        Sprint sprint = new Sprint(project, "Sprint One");
        sprint.setStatus(SprintStatus.PLANNED);
        sprint.setStartDate(LocalDate.now());
        sprint.setEndDate(LocalDate.now().plusDays(14));
        Sprint savedSprint = sprintRepository.save(sprint);

        Task task = new Task(project, "Task One");
        task.setStatus(TaskStatus.TODO);
        task.addLabel(saved);
        task.setSprint(savedSprint);
        taskRepository.save(task);

        TaskComment comment = new TaskComment(task, "author@example.com", "comment body");
        commentRepository.save(comment);
        return project;
    }

    private ImportProjectRequest sampleRequest(String projectName, ConflictStrategy strategy) {
        ImportProjectRequest request = new ImportProjectRequest();
        ProjectSnapshot snapshot = new ProjectSnapshot();
        ProjectData projectData = new ProjectData();
        projectData.setName(projectName);
        projectData.setDescription("imported description");
        snapshot.setProject(projectData);

        LabelData labelData = new LabelData();
        labelData.setId(1L);
        labelData.setName("Bug");
        labelData.setColor("#00FF00");
        List<LabelData> labels = new ArrayList<>();
        labels.add(labelData);
        snapshot.setLabels(labels);

        SprintData sprintData = new SprintData();
        sprintData.setId(10L);
        sprintData.setName("Sprint One");
        sprintData.setStatus(SprintStatus.PLANNED);
        List<SprintData> sprints = new ArrayList<>();
        sprints.add(sprintData);
        snapshot.setSprints(sprints);

        TaskData taskData = new TaskData();
        taskData.setId(100L);
        taskData.setTitle("Task One");
        taskData.setStatus(TaskStatus.TODO);
        taskData.setPriority(TaskPriority.HIGH);
        taskData.setLabelIds(List.of(1L));
        taskData.setSprintId(10L);
        List<TaskData> tasks = new ArrayList<>();
        tasks.add(taskData);
        snapshot.setTasks(tasks);

        CommentData commentData = new CommentData();
        commentData.setTaskId(100L);
        commentData.setAuthorEmail("author@example.com");
        commentData.setContent("comment body");
        List<CommentData> comments = new ArrayList<>();
        comments.add(commentData);
        snapshot.setComments(comments);

        request.setSnapshot(snapshot);
        request.setConflictStrategy(strategy);
        return request;
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    void exportReturnsFullSnapshot() throws Exception {
        Project project = seedPopulatedProject("Export Project");

        mockMvc.perform(get("/api/projects/" + project.getId() + "/export"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.project.name").value("Export Project"))
                .andExpect(jsonPath("$.labels.length()").value(1))
                .andExpect(jsonPath("$.sprints.length()").value(1))
                .andExpect(jsonPath("$.tasks.length()").value(1))
                .andExpect(jsonPath("$.tasks[0].title").value("Task One"))
                .andExpect(jsonPath("$.comments.length()").value(1))
                .andExpect(jsonPath("$.comments[0].content").value("comment body"));
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    void exportUnknownProjectReturns404() throws Exception {
        mockMvc.perform(get("/api/projects/999999/export"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @WithMockUser(username = "outsider@example.com", roles = "MEMBER")
    void exportForbiddenForNonMember() throws Exception {
        Project project = projectRepository.save(new Project("Private", "d"));
        ProjectMembership membership = new ProjectMembership();
        membership.setProject(project);
        membership.setUserEmail("owner@example.com");
        membership.setRole(ProjectRole.OWNER);
        membershipRepository.save(membership);

        mockMvc.perform(get("/api/projects/" + project.getId() + "/export"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @WithAnonymousUser
    void exportAnonymousReturns401() throws Exception {
        mockMvc.perform(get("/api/projects/1/export"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    void importCreatesNewProjectWithContent() throws Exception {
        ImportProjectRequest request = sampleRequest("Imported Alpha", ConflictStrategy.DUPLICATE);

        mockMvc.perform(post("/api/projects/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").exists())
                .andExpect(jsonPath("$.projectName").value("Imported Alpha"))
                .andExpect(jsonPath("$.projectCreated").value(true))
                .andExpect(jsonPath("$.tasksCreated").value(1))
                .andExpect(jsonPath("$.labelsCreated").value(1))
                .andExpect(jsonPath("$.sprintsCreated").value(1))
                .andExpect(jsonPath("$.commentsCreated").value(1));

        Project saved = projectRepository.findFirstByNameIgnoreCase("Imported Alpha").orElse(null);
        assertNotNull(saved);
        List<Task> tasks = taskRepository.findByProjectId(saved.getId());
        assertEquals(1, tasks.size());
        Task task = tasks.get(0);
        assertEquals("Task One", task.getTitle());
        assertEquals(1, task.getLabels().size());
        assertNotNull(task.getSprint());
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    void importSkipLeavesExistingProjectUntouched() throws Exception {
        Project existing = seedPopulatedProject("Imported Alpha");
        ImportProjectRequest request = sampleRequest("Imported Alpha", ConflictStrategy.SKIP);

        mockMvc.perform(post("/api/projects/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(existing.getId()))
                .andExpect(jsonPath("$.projectCreated").value(false))
                .andExpect(jsonPath("$.strategy").value("SKIP"));

        List<Task> tasks = taskRepository.findByProjectId(existing.getId());
        assertEquals(1, tasks.size());
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    void importOverwriteUpdatesExistingContent() throws Exception {
        Project existing = seedPopulatedProject("Imported Alpha");
        ImportProjectRequest request = sampleRequest("Imported Alpha", ConflictStrategy.OVERWRITE);

        mockMvc.perform(post("/api/projects/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(existing.getId()))
                .andExpect(jsonPath("$.projectCreated").value(false))
                .andExpect(jsonPath("$.tasksUpdated").value(1))
                .andExpect(jsonPath("$.sprintsUpdated").value(1));

        List<Task> tasks = taskRepository.findByProjectId(existing.getId());
        assertEquals(1, tasks.size());
        assertEquals(TaskPriority.HIGH, tasks.get(0).getPriority());
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    void importDuplicateCreatesAdditionalProject() throws Exception {
        seedPopulatedProject("Imported Alpha");
        ImportProjectRequest request = sampleRequest("Imported Alpha", ConflictStrategy.DUPLICATE);

        mockMvc.perform(post("/api/projects/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectName").value("Imported Alpha (imported)"))
                .andExpect(jsonPath("$.projectCreated").value(true));

        assertTrue(projectRepository.findFirstByNameIgnoreCase("Imported Alpha").isPresent());
        assertTrue(projectRepository.findFirstByNameIgnoreCase("Imported Alpha (imported)").isPresent());
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    void importRejectsBlankProjectNameAs400() throws Exception {
        ImportProjectRequest request = new ImportProjectRequest();
        ProjectSnapshot snapshot = new ProjectSnapshot();
        ProjectData data = new ProjectData();
        data.setName("");
        snapshot.setProject(data);
        request.setSnapshot(snapshot);

        mockMvc.perform(post("/api/projects/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    void importRejectsMissingSnapshotAs400() throws Exception {
        ImportProjectRequest request = new ImportProjectRequest();
        request.setConflictStrategy(ConflictStrategy.SKIP);

        mockMvc.perform(post("/api/projects/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @WithMockUser(username = "member@example.com", roles = "MEMBER")
    void importForbiddenForNonAdmin() throws Exception {
        ImportProjectRequest request = sampleRequest("Blocked Project", ConflictStrategy.SKIP);

        mockMvc.perform(post("/api/projects/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithAnonymousUser
    void importAnonymousReturns401() throws Exception {
        ImportProjectRequest request = sampleRequest("Anon Project", ConflictStrategy.SKIP);

        mockMvc.perform(post("/api/projects/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }
}
