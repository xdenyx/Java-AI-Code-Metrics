package com.research.tasktracker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.tasktracker.model.InvitationStatus;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMember;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.AuditLogRepository;
import com.research.tasktracker.repository.ProjectInvitationRepository;
import com.research.tasktracker.repository.ProjectMemberRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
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
class MembershipApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private ProjectMemberRepository memberRepository;

    @Autowired
    private ProjectInvitationRepository invitationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    private final RequestPostProcessor boss = user("boss").roles("ADMIN");
    private final RequestPostProcessor alice = user("alice").roles("MEMBER");
    private final RequestPostProcessor bob = user("bob").roles("MEMBER");
    private final RequestPostProcessor carol = user("carol").roles("MEMBER");

    @BeforeEach
    void setUp() {
        invitationRepository.deleteAll();
        memberRepository.deleteAll();
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();
        auditLogRepository.deleteAll();
        saveUser("alice");
        saveUser("bob");
        saveUser("carol");
    }

    private void saveUser(String name) {
        User u = new User();
        u.setUsername(name);
        u.setPasswordHash("x");
        u.setRole(Role.MEMBER);
        userRepository.save(u);
    }

    private long createProject() throws Exception {
        String res = mockMvc.perform(post("/api/projects").with(boss)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Team\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("id").asLong();
    }

    private void join(long pid, String username, ProjectRole role) {
        memberRepository.save(new ProjectMember(pid, username, role));
    }

    private String body(String username, String role) {
        return "{\"username\":\"" + username + "\",\"role\":\"" + role + "\"}";
    }

    private long invite(long pid, String invitee, String role, RequestPostProcessor who) throws Exception {
        String res = mockMvc.perform(post("/api/projects/" + pid + "/invitations").with(who)
                        .contentType(MediaType.APPLICATION_JSON).content(body(invitee, role)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("id").asLong();
    }

    private long createTask(long pid) throws Exception {
        String res = mockMvc.perform(post("/api/projects/" + pid + "/tasks").with(boss)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"T\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("id").asLong();
    }

    @Test
    void creatorBecomesOwner() throws Exception {
        long pid = createProject();
        mockMvc.perform(get("/api/projects/" + pid + "/members").with(boss))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].username").value("boss"))
                .andExpect(jsonPath("$[0].role").value("OWNER"));
    }

    @Test
    void inviteAcceptGrantsAccess() throws Exception {
        long pid = createProject();
        long tid = createTask(pid);
        mockMvc.perform(get("/api/tasks/" + tid).with(alice)).andExpect(status().isForbidden());
        long inv = invite(pid, "alice", "MAINTAINER", boss);
        mockMvc.perform(get("/api/tasks/" + tid).with(alice)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/invitations/" + inv + "/accept").with(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
        mockMvc.perform(get("/api/tasks/" + tid).with(alice)).andExpect(status().isOk());
        mockMvc.perform(put("/api/tasks/" + tid).with(alice).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Changed\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/projects/" + pid + "/members").with(alice))
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void nonMemberIsForbiddenEverywhereInProject() throws Exception {
        long pid = createProject();
        long tid = createTask(pid);
        mockMvc.perform(get("/api/projects/" + pid).with(bob)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/projects/" + pid + "/tasks").with(bob)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/projects/" + pid + "/tasks").with(bob)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"x\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/tasks/" + tid + "/comments").with(bob)).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/tasks/" + tid).with(bob)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/projects/" + pid + "/members").with(bob)).andExpect(status().isForbidden());
    }

    @Test
    void adminBypassesMembership() throws Exception {
        long pid = createProject();
        long tid = createTask(pid);
        mockMvc.perform(get("/api/tasks/" + tid).with(user("other").roles("ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void projectWithoutMembersStaysOpenAndMissingResourcesAre404() throws Exception {
        Project p = new Project();
        p.setName("Legacy");
        p = projectRepository.save(p);
        mockMvc.perform(get("/api/projects/" + p.getId()).with(bob)).andExpect(status().isOk());
        mockMvc.perform(get("/api/tasks/99999").with(bob)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/projects/99999/members").with(bob)).andExpect(status().isNotFound());
    }

    @Test
    void projectListOnlyShowsAccessibleProjects() throws Exception {
        createProject();
        Project legacy = new Project();
        legacy.setName("Legacy");
        projectRepository.save(legacy);
        mockMvc.perform(get("/api/projects").with(bob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Legacy"));
        mockMvc.perform(get("/api/projects").with(boss)).andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void inviteValidation() throws Exception {
        long pid = createProject();
        mockMvc.perform(post("/api/projects/" + pid + "/invitations").with(boss)
                        .contentType(MediaType.APPLICATION_JSON).content(body("alice", "KING")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/projects/" + pid + "/invitations").with(boss)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"username\":\"alice\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/projects/" + pid + "/invitations").with(boss)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"OWNER\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/projects/" + pid + "/invitations").with(boss)
                        .contentType(MediaType.APPLICATION_JSON).content(body("ghost", "OWNER")))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/projects/99999/invitations").with(boss)
                        .contentType(MediaType.APPLICATION_JSON).content(body("alice", "OWNER")))
                .andExpect(status().isNotFound());
    }

    @Test
    void duplicateInvitationsAndExistingMembersAre409() throws Exception {
        long pid = createProject();
        invite(pid, "alice", "CONTRIBUTOR", boss);
        mockMvc.perform(post("/api/projects/" + pid + "/invitations").with(boss)
                        .contentType(MediaType.APPLICATION_JSON).content(body("alice", "OWNER")))
                .andExpect(status().isConflict());
        join(pid, "bob", ProjectRole.CONTRIBUTOR);
        mockMvc.perform(post("/api/projects/" + pid + "/invitations").with(boss)
                        .contentType(MediaType.APPLICATION_JSON).content(body("bob", "OWNER")))
                .andExpect(status().isConflict());
    }

    @Test
    void invitationPermissionsByProjectRole() throws Exception {
        long pid = createProject();
        join(pid, "alice", ProjectRole.MAINTAINER);
        join(pid, "bob", ProjectRole.CONTRIBUTOR);
        mockMvc.perform(post("/api/projects/" + pid + "/invitations").with(bob)
                        .contentType(MediaType.APPLICATION_JSON).content(body("carol", "CONTRIBUTOR")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/projects/" + pid + "/invitations").with(alice)
                        .contentType(MediaType.APPLICATION_JSON).content(body("carol", "MAINTAINER")))
                .andExpect(status().isForbidden());
        invite(pid, "carol", "CONTRIBUTOR", alice);
        mockMvc.perform(get("/api/projects/" + pid + "/invitations").with(alice))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(get("/api/projects/" + pid + "/invitations").with(bob))
                .andExpect(status().isForbidden());
    }

    @Test
    void declineKeepsUserOut() throws Exception {
        long pid = createProject();
        long tid = createTask(pid);
        long inv = invite(pid, "alice", "CONTRIBUTOR", boss);
        mockMvc.perform(post("/api/invitations/" + inv + "/decline").with(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"));
        mockMvc.perform(get("/api/tasks/" + tid).with(alice)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/invitations/" + inv + "/accept").with(alice))
                .andExpect(status().isConflict());
        invite(pid, "alice", "CONTRIBUTOR", boss);
    }

    @Test
    void onlyInviteeCanRespond() throws Exception {
        long pid = createProject();
        long inv = invite(pid, "alice", "CONTRIBUTOR", boss);
        mockMvc.perform(post("/api/invitations/" + inv + "/accept").with(bob))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/invitations/" + inv + "/accept").with(boss))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/invitations/99999/accept").with(alice))
                .andExpect(status().isNotFound());
        assertEquals(InvitationStatus.PENDING,
                invitationRepository.findById(inv).orElseThrow().getStatus());
    }

    @Test
    void myInvitationsFilterByStatus() throws Exception {
        long p1 = createProject();
        long p2 = createProject();
        long i1 = invite(p1, "alice", "CONTRIBUTOR", boss);
        invite(p2, "alice", "CONTRIBUTOR", boss);
        mockMvc.perform(post("/api/invitations/" + i1 + "/accept").with(alice)).andExpect(status().isOk());
        mockMvc.perform(get("/api/invitations").with(alice))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)));
        mockMvc.perform(get("/api/invitations").with(alice).param("status", "PENDING"))
                .andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(get("/api/invitations").with(alice).param("status", "BOGUS"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/invitations").with(bob)).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void ownerChangesRolesButNotLastOwner() throws Exception {
        long pid = createProject();
        join(pid, "alice", ProjectRole.CONTRIBUTOR);
        mockMvc.perform(put("/api/projects/" + pid + "/members/alice/role").with(boss)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"MAINTAINER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MAINTAINER"));
        mockMvc.perform(put("/api/projects/" + pid + "/members/boss/role").with(boss)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"CONTRIBUTOR\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/projects/" + pid + "/members/alice/role").with(alice)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"OWNER\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/projects/" + pid + "/members/nobody/role").with(boss)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"OWNER\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/projects/" + pid + "/members/alice/role").with(boss)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void removeAndLeave() throws Exception {
        long pid = createProject();
        join(pid, "alice", ProjectRole.CONTRIBUTOR);
        join(pid, "bob", ProjectRole.CONTRIBUTOR);
        mockMvc.perform(delete("/api/projects/" + pid + "/members/bob").with(alice))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/projects/" + pid + "/members/bob").with(boss))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/projects/" + pid + "/members/alice").with(alice))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/projects/" + pid + "/members/alice").with(boss))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/projects/" + pid + "/members/boss").with(boss))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deletingProjectRemovesMemberships() throws Exception {
        long pid = createProject();
        invite(pid, "alice", "CONTRIBUTOR", boss);
        mockMvc.perform(delete("/api/projects/" + pid).with(boss)).andExpect(status().isNoContent());
        assertTrue(memberRepository.findByProjectIdOrderByIdAsc(pid).isEmpty());
        assertTrue(invitationRepository.findByProjectIdOrderByIdAsc(pid).isEmpty());
    }

    @Test
    void unauthenticatedIs401() throws Exception {
        mockMvc.perform(get("/api/invitations")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/projects/1/members")).andExpect(status().isUnauthorized());
    }
}
