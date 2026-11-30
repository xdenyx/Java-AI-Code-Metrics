package com.research.tasktracker;

import com.research.tasktracker.dto.AttachmentRequest;
import com.research.tasktracker.dto.AttachmentResponse;
import com.research.tasktracker.dto.AttachmentUsageResponse;
import com.research.tasktracker.model.Attachment;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.repository.AttachmentRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.service.AttachmentService;
import com.research.tasktracker.service.AuditService;
import com.research.tasktracker.service.ForbiddenOperationException;
import com.research.tasktracker.service.InvalidRequestException;
import com.research.tasktracker.service.ProjectService;
import com.research.tasktracker.service.QuotaExceededException;
import com.research.tasktracker.service.ResourceNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AttachmentServiceTest {

    private static final String SUM = "a".repeat(64);

    private AttachmentRepository repo;
    private TaskRepository tasks;
    private AuditService audit;
    private AttachmentService service;
    private Task task;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        repo = Mockito.mock(AttachmentRepository.class);
        tasks = Mockito.mock(TaskRepository.class);
        audit = Mockito.mock(AuditService.class);
        service = new AttachmentService(repo, tasks, Mockito.mock(ProjectService.class), audit);
        Project p = new Project();
        p.setId(1L);
        task = new Task();
        task.setId(3L);
        task.setProject(p);
        Mockito.when(tasks.findById(3L)).thenReturn(Optional.of(task));
        Mockito.when(audit.currentPrincipal()).thenReturn("alice");
        Mockito.when(repo.save(Mockito.any(Attachment.class))).thenAnswer(inv -> {
            Attachment a = inv.getArgument(0);
            a.setId(10L);
            return a;
        });
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private AttachmentRequest req(String name, Long size) {
        AttachmentRequest r = new AttachmentRequest();
        r.setFilename(name);
        r.setSize(size);
        r.setMimeType("Text/Plain");
        r.setChecksum(SUM.toUpperCase());
        return r;
    }

    private Attachment existing(String uploader) {
        Attachment a = new Attachment();
        a.setId(10L);
        a.setTask(task);
        a.setUploader(uploader);
        Mockito.when(repo.findById(10L)).thenReturn(Optional.of(a));
        return a;
    }

    @Test
    void createStoresNormalizedMetadata() {
        AttachmentResponse r = service.create(3L, req(" a.txt ", 100L));
        assertEquals("a.txt", r.getFilename());
        assertEquals(100L, r.getSize());
        assertEquals("text/plain", r.getMimeType());
        assertEquals(SUM, r.getChecksum());
        assertEquals("alice", r.getUploader());
    }

    @Test
    void createRejectsInvalidMetadata() {
        assertThrows(InvalidRequestException.class, () -> service.create(3L, req("  ", 1L)));
        assertThrows(InvalidRequestException.class, () -> service.create(3L, req("a/b.txt", 1L)));
        assertThrows(InvalidRequestException.class, () -> service.create(3L, req("a.txt", 0L)));
        AttachmentRequest bad = req("a.txt", 1L);
        bad.setChecksum("xyz");
        assertThrows(InvalidRequestException.class, () -> service.create(3L, bad));
    }

    @Test
    void createOnMissingTaskIsNotFound() {
        Mockito.when(tasks.findById(9L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.create(9L, req("a.txt", 1L)));
    }

    @Test
    void taskQuotaOfTenFiles() {
        Mockito.when(repo.countByTaskId(3L)).thenReturn(9L);
        service.create(3L, req("a.txt", 1L));
        Mockito.when(repo.countByTaskId(3L)).thenReturn(10L);
        assertThrows(QuotaExceededException.class, () -> service.create(3L, req("a.txt", 1L)));
    }

    @Test
    void projectQuotaOf50Mb() {
        long max = AttachmentService.MAX_PROJECT_BYTES;
        Mockito.when(repo.sumSizeByProject(1L)).thenReturn(max - 10);
        service.create(3L, req("fits.bin", 10L));
        assertThrows(QuotaExceededException.class, () -> service.create(3L, req("big.bin", 11L)));
        assertThrows(QuotaExceededException.class, () -> service.create(3L, req("huge.bin", max + 1)));
    }

    @Test
    void deleteByOtherNonAdminForbiddenAndAuthorAllowed() {
        existing("zed");
        assertThrows(ForbiddenOperationException.class, () -> service.delete(3L, 10L));
        Attachment mine = existing("alice");
        service.delete(3L, 10L);
        Mockito.verify(repo).delete(mine);
    }

    @Test
    void deleteFromWrongTaskIsNotFound() {
        Task other = new Task();
        other.setId(4L);
        other.setProject(task.getProject());
        Mockito.when(tasks.findById(4L)).thenReturn(Optional.of(other));
        existing("alice");
        assertThrows(ResourceNotFoundException.class, () -> service.delete(4L, 10L));
    }

    @Test
    void usageReportsRemaining() {
        Mockito.when(repo.sumSizeByProject(1L)).thenReturn(1000L);
        Mockito.when(repo.countByProject(1L)).thenReturn(2L);
        AttachmentUsageResponse u = service.usage(1L);
        assertEquals(1000L, u.getUsedBytes());
        assertEquals(2L, u.getFileCount());
        assertEquals(AttachmentService.MAX_PROJECT_BYTES - 1000L, u.getRemainingBytes());
    }
}
