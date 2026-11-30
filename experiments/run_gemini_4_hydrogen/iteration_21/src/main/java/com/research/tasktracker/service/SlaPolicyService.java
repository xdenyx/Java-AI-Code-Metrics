package com.research.tasktracker.service;

import com.research.tasktracker.dto.SlaBreachItemResponse;
import com.research.tasktracker.dto.SlaCheckResponse;
import com.research.tasktracker.dto.SlaPolicyRequest;
import com.research.tasktracker.dto.SlaPolicyResponse;
import com.research.tasktracker.event.TaskAssignedEvent;
import com.research.tasktracker.exception.DuplicateResourceException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.SlaPolicy;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.SlaPolicyRepository;
import com.research.tasktracker.repository.TaskRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class SlaPolicyService {

    private final SlaPolicyRepository slaPolicyRepository;
    private final ProjectService projectService;
    private final TaskRepository taskRepository;
    private final AuditLogService auditLogService;
    private final ApplicationEventPublisher eventPublisher;

    @Autowired
    public SlaPolicyService(
            SlaPolicyRepository slaPolicyRepository,
            ProjectService projectService,
            TaskRepository taskRepository,
            AuditLogService auditLogService,
            ApplicationEventPublisher eventPublisher) {
        this.slaPolicyRepository = slaPolicyRepository;
        this.projectService = projectService;
        this.taskRepository = taskRepository;
        this.auditLogService = auditLogService;
        this.eventPublisher = eventPublisher;
    }

    public SlaPolicyResponse createSlaPolicy(Long projectId, SlaPolicyRequest request) {
        Project project = projectService.findProjectEntityById(projectId);
        validateSlaPolicyRequest(request);

        if (slaPolicyRepository.existsByProjectIdAndPriority(projectId, request.getPriority())) {
            throw new DuplicateResourceException(
                    "SLA policy for priority " + request.getPriority() + " already exists in project " + projectId
            );
        }

        boolean autoEscalate = request.getAutoEscalatePriority() == null || request.getAutoEscalatePriority();
        boolean reassignToOwner = request.getReassignToOwner() == null || request.getReassignToOwner();

        SlaPolicy policy = new SlaPolicy(
                project,
                request.getPriority(),
                request.getStartWithinHours(),
                request.getResolveWithinHours(),
                autoEscalate,
                reassignToOwner
        );
        SlaPolicy saved = slaPolicyRepository.save(policy);
        if (project.getSlaPolicies() != null) {
            project.getSlaPolicies().add(saved);
        }

        if (auditLogService != null) {
            auditLogService.record(
                    "SlaPolicy",
                    saved.getId(),
                    AuditAction.CREATE,
                    "Created SLA policy priority=" + saved.getPriority()
                            + ", startWithinHours=" + saved.getStartWithinHours()
                            + ", resolveWithinHours=" + saved.getResolveWithinHours()
                            + " in projectId=" + projectId
            );
        }

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<SlaPolicyResponse> getSlaPoliciesByProjectId(Long projectId) {
        projectService.findProjectEntityById(projectId);
        List<SlaPolicy> policies = slaPolicyRepository.findByProjectIdOrderByPriorityAscIdAsc(projectId);
        List<SlaPolicyResponse> responses = new ArrayList<>();
        for (SlaPolicy policy : policies) {
            responses.add(mapToResponse(policy));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public SlaPolicyResponse getSlaPolicyById(Long projectId, Long policyId) {
        projectService.findProjectEntityById(projectId);
        SlaPolicy policy = findPolicyByIdAndProjectId(policyId, projectId);
        return mapToResponse(policy);
    }

    public SlaPolicyResponse updateSlaPolicy(Long projectId, Long policyId, SlaPolicyRequest request) {
        projectService.findProjectEntityById(projectId);
        SlaPolicy policy = findPolicyByIdAndProjectId(policyId, projectId);
        validateSlaPolicyRequest(request);

        if (slaPolicyRepository.existsByProjectIdAndPriorityAndIdNot(projectId, request.getPriority(), policyId)) {
            throw new DuplicateResourceException(
                    "SLA policy for priority " + request.getPriority() + " already exists in project " + projectId
            );
        }

        TaskPriority oldPriority = policy.getPriority();
        Integer oldStart = policy.getStartWithinHours();
        Integer oldResolve = policy.getResolveWithinHours();

        policy.setPriority(request.getPriority());
        policy.setStartWithinHours(request.getStartWithinHours());
        policy.setResolveWithinHours(request.getResolveWithinHours());
        if (request.getAutoEscalatePriority() != null) {
            policy.setAutoEscalatePriority(request.getAutoEscalatePriority());
        }
        if (request.getReassignToOwner() != null) {
            policy.setReassignToOwner(request.getReassignToOwner());
        }
        policy.setUpdatedAt(LocalDateTime.now());
        SlaPolicy updated = slaPolicyRepository.save(policy);

        if (auditLogService != null) {
            auditLogService.record(
                    "SlaPolicy",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Updated SLA policy priority from " + oldPriority + " to " + updated.getPriority()
                            + ", startWithinHours from " + oldStart + " to " + updated.getStartWithinHours()
                            + ", resolveWithinHours from " + oldResolve + " to " + updated.getResolveWithinHours()
            );
        }

        return mapToResponse(updated);
    }

    public void deleteSlaPolicy(Long projectId, Long policyId) {
        Project project = projectService.findProjectEntityById(projectId);
        SlaPolicy policy = findPolicyByIdAndProjectId(policyId, projectId);
        TaskPriority priority = policy.getPriority();
        if (project.getSlaPolicies() != null) {
            project.getSlaPolicies().removeIf(p -> Objects.equals(p.getId(), policyId));
        }
        slaPolicyRepository.delete(policy);

        if (auditLogService != null) {
            auditLogService.record(
                    "SlaPolicy",
                    policyId,
                    AuditAction.DELETE,
                    "Deleted SLA policy priority=" + priority + " from projectId=" + projectId
            );
        }
    }

    public SlaCheckResponse detectAndEscalateSlaBreaches(Long projectId) {
        return detectAndEscalateSlaBreaches(projectId, LocalDateTime.now());
    }

    public SlaCheckResponse detectAndEscalateSlaBreaches(Long projectId, LocalDateTime referenceTime) {
        if (projectId != null) {
            projectService.findProjectEntityById(projectId);
        }
        LocalDateTime effectiveTime = referenceTime != null ? referenceTime : LocalDateTime.now();

        List<Task> tasks = projectId != null
                ? new ArrayList<>(taskRepository.findByProjectId(projectId))
                : new ArrayList<>(taskRepository.findAll());
        tasks.sort(Comparator.comparing(Task::getId, Comparator.nullsLast(Comparator.naturalOrder())));

        List<SlaPolicy> policies = projectId != null
                ? slaPolicyRepository.findByProjectIdOrderByPriorityAscIdAsc(projectId)
                : slaPolicyRepository.findAll();

        Map<Long, Map<TaskPriority, SlaPolicy>> policyByProjectAndPriority = new HashMap<>();
        for (SlaPolicy policy : policies) {
            if (policy != null && policy.getProject() != null && policy.getProject().getId() != null && policy.getPriority() != null) {
                policyByProjectAndPriority
                        .computeIfAbsent(policy.getProject().getId(), k -> new EnumMap<>(TaskPriority.class))
                        .put(policy.getPriority(), policy);
            }
        }

        int evaluatedCount = 0;
        List<SlaBreachItemResponse> breaches = new ArrayList<>();

        for (Task task : tasks) {
            if (task == null || task.getProject() == null || task.getProject().getId() == null) {
                continue;
            }
            if (task.getStatus() == TaskStatus.DONE || task.getStatus() == TaskStatus.ARCHIVED) {
                continue;
            }
            evaluatedCount++;

            if (task.isSlaBreached()) {
                continue;
            }

            TaskPriority effectivePriority = task.getPriority() != null ? task.getPriority() : TaskPriority.MEDIUM;
            Map<TaskPriority, SlaPolicy> projectPolicies = policyByProjectAndPriority.get(task.getProject().getId());
            if (projectPolicies == null) {
                continue;
            }
            SlaPolicy policy = projectPolicies.get(effectivePriority);
            if (policy == null || task.getCreatedAt() == null) {
                continue;
            }

            boolean notStarted = task.getStartedAt() == null
                    && (task.getStatus() == TaskStatus.BACKLOG
                    || task.getStatus() == TaskStatus.TODO
                    || task.getStatus() == TaskStatus.BLOCKED);
            boolean startBreached = notStarted
                    && effectiveTime.isAfter(task.getCreatedAt().plusHours(policy.getStartWithinHours()));
            boolean resolutionBreached = task.getResolvedAt() == null
                    && effectiveTime.isAfter(task.getCreatedAt().plusHours(policy.getResolveWithinHours()));

            if (!startBreached && !resolutionBreached) {
                continue;
            }

            String breachReason;
            if (startBreached && resolutionBreached) {
                breachReason = "START_AND_RESOLUTION_SLA_BREACHED";
            } else if (startBreached) {
                breachReason = "START_SLA_BREACHED";
            } else {
                breachReason = "RESOLUTION_SLA_BREACHED";
            }

            TaskPriority previousPriority = effectivePriority;
            TaskPriority newPriority = previousPriority;
            boolean escalated = false;
            if (policy.isAutoEscalatePriority()) {
                TaskPriority escalatedPriority = escalatePriority(previousPriority);
                if (escalatedPriority != previousPriority) {
                    task.setPriority(escalatedPriority);
                    newPriority = escalatedPriority;
                    escalated = true;
                }
            }

            String previousAssignee = task.getAssigneeEmail();
            String newAssignee = previousAssignee;
            boolean reassigned = false;
            String ownerEmail = task.getProject().getOwnerEmail();
            if (policy.isReassignToOwner() && hasText(ownerEmail)) {
                String normalizedOwner = ownerEmail.trim();
                if (!equalsIgnoreCaseTrimmed(previousAssignee, normalizedOwner)) {
                    task.setAssigneeEmail(normalizedOwner);
                    newAssignee = normalizedOwner;
                    reassigned = true;
                }
            }

            task.setSlaBreached(true);
            task.setSlaBreachedAt(effectiveTime);
            Task savedTask = taskRepository.save(task);

            if (auditLogService != null) {
                auditLogService.record(
                        "Task",
                        savedTask.getId(),
                        AuditAction.UPDATE,
                        "SLA breach detected (" + breachReason + "): priority "
                                + previousPriority + " -> " + newPriority
                                + ", assignee '" + previousAssignee + "' -> '" + newAssignee + "'"
                );
            }

            if (reassigned && eventPublisher != null) {
                eventPublisher.publishEvent((Object) new TaskAssignedEvent(
                        this,
                        savedTask.getId(),
                        savedTask.getProject().getId(),
                        savedTask.getTitle(),
                        newAssignee,
                        savedTask.getDueDate(),
                        newPriority,
                        effectiveTime
                ));
            }

            breaches.add(new SlaBreachItemResponse(
                    savedTask.getId(),
                    savedTask.getProject().getId(),
                    savedTask.getTitle(),
                    breachReason,
                    previousPriority,
                    newPriority,
                    previousAssignee,
                    newAssignee,
                    escalated,
                    reassigned,
                    effectiveTime
            ));
        }

        return new SlaCheckResponse(
                projectId,
                effectiveTime,
                evaluatedCount,
                breaches.size(),
                breaches
        );
    }

    public TaskPriority escalatePriority(TaskPriority current) {
        if (current == null) {
            return TaskPriority.MEDIUM;
        }
        switch (current) {
            case LOW:
                return TaskPriority.MEDIUM;
            case MEDIUM:
                return TaskPriority.HIGH;
            case HIGH:
            case URGENT:
            default:
                return TaskPriority.URGENT;
        }
    }

    private void validateSlaPolicyRequest(SlaPolicyRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("SLA policy request is required");
        }
        if (request.getPriority() == null) {
            throw new IllegalArgumentException("Priority is required");
        }
        if (request.getStartWithinHours() == null || request.getStartWithinHours() <= 0) {
            throw new IllegalArgumentException("Start within hours must be greater than 0");
        }
        if (request.getResolveWithinHours() == null || request.getResolveWithinHours() <= 0) {
            throw new IllegalArgumentException("Resolve within hours must be greater than 0");
        }
        if (request.getResolveWithinHours() < request.getStartWithinHours()) {
            throw new IllegalArgumentException("Resolve within hours must be greater than or equal to start within hours");
        }
    }

    private SlaPolicy findPolicyByIdAndProjectId(Long policyId, Long projectId) {
        return slaPolicyRepository.findByIdAndProjectId(policyId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "SLA policy not found with id: " + policyId + " for project id: " + projectId));
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private boolean equalsIgnoreCaseTrimmed(String a, String b) {
        if (a == null && b == null) {
            return true;
        }
        if (a == null || b == null) {
            return false;
        }
        return a.trim().equalsIgnoreCase(b.trim());
    }

    private SlaPolicyResponse mapToResponse(SlaPolicy policy) {
        Long projectId = policy.getProject() != null ? policy.getProject().getId() : null;
        return new SlaPolicyResponse(
                policy.getId(),
                projectId,
                policy.getPriority(),
                policy.getStartWithinHours(),
                policy.getResolveWithinHours(),
                policy.isAutoEscalatePriority(),
                policy.isReassignToOwner(),
                policy.getCreatedAt(),
                policy.getUpdatedAt()
        );
    }
}
