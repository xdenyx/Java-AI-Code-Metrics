package com.research.tasktracker.service;

import com.research.tasktracker.dto.SlaPolicyRequest;
import com.research.tasktracker.dto.SlaPolicyResponse;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.event.TaskSlaBreachedEvent;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.SlaPolicy;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.SlaPolicyRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class SlaService {

    private final SlaPolicyRepository slaPolicyRepository;
    private final ProjectService projectService;
    private final TaskRepository taskRepository;
    private final TaskService taskService;
    private final AuditLogService auditLogService;
    private final ApplicationEventPublisher eventPublisher;

    public SlaService(SlaPolicyRepository slaPolicyRepository,
                      ProjectService projectService,
                      TaskRepository taskRepository,
                      TaskService taskService,
                      AuditLogService auditLogService,
                      ApplicationEventPublisher eventPublisher) {
        this.slaPolicyRepository = slaPolicyRepository;
        this.projectService = projectService;
        this.taskRepository = taskRepository;
        this.taskService = taskService;
        this.auditLogService = auditLogService;
        this.eventPublisher = eventPublisher;
    }

    public SlaPolicyResponse createSlaPolicy(Long projectId, SlaPolicyRequest request) {
        Project project = projectService.findProjectEntity(projectId);
        validateSlaPolicyRequest(request);

        if (slaPolicyRepository.existsByProjectIdAndPriority(projectId, request.getPriority())) {
            throw new IllegalArgumentException("SLA policy for priority " + request.getPriority() + " already exists in project");
        }

        SlaPolicy policy = new SlaPolicy(
                project,
                request.getPriority(),
                request.getResponseTimeHours(),
                request.getResolutionTimeHours()
        );

        project.addSlaPolicy(policy);
        SlaPolicy saved = slaPolicyRepository.save(policy);

        auditLogService.log("SlaPolicy", saved.getId(), "CREATE",
                "Created SLA policy for priority " + saved.getPriority() + " (response: "
                        + saved.getResponseTimeHours() + "h, resolution: " + saved.getResolutionTimeHours() + "h) in project id: " + projectId);

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<SlaPolicyResponse> getSlaPoliciesByProjectId(Long projectId) {
        projectService.findProjectEntity(projectId);
        List<SlaPolicy> policies = slaPolicyRepository.findByProjectId(projectId);
        List<SlaPolicyResponse> responses = new ArrayList<SlaPolicyResponse>();
        for (SlaPolicy p : policies) {
            responses.add(mapToResponse(p));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public SlaPolicyResponse getSlaPolicyById(Long projectId, Long policyId) {
        if (projectId != null) {
            projectService.findProjectEntity(projectId);
        }
        SlaPolicy policy = findSlaPolicyEntity(policyId);
        if (projectId != null && !policy.getProject().getId().equals(projectId)) {
            throw new ResourceNotFoundException("SLA policy with id " + policyId + " does not belong to project " + projectId);
        }
        return mapToResponse(policy);
    }

    public SlaPolicyResponse updateSlaPolicy(Long projectId, Long policyId, SlaPolicyRequest request) {
        if (projectId != null) {
            projectService.findProjectEntity(projectId);
        }
        SlaPolicy policy = findSlaPolicyEntity(policyId);
        if (projectId != null && !policy.getProject().getId().equals(projectId)) {
            throw new ResourceNotFoundException("SLA policy with id " + policyId + " does not belong to project " + projectId);
        }

        validateSlaPolicyRequest(request);

        if (slaPolicyRepository.existsByProjectIdAndPriorityAndIdNot(policy.getProject().getId(), request.getPriority(), policyId)) {
            throw new IllegalArgumentException("SLA policy for priority " + request.getPriority() + " already exists in project");
        }

        policy.setPriority(request.getPriority());
        policy.setResponseTimeHours(request.getResponseTimeHours());
        policy.setResolutionTimeHours(request.getResolutionTimeHours());

        SlaPolicy updated = slaPolicyRepository.save(policy);

        auditLogService.log("SlaPolicy", updated.getId(), "UPDATE",
                "Updated SLA policy id: " + updated.getId() + " for priority " + updated.getPriority());

        return mapToResponse(updated);
    }

    public void deleteSlaPolicy(Long projectId, Long policyId) {
        if (projectId != null) {
            projectService.findProjectEntity(projectId);
        }
        SlaPolicy policy = findSlaPolicyEntity(policyId);
        if (projectId != null && !policy.getProject().getId().equals(projectId)) {
            throw new ResourceNotFoundException("SLA policy with id " + policyId + " does not belong to project " + projectId);
        }

        Long deletedId = policy.getId();
        Long projectRefId = policy.getProject().getId();
        policy.getProject().removeSlaPolicy(policy);
        slaPolicyRepository.delete(policy);

        auditLogService.log("SlaPolicy", deletedId, "DELETE",
                "Deleted SLA policy id: " + deletedId + " from project id: " + projectRefId);
    }

    public List<TaskResponse> checkAndEscalateSlaBreaches() {
        List<Task> allTasks = taskRepository.findAll();
        return escalateBreachesForTasks(allTasks);
    }

    public List<TaskResponse> checkAndEscalateSlaBreaches(Long projectId) {
        projectService.findProjectEntity(projectId);
        List<Task> tasks = taskRepository.findByProjectId(projectId);
        return escalateBreachesForTasks(tasks);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getSlaBreachedTasks(Long projectId) {
        List<Task> tasks;
        if (projectId != null) {
            projectService.findProjectEntity(projectId);
            tasks = taskRepository.findByProjectId(projectId);
        } else {
            tasks = taskRepository.findAll();
        }

        List<TaskResponse> result = new ArrayList<TaskResponse>();
        for (Task t : tasks) {
            if (t.isSlaBreached()) {
                result.add(taskService.mapToResponse(t));
            }
        }
        return result;
    }

    private List<TaskResponse> escalateBreachesForTasks(List<Task> tasks) {
        List<TaskResponse> escalatedTasks = new ArrayList<TaskResponse>();
        LocalDateTime now = LocalDateTime.now();

        for (Task task : tasks) {
            if (task.getStatus() == TaskStatus.DONE || task.getStatus() == TaskStatus.ARCHIVED) {
                continue;
            }

            Project project = task.getProject();
            if (project == null) {
                continue;
            }

            Optional<SlaPolicy> policyOpt = slaPolicyRepository.findByProjectIdAndPriority(project.getId(), task.getPriority());
            if (!policyOpt.isPresent()) {
                continue;
            }

            SlaPolicy policy = policyOpt.get();
            LocalDateTime taskCreatedAt = task.getCreatedAt() != null ? task.getCreatedAt() : now;

            boolean isStarted = task.getStartedAt() != null || (task.getStatus() != TaskStatus.BACKLOG && task.getStatus() != TaskStatus.TODO);
            boolean responseBreached = !isStarted && now.isAfter(taskCreatedAt.plusHours(policy.getResponseTimeHours()));
            boolean resolutionBreached = now.isAfter(taskCreatedAt.plusHours(policy.getResolutionTimeHours()));

            if (responseBreached || resolutionBreached) {
                if (!task.isEscalated()) {
                    TaskPriority oldPriority = task.getPriority();
                    TaskPriority newPriority = escalatePriority(oldPriority);
                    task.setPriority(newPriority);

                    String ownerEmail = project.getOwnerEmail();
                    if (ownerEmail == null || ownerEmail.trim().isEmpty()) {
                        ownerEmail = "admin@example.com";
                    } else {
                        ownerEmail = ownerEmail.trim();
                    }

                    String previousAssignee = task.getAssigneeEmail();
                    task.setAssigneeEmail(ownerEmail);
                    task.setSlaBreached(true);
                    task.setEscalated(true);
                    task.setEscalatedAt(now);

                    Task savedTask = taskRepository.save(task);

                    auditLogService.log("Task", savedTask.getId(), "SLA_ESCALATION",
                            "SLA breached for task '" + savedTask.getTitle() + "' (ID: " + savedTask.getId() + "). "
                                    + "Priority escalated from " + oldPriority + " to " + newPriority
                                    + " and reassigned from " + previousAssignee + " to project owner " + ownerEmail);

                    eventPublisher.publishEvent(new TaskSlaBreachedEvent(
                            savedTask.getId(),
                            savedTask.getTitle(),
                            project.getId(),
                            oldPriority,
                            newPriority,
                            ownerEmail,
                            now
                    ));

                    escalatedTasks.add(taskService.mapToResponse(savedTask));
                }
            }
        }
        return escalatedTasks;
    }

    private TaskPriority escalatePriority(TaskPriority current) {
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

    public SlaPolicy findSlaPolicyEntity(Long policyId) {
        return slaPolicyRepository.findById(policyId)
                .orElseThrow(() -> new ResourceNotFoundException("SLA policy not found with id: " + policyId));
    }

    private void validateSlaPolicyRequest(SlaPolicyRequest request) {
        if (request.getPriority() == null) {
            throw new IllegalArgumentException("Task priority is required");
        }
        if (request.getResponseTimeHours() == null || request.getResponseTimeHours() < 1) {
            throw new IllegalArgumentException("Response time must be at least 1 hour");
        }
        if (request.getResolutionTimeHours() == null || request.getResolutionTimeHours() < 1) {
            throw new IllegalArgumentException("Resolution time must be at least 1 hour");
        }
        if (request.getResponseTimeHours() > request.getResolutionTimeHours()) {
            throw new IllegalArgumentException("Response time cannot exceed resolution time");
        }
    }

    public SlaPolicyResponse mapToResponse(SlaPolicy policy) {
        return new SlaPolicyResponse(
                policy.getId(),
                policy.getProject() != null ? policy.getProject().getId() : null,
                policy.getPriority(),
                policy.getResponseTimeHours(),
                policy.getResolutionTimeHours(),
                policy.getCreatedAt(),
                policy.getUpdatedAt()
        );
    }
}
