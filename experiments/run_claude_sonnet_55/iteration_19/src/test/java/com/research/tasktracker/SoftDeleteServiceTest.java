package com.research.tasktracker;

import com.research.tasktracker.dto.CommentResponse;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.model.Comment;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.repository.CommentRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.service.AuditService;
import com.research.tasktracker.service.CommentService;
import com.research.tasktracker.service.ForbiddenOperationException;
import com.research.tasktracker.service.InvalidRequestException;
import com.research.tasktracker.service.ProjectService;
import com.research.tasktracker.service.ResourceNotFoundException;
import com.research.tasktracker.service.TaskService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SoftDeleteServiceTest {

    private TaskRepository tasks;
    private CommentRepository comments;
    private AuditService audit;
    private TaskService taskService;
    private CommentService commentService;
    private Project project;
    private Task task;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        tasks = Mockito.mock(TaskRepository.class);
        comments = Mockito.mock(CommentRepository.class);
        audit = Mockito.mock(AuditService.class);
        Mockito.when(audit.currentPrincipal()).thenReturn("alice");
        taskService = new TaskService(tasks, Mockito.mock(ProjectService.class), audit);
        commentService = new CommentService(comments, tasks, Mockito.mock(UserRepository.class), audit,
                Mockito.mock(ApplicationEventPublisher.class));
        project = new Project();
        project.setId(1L);
        task = new Task();
        task.setId(5L);
        task.setProject(project);
        task.setTitle("T");
        Mockito.when(tasks.findById(5L)).thenReturn(Optional.of(task));
        Mockito.when(tasks.save(Mockito.any(Task.class))).thenAnswer(inv -> inv.getArgument(0));
        Mockito.when(comments.save(Mockito.any(Comment.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void login(String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "alice", null, Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private Comment comment(String author) {
        Comment c = new Comment();
        c.setId(9L);
        c.setTask(task);
        c.setAuthor(author);
        c.setText("x");
        Mockito.when(comments.findById(9L)).thenReturn(Optional.of(c));
        return c;
    }

    @Test
    void archiveSetsDeletedAtAndHidesTask() {
        TaskResponse r = taskService.archive(5L);
        assertNotNull(r.getDeletedAt());
        assertThrows(ResourceNotFoundException.class, () -> taskService.findById(5L));
        assertThrows(ResourceNotFoundException.class, () -> taskService.archive(5L));
    }

    @Test
    void taskInArchivedProjectIsHidden() {
        project.setDeletedAt(LocalDateTime.now());
        assertThrows(ResourceNotFoundException.class, () -> taskService.findById(5L));
    }

    @Test
    void restoreRequiresAdmin() {
        task.setDeletedAt(LocalDateTime.now());
        login("MEMBER");
        assertThrows(ForbiddenOperationException.class, () -> taskService.restore(5L));
        login("ADMIN");
        assertNull(taskService.restore(5L).getDeletedAt());
    }

    @Test
    void restoreRules() {
        login("ADMIN");
        assertThrows(InvalidRequestException.class, () -> taskService.restore(5L));
        task.setDeletedAt(LocalDateTime.now());
        project.setDeletedAt(LocalDateTime.now());
        assertThrows(InvalidRequestException.class, () -> taskService.restore(5L));
        Mockito.when(tasks.findById(77L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> taskService.restore(77L));
    }

    @Test
    void listExcludesDeletedUnlessAdminIncludes() {
        Task gone = new Task();
        gone.setId(6L);
        gone.setProject(project);
        gone.setDeletedAt(LocalDateTime.now());
        Mockito.when(tasks.findByProjectId(1L)).thenReturn(Arrays.asList(task, gone));
        assertEquals(1, taskService.findByProject(1L).size());
        login("MEMBER");
        assertThrows(ForbiddenOperationException.class, () -> taskService.findByProject(1L, true));
        login("ADMIN");
        assertEquals(2, taskService.findByProject(1L, true).size());
    }

    @Test
    void commentArchiveByAuthorOrAdminOnly() {
        comment("zed");
        login("MEMBER");
        assertThrows(ForbiddenOperationException.class, () -> commentService.archive(9L));
        login("ADMIN");
        assertNotNull(commentService.archive(9L).getDeletedAt());
    }

    @Test
    void archivedCommentHiddenAndRestorable() {
        Comment c = comment("alice");
        Mockito.when(comments.findByTaskIdOrderByCreatedAtAscIdAsc(5L)).thenReturn(Collections.singletonList(c));
        login("MEMBER");
        commentService.archive(9L);
        List<CommentResponse> visible = commentService.list(5L);
        assertEquals(0, visible.size());
        assertThrows(ResourceNotFoundException.class, () -> commentService.archive(9L));
        assertThrows(ForbiddenOperationException.class, () -> commentService.restore(9L));
        login("ADMIN");
        assertEquals(1, commentService.list(5L, true).size());
        assertNull(commentService.restore(9L).getDeletedAt());
        assertThrows(InvalidRequestException.class, () -> commentService.restore(9L));
    }
}
