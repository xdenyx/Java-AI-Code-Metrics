package com.research.tasktracker.service;

import com.research.tasktracker.dto.SlaCheckResponse;
import com.research.tasktracker.dto.SlaPolicyRequest;
import com.research.tasktracker.dto.SlaPolicyResponse;
import com.research.tasktracker.event.TaskAssignedEvent;
import com.research.tasktracker.model.ProjectMember;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.SlaPolicy;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectMemberRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SlaPolicyRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
public class SlaService {

    private final SlaPolicyRepository policies;
    private final TaskRepository tasks;
    private final ProjectMemberRepository members;
    private final ProjectRepository projects;
    private final MembershipService membership;
    private final AuditService auditService;
    private final ApplicationEventPublisher publisher;

    public SlaService(SlaPolicyRepository policies, TaskRepository tasks,
                      ProjectMemberRepository members, ProjectRepository projects,
                      MembershipService membership, AuditService auditService,
                      ApplicationEventPublisher publisher) {
        this.policies = policies;
        this.tasks = tasks;
        this.members = members;
        this.projects = projects;
        this.membership = membership;
        this.auditService = auditService;
        this.publisher = publisher;
    }

    @Transactional
    public SlaPolicyResponse upsert(Long projectId, TaskPriority priority, SlaPolicyRequest request) {
        requireProject(projectId);
        membership.requireOwnerOrAdmin(projectId);
        Integer start = request == null ? null : request.getStartWithinMinutes();
        Integer resolve = request == null ? null : request.getResolveWithinMinutes();
        if (start == null || resolve == null || start < 1 || resolve < 1) {
            throw new InvalidRequestException("startWithinMinutes and resolveWithinMinutes must be at least 1");
        }
        if (start > resolve) {
            throw new InvalidRequestException("startWithinMinutes must not exceed resolveWithinMinutes");
        }
        SlaPolicy policy = policies.findByProjectIdAndPriority(projectId, priority).orElse(null);
        boolean created = policy == null;
        if (created) {
            policy = new SlaPolicy();
            policy.setProjectId(projectId);
            policy.setPriority(priority);
        }
        policy.setStartWithinMinutes(start);
        policy.setResolveWithinMinutes(resolve);
        SlaPolicy saved = policies.save(policy);
        auditService.record("SlaPolicy", saved.getId(), created ? "CREATE" : "UPDATE",
                "projectId=" + projectId + ", priority=" + priority);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<SlaPolicyResponse> list(Long projectId) {
        requireProject(projectId);
        List<SlaPolicyResponse> result = new ArrayList<>();
        for (SlaPolicy p : policies.findByProjectIdOrderByIdAsc(projectId)) {
            result.add(toResponse(p));
        }
        return result;
    }

    @Transactional
    public void delete(Long projectId, TaskPriority priority) {
        requireProject(projectId);
        membership.requireOwnerOrAdmin(projectId);
        SlaPolicy policy = policies.findByProjectIdAndPriority(projectId, priority)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No SLA policy for priority " + priority));
        policies.delete(policy);
        auditService.record("SlaPolicy", policy.getId(), "DELETE",
                "projectId=" + projectId + ", priority=" + priority);
    }

    @Transactional
    public SlaCheckResponse check(Long projectId) {
        return check(projectId, LocalDateTime.now());
    }

    /**
     * Detects SLA breaches of the project's open tasks, escalates their priority by one level
     * and reassigns them to the project owner. Each breach type is handled once per task.
     */
    @Transactional
    public SlaCheckResponse check(Long projectId, LocalDateTime now) {
        requireProject(projectId);
        membership.requireOwnerOrAdmin(projectId);
        Map<TaskPriority, SlaPolicy> byPriority = new EnumMap<>(TaskPriority.class);
        for (SlaPolicy p : policies.findByProjectIdOrderByIdAsc(projectId)) {
            byPriority.put(p.getPriority(), p);
        }
        String owner = findOwner(projectId);
        SlaCheckResponse response = new SlaCheckResponse();
        response.setProjectId(projectId);
        int checked = 0;
        for (Task t : tasks.findByProjectId(projectId)) {
            TaskStatus st = t.getStatus();
            if (st == TaskStatus.DONE || st == TaskStatus.ARCHIVED || st == TaskStatus.BACKLOG) {
                continue;
            }
            checked++;
            SlaPolicy policy = byPriority.get(t.getPriority());
            if (policy == null || t.getCreatedAt() == null) {
                continue;
            }
            LocalDateTime created = t.getCreatedAt();
            boolean startBreach = !t.isSlaStartBreached() && st == TaskStatus.TODO
                    && now.isAfter(created.plusMinutes(policy.getStartWithinMinutes()));
            boolean resolveBreach = !t.isSlaResolveBreached()
                    && now.isAfter(created.plusMinutes(policy.getResolveWithinMinutes()));
            if (!startBreach && !resolveBreach) {
                continue;
            }
            TaskPriority before = t.getPriority();
            if (startBreach) {
                t.setSlaStartBreached(true);
            }
            if (resolveBreach) {
                t.setSlaResolveBreached(true);
            }
            t.setPriority(escalate(before));
            boolean reassigned = false;
            if (owner != null && !owner.equals(t.getAssigneeEmail())) {
                t.setAssigneeEmail(owner);
                reassigned = true;
            }
            tasks.save(t);
            auditService.record("Task", t.getId(), "SLA_ESCALATE",
                    "priority=" + before + "->" + t.getPriority() + ", start=" + startBreach
                            + ", resolve=" + resolveBreach + ", assignee=" + t.getAssigneeEmail());
            if (reassigned && publisher != null) {
                publisher.publishEvent(new TaskAssignedEvent(t.getId(), projectId, t.getTitle(), owner));
            }
            response.getEscalatedTaskIds().add(t.getId());
        }
        response.setChecked(checked);
        response.setEscalated(response.getEscalatedTaskIds().size());
        return response;
    }

    public static TaskPriority escalate(TaskPriority p) {
        if (p == null) {
            return TaskPriority.MEDIUM;
        }
        switch (p) {
            case LOW:
                return TaskPriority.MEDIUM;
            case MEDIUM:
                return TaskPriority.HIGH;
            default:
                return TaskPriority.URGENT;
        }
    }

    private String findOwner(Long projectId) {
        List<ProjectMember> all = members.findByProjectIdOrderByIdAsc(projectId);
        if (all == null) {
            return null;
        }
        for (ProjectMember m : all) {
            if (m.getRole() == ProjectRole.OWNER) {
                return m.getUsername();
            }
        }
        return null;
    }

    private void requireProject(Long projectId) {
        if (!projects.existsById(projectId)) {
            throw new ResourceNotFoundException("Project not found with id " + projectId);
        }
    }

    private SlaPolicyResponse toResponse(SlaPolicy p) {
        SlaPolicyResponse r = new SlaPolicyResponse();
        r.setId(p.getId());
        r.setProjectId(p.getProjectId());
        r.setPriority(p.getPriority());
        r.setStartWithinMinutes(p.getStartWithinMinutes());
        r.setResolveWithinMinutes(p.getResolveWithinMinutes());
        return r;
    }
}
