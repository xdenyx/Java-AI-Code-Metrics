package com.research.tasktracker;

import com.research.tasktracker.dto.CommentRequest;
import com.research.tasktracker.dto.CommentResponse;
import com.research.tasktracker.event.TaskMentionedEvent;
import com.research.tasktracker.model.Comment;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.repository.CommentRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.service.AuditService;
import com.research.tasktracker.service.CommentService;
import com.research.tasktracker.service.ForbiddenOperationException;
import com.research.tasktracker.service.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CommentServiceTest {

    private CommentRepository comments;
    private TaskRepository tasks;
    private UserRepository users;
    private AuditService audit;
    private ApplicationEventPublisher publisher;
    private CommentService service;
    private Task task;

    @BeforeEach
    void setUp() {
        comments = Mockito.mock(CommentRepository.class);
        tasks = Mockito.mock(TaskRepository.class);
        users = Mockito.mock(UserRepository.class);
        audit = Mockito.mock(AuditService.class);
        publisher = Mockito.mock(ApplicationEventPublisher.class);
        service = new CommentService(comments, tasks, users, audit, publisher);
        task = new Task();
        task.setId(3L);
        task.setTitle("T");
        Mockito.when(audit.currentPrincipal()).thenReturn("alice");
        Mockito.when(comments.save(Mockito.any(Comment.class))).thenAnswer(inv -> {
            Comment c = inv.getArgument(0);
            if (c.getId() == null) {
                c.setId(10L);
            }
            return c;
        });
    }

    private CommentRequest req(String text) {
        CommentRequest r = new CommentRequest();
        r.setText(text);
        return r;
    }

    private Comment existing(String author, String text) {
        Comment c = new Comment();
        c.setId(10L);
        c.setTask(task);
        c.setAuthor(author);
        c.setText(text);
        Mockito.when(comments.findById(10L)).thenReturn(Optional.of(c));
        return c;
    }

    @Test
    void createPublishesEventsOnlyForExistingOtherUsers() {
        Mockito.when(tasks.findById(3L)).thenReturn(Optional.of(task));
        Mockito.when(users.existsByUsername("bobby")).thenReturn(true);
        Mockito.when(users.existsByUsername("ghost")).thenReturn(false);
        Mockito.when(users.existsByUsername("alice")).thenReturn(true);
        CommentResponse res = service.create(3L, req("cc @bobby @ghost @alice"));
        assertEquals("alice", res.getAuthor());
        assertEquals(3, res.getMentions().size());
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        Mockito.verify(publisher, Mockito.times(1)).publishEvent(captor.capture());
        assertEquals("bobby", ((TaskMentionedEvent) captor.getValue()).getMentionedUsername());
    }

    @Test
    void createOnMissingTaskThrowsNotFound() {
        Mockito.when(tasks.findById(3L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.create(3L, req("x")));
    }

    @Test
    void updateByNonAuthorIsForbidden() {
        existing("zed", "old");
        assertThrows(ForbiddenOperationException.class, () -> service.update(10L, req("new")));
    }

    @Test
    void updateNotifiesOnlyNewMentions() {
        existing("alice", "hi @bobby");
        Mockito.when(users.existsByUsername(Mockito.anyString())).thenReturn(true);
        service.update(10L, req("hi @bobby and @carol"));
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        Mockito.verify(publisher, Mockito.times(1)).publishEvent(captor.capture());
        assertEquals("carol", ((TaskMentionedEvent) captor.getValue()).getMentionedUsername());
    }

    @Test
    void deleteByOtherNonAdminIsForbidden() {
        existing("zed", "old");
        assertThrows(ForbiddenOperationException.class, () -> service.delete(10L));
    }

    @Test
    void deleteMissingIsNotFound() {
        Mockito.when(comments.findById(10L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.delete(10L));
    }

    @Test
    void deleteByAuthorSucceeds() {
        Comment c = existing("alice", "old");
        service.delete(10L);
        Mockito.verify(comments).delete(c);
    }
}
