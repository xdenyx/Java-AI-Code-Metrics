package com.research.tasktracker.service;

import com.research.tasktracker.dto.AttachmentRequest;
import com.research.tasktracker.dto.AttachmentResponse;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.dto.ProjectStorageQuotaResponse;
import com.research.tasktracker.dto.RegisterRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
public class AttachmentServiceTest {

    @Autowired
    private AttachmentService attachmentService;

    @Autowired
    private TaskService taskService;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private AuthService authService;

    private Long projectId;
    private Long taskId;

    @BeforeEach
    public void setup() {
        ProjectResponse project = projectService.createProject(new ProjectRequest("Attachment Test Project", "Quota and limit tests"));
        this.projectId = project.getId();

        TaskResponse task = taskService.createTask(projectId, new TaskRequest("Attachment Task", "Desc", TaskStatus.TODO, null, null));
        this.taskId = task.getId();

        try {
            authService.register(new RegisterRequest("att_alice", "alice_att@example.com", "password123", "MEMBER"));
        } catch (Exception ignored) {}

        try {
            authService.register(new RegisterRequest("att_bob", "bob_att@example.com", "password123", "MEMBER"));
        } catch (Exception ignored) {}
    }

    @Test
    @WithMockUser(username = "att_alice", roles = {"MEMBER"})
    public void testAddAttachmentSuccess() {
        AttachmentRequest req = new AttachmentRequest("specs.pdf", 1024L * 1024L, "application/pdf", "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855");
        AttachmentResponse res = attachmentService.addAttachment(taskId, req);

        assertNotNull(res.getId());
        assertEquals(taskId, res.getTaskId());
        assertEquals("specs.pdf", res.getFilename());
        assertEquals(1024L * 1024L, res.getSize());
        assertEquals("application/pdf", res.getMimeType());
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", res.getChecksum());
        assertEquals("att_alice", res.getUploader());
        assertNotNull(res.getCreatedAt());
    }

    @Test
    @WithMockUser(username = "att_alice", roles = {"MEMBER"})
    public void testPerTaskAttachmentLimitOf10Enforced() {
        for (int i = 1; i <= 10; i++) {
            AttachmentRequest req = new AttachmentRequest("doc_" + i + ".txt", 1000L, "text/plain", "chk" + i);
            attachmentService.addAttachment(taskId, req);
        }

        List<AttachmentResponse> attachments = attachmentService.getAttachmentsByTaskId(taskId);
        assertEquals(10, attachments.size());

        AttachmentRequest eleventh = new AttachmentRequest("doc_11.txt", 1000L, "text/plain", "chk11");
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            attachmentService.addAttachment(taskId, eleventh);
        });
        assertTrue(ex.getMessage().contains("Attachment limit reached for task: maximum 10 files allowed"));
    }

    @Test
    @WithMockUser(username = "att_alice", roles = {"MEMBER"})
    public void testPerProjectStorageQuotaOf50MBEnforced() {
        long fortyMB = 40L * 1024L * 1024L;
        attachmentService.addAttachment(taskId, new AttachmentRequest("large1.zip", fortyMB, "application/zip", "chkLarge1"));

        long fifteenMB = 15L * 1024L * 1024L;
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            attachmentService.addAttachment(taskId, new AttachmentRequest("large2.zip", fifteenMB, "application/zip", "chkLarge2"));
        });
        assertTrue(ex.getMessage().contains("Project storage quota exceeded: maximum 50 MB allowed"));
    }

    @Test
    @WithMockUser(username = "att_alice", roles = {"MEMBER"})
    public void testMultipleTasksInSameProjectShare50MBQuota() {
        TaskResponse task2 = taskService.createTask(projectId, new TaskRequest("Second Task", "Desc", TaskStatus.TODO, null, null));

        long thirtyMB = 30L * 1024L * 1024L;
        attachmentService.addAttachment(taskId, new AttachmentRequest("file_task1.dat", thirtyMB, "application/octet-stream", "chk1"));

        long twentyFiveMB = 25L * 1024L * 1024L;
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            attachmentService.addAttachment(task2.getId(), new AttachmentRequest("file_task2.dat", twentyFiveMB, "application/octet-stream", "chk2"));
        });
        assertTrue(ex.getMessage().contains("Project storage quota exceeded"));
    }

    @Test
    @WithMockUser(username = "att_alice", roles = {"MEMBER"})
    public void testDeletingAttachmentFreesStorageQuota() {
        long fortyMB = 40L * 1024L * 1024L;
        AttachmentResponse res = attachmentService.addAttachment(taskId, new AttachmentRequest("temp.zip", fortyMB, "application/zip", "hash"));

        ProjectStorageQuotaResponse quotaBefore = attachmentService.getProjectStorageQuota(projectId);
        assertEquals(fortyMB, quotaBefore.getUsedBytes());

        attachmentService.deleteAttachment(taskId, res.getId());

        ProjectStorageQuotaResponse quotaAfter = attachmentService.getProjectStorageQuota(projectId);
        assertEquals(0L, quotaAfter.getUsedBytes());

        long twentyMB = 20L * 1024L * 1024L;
        AttachmentResponse newRes = attachmentService.addAttachment(taskId, new AttachmentRequest("new.zip", twentyMB, "application/zip", "newhash"));
        assertNotNull(newRes.getId());
    }

    @Test
    @WithMockUser(username = "att_alice", roles = {"MEMBER"})
    public void testInvalidFileSizeOrFilenameRejected() {
        assertThrows(IllegalArgumentException.class, () -> {
            attachmentService.addAttachment(taskId, new AttachmentRequest("", 100L));
        });
        assertThrows(IllegalArgumentException.class, () -> {
            attachmentService.addAttachment(taskId, new AttachmentRequest("test.txt", 0L));
        });
        assertThrows(IllegalArgumentException.class, () -> {
            attachmentService.addAttachment(taskId, new AttachmentRequest("test.txt", -10L));
        });
    }

    @Test
    @WithMockUser(username = "att_alice", roles = {"MEMBER"})
    public void testDeleteAttachmentByOtherMemberForbidden() {
        AttachmentResponse res = attachmentService.addAttachment(taskId, new AttachmentRequest("alice_doc.pdf", 1024L));

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("att_bob", "password", List.of(new SimpleGrantedAuthority("ROLE_MEMBER")))
        );

        assertThrows(AccessDeniedException.class, () -> {
            attachmentService.deleteAttachment(taskId, res.getId());
        });
    }

    @Test
    @WithMockUser(username = "att_alice", roles = {"MEMBER"})
    public void testDeleteAttachmentByAdminAllowed() {
        AttachmentResponse res = attachmentService.addAttachment(taskId, new AttachmentRequest("alice_doc.pdf", 1024L));

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin@example.com", "password", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
        );

        attachmentService.deleteAttachment(taskId, res.getId());
        assertThrows(ResourceNotFoundException.class, () -> attachmentService.getAttachmentById(taskId, res.getId()));
    }
}
