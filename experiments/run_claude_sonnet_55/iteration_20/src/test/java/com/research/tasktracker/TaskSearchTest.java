package com.research.tasktracker;

import com.research.tasktracker.dto.PageResponse;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.service.InvalidRequestException;
import com.research.tasktracker.service.ResourceNotFoundException;
import com.research.tasktracker.service.TaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "member", roles = "MEMBER")
class TaskSearchTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TaskService taskService;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    private Project project;
    private Project other;

    @BeforeEach
    void setUp() {
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        project = saveProject("P1");
        other = saveProject("P2");
        saveTask(project, "Write Report", "quarterly numbers", TaskStatus.TODO, LocalDate.of(2030, 1, 10));
        saveTask(project, "Fix bug", "Crash in REPORT module", TaskStatus.IN_PROGRESS, LocalDate.of(2030, 2, 10));
        saveTask(project, "Deploy", "release", TaskStatus.DONE, LocalDate.of(2030, 3, 10));
        saveTask(project, "Plan", null, TaskStatus.TODO, null);
        saveTask(other, "Write Report elsewhere", "x", TaskStatus.TODO, LocalDate.of(2030, 1, 10));
    }

    private Project saveProject(String name) {
        Project p = new Project();
        p.setName(name);
        return projectRepository.save(p);
    }

    private void saveTask(Project p, String title, String desc, TaskStatus st, LocalDate due) {
        Task t = new Task();
        t.setProject(p);
        t.setTitle(title);
        t.setDescription(desc);
        t.setStatus(st);
        t.setDueDate(due);
        taskRepository.save(t);
    }

    private String url() {
        return "/api/projects/" + project.getId() + "/tasks/search";
    }

    @Test
    void noFiltersReturnsAllTasksOfProjectOnly() throws Exception {
        mockMvc.perform(get(url()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(4)))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.page").value(0));
    }

    @Test
    void filterByStatus() throws Exception {
        mockMvc.perform(get(url()).param("status", "TODO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void filterByDueDateRangeInclusive() throws Exception {
        mockMvc.perform(get(url()).param("dueFrom", "2030-01-10").param("dueTo", "2030-02-10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void filterByDueFromOnly() throws Exception {
        mockMvc.perform(get(url()).param("dueFrom", "2030-02-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].title").value("Deploy"));
    }

    @Test
    void keywordMatchesTitleOrDescriptionCaseInsensitive() throws Exception {
        mockMvc.perform(get(url()).param("keyword", "report"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void keywordWithWildcardCharsIsTreatedLiterally() throws Exception {
        mockMvc.perform(get(url()).param("keyword", "%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    void combinedFilters() throws Exception {
        mockMvc.perform(get(url()).param("keyword", "report").param("status", "IN_PROGRESS")
                        .param("dueFrom", "2030-02-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].title").value("Fix bug"));
    }

    @Test
    void paginationSplitsResults() throws Exception {
        mockMvc.perform(get(url()).param("size", "3").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.size").value(3))
                .andExpect(jsonPath("$.page").value(1));
    }

    @Test
    void pageBeyondEndIsEmpty() throws Exception {
        mockMvc.perform(get(url()).param("page", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    void sortByTitleDescending() throws Exception {
        mockMvc.perform(get(url()).param("sortBy", "title").param("direction", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Write Report"))
                .andExpect(jsonPath("$.content[3].title").value("Deploy"));
    }

    @Test
    void negativePageIs400() throws Exception {
        mockMvc.perform(get(url()).param("page", "-1")).andExpect(status().isBadRequest());
    }

    @Test
    void zeroSizeIs400() throws Exception {
        mockMvc.perform(get(url()).param("size", "0")).andExpect(status().isBadRequest());
    }

    @Test
    void oversizedPageIs400() throws Exception {
        mockMvc.perform(get(url()).param("size", "101")).andExpect(status().isBadRequest());
    }

    @Test
    void reversedDateRangeIs400() throws Exception {
        mockMvc.perform(get(url()).param("dueFrom", "2030-05-01").param("dueTo", "2030-01-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void invalidStatusIs400() throws Exception {
        mockMvc.perform(get(url()).param("status", "BOGUS")).andExpect(status().isBadRequest());
    }

    @Test
    void invalidDateIs400() throws Exception {
        mockMvc.perform(get(url()).param("dueFrom", "yesterday")).andExpect(status().isBadRequest());
    }

    @Test
    void invalidSortFieldIs400() throws Exception {
        mockMvc.perform(get(url()).param("sortBy", "passwordHash")).andExpect(status().isBadRequest());
    }

    @Test
    void invalidDirectionIs400() throws Exception {
        mockMvc.perform(get(url()).param("direction", "sideways")).andExpect(status().isBadRequest());
    }

    @Test
    void missingProjectIs404() throws Exception {
        mockMvc.perform(get("/api/projects/99999/tasks/search")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "x", roles = "MEMBER")
    void memberCanSearch() throws Exception {
        mockMvc.perform(get(url())).andExpect(status().isOk());
    }

    @org.springframework.security.test.context.support.WithAnonymousUser
    @Test
    void anonymousIs401() throws Exception {
        mockMvc.perform(get(url())).andExpect(status().isUnauthorized());
    }

    @Test
    void serviceSearchFiltersByStatus() {
        PageResponse<TaskResponse> res = taskService.search(project.getId(), TaskStatus.DONE,
                null, null, null, 0, 10, null, null);
        assertEquals(1, res.getContent().size());
        assertEquals("Deploy", res.getContent().get(0).getTitle());
    }

    @Test
    void serviceSearchBlankKeywordIgnored() {
        PageResponse<TaskResponse> res = taskService.search(project.getId(), null,
                null, null, "   ", 0, 10, null, null);
        assertEquals(4, res.getTotalElements());
    }

    @Test
    void serviceRejectsBadSizeAndMissingProject() {
        Long id = project.getId();
        assertThrows(InvalidRequestException.class,
                () -> taskService.search(id, null, null, null, null, 0, 0, null, null));
        assertThrows(ResourceNotFoundException.class,
                () -> taskService.search(424242L, null, null, null, null, 0, 10, null, null));
    }
}
