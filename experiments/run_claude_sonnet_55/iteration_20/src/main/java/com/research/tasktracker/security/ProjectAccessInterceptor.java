package com.research.tasktracker.security;

import com.research.tasktracker.service.MembershipService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Enforces project membership for every project-scoped endpoint. Missing resources
 * are left to the controllers (404).
 */
@Component
public class ProjectAccessInterceptor implements HandlerInterceptor {

    private static final Pattern PROJECT = Pattern.compile("^/api/projects/(\\d+)(/.*)?$");
    private static final Pattern TASK = Pattern.compile("^/api/tasks/(\\d+)(/.*)?$");
    private static final Pattern COMMENT = Pattern.compile("^/api/comments/(\\d+)(/.*)?$");
    private static final Pattern WORKLOG = Pattern.compile("^/api/worklogs/(\\d+)/?$");

    private final MembershipService membershipService;
    private final ProjectResolver resolver;

    public ProjectAccessInterceptor(MembershipService membershipService, ProjectResolver resolver) {
        this.membershipService = membershipService;
        this.resolver = resolver;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String path = request.getRequestURI();
        Long projectId = null;
        Matcher m = PROJECT.matcher(path);
        if (m.matches()) {
            projectId = parse(m.group(1));
        } else if ((m = TASK.matcher(path)).matches()) {
            Long id = parse(m.group(1));
            projectId = id == null ? null : resolver.projectOfTask(id);
        } else if ((m = COMMENT.matcher(path)).matches()) {
            Long id = parse(m.group(1));
            projectId = id == null ? null : resolver.projectOfComment(id);
        } else if ((m = WORKLOG.matcher(path)).matches()) {
            Long id = parse(m.group(1));
            projectId = id == null ? null : resolver.projectOfWorkLog(id);
        }
        if (projectId != null) {
            membershipService.requireAccess(projectId);
        }
        return true;
    }

    private Long parse(String s) {
        try {
            return Long.valueOf(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
