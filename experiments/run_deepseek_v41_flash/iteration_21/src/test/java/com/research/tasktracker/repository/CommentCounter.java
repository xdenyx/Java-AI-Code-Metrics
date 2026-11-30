package com.research.tasktracker.repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

public final class CommentCounter {

    private CommentCounter() {
    }

    public static long count(MockMvc mockMvc, Long taskId) throws Exception {
        String body = mockMvc.perform(get("/api/tasks/" + taskId + "/comments")
                        .with(user("commenter@example.com").roles("MEMBER")))
                .andReturn().getResponse().getContentAsString();
        ObjectMapper mapper = new ObjectMapper();
        return mapper.readTree(body).size();
    }
}
