package com.research.tasktracker.service;

import com.research.tasktracker.dto.SlaBreachResponse;
import com.research.tasktracker.dto.SlaPolicyRequest;
import com.research.tasktracker.dto.SlaPolicyResponse;
import com.research.tasktracker.dto.SlaScanResultResponse;
import com.research.tasktracker.exception.ForbiddenOperationException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.ProjectMembership;
import com.research.tasktracker.model.ProjectRole;
import com.research.tasktracker.model.SlaBreach;
import com.research.tasktracker.model.SlaBreachType;
import com.research.tasktracker.model.SlaPolicy;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectMembershipRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SlaBreachRepository;
import com.research.tasktracker.repository.SlaPolicyRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class SlaService {

    private final SlaPolicyRepository slaPolicyRepository;
    private final SlaBreachRepository slaBreachRepository;
    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final ProjectMembershipRepository membershipRepository;
    private final MembershipService membershipService;

    public SlaService(SlaPolicyRepository slaPolicyRepository,
                      SlaBreachRepository slaBreachRepository,
                      ProjectRepository projectRepository,
                      TaskRepository taskRepository,
                      ProjectMembershipRepository membershipRepository,
                      MembershipService membershipService) {
        this.slaPolicyRepository = slaPolicyRepository;
        this.slaBreachRepository = slaBreachRepository;
        this.projectRepository = projectRepository;
        this.taskRepository = taskRepository;
        this.membershipRepository = membershipRepository;
        this.membershipService = membershipService;
    }

    public SlaPolicyResponse createPolicy(Long projectId, SlaPolicyRequest request) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
        requireManager(projectId);
        validate(request);
        if (slaPolicyRepository.existsByProjectIdAndPriority(projectId, request.getPriority())) {
            throw new IllegalArgumentException(
                    "An SLA policy for priority " + request.getPriority() + " already exists in this project");
        }
        SlaPolicy policy = new SlaPolicy();
        policy.setProject(project);
        policy.setPriority(request.getPriority());
        policy.setStartWithinHours(request.getStartWithinHours());
        policy.setResolveWithinHours(request.getResolveWithinHours());
        policy.setCreatedAt(LocalDateTime.now());
        SlaPolicy saved = slaPolicyRepository.save(policy);
        return toPolicyResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<SlaPolicyResponse> listPolicies(Long projectId) {
        projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
        membershipService.requireAccess(projectId);
        List<SlaPolicy> policies = slaPolicyRepository.findByProjectIdOrderByIdAsc(projectId);
        List<SlaPolicyResponse> responses = new ArrayList<>();
        for (SlaPolicy policy : policies) {
            responses.add(toPolicyResponse(policy));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public SlaPolicyResponse findById(Long id) {
        SlaPolicy policy = getPolicyOrThrow(id);
        Long projectId = policy.getProject() == null ? null : policy.getProject().getId();
        if (projectId != null) {
            membershipService.requireAccess(projectId);
        }
        return toPolicyResponse(policy);
    }

    public SlaPolicyResponse updatePolicy(Long id, SlaPolicyRequest request) {
        SlaPolicy policy = getPolicyOrThrow(id);
        Long projectId = policy.getProject() == null ? null : policy.getProject().getId();
        if (projectId == null) {
            throw new IllegalArgumentException("SLA policy is not associated with a project");
        }
        requireManager(projectId);
        validate(request);
        if (request.getPriority() != policy.getPriority()
                && slaPolicyRepository.existsByProjectIdAndPriority(projectId, request.getPriority())) {
            throw new IllegalArgumentException(
                    "An SLA policy for priority " + request.getPriority() + " already exists in this project");
        }
        policy.setPriority(request.getPriority());
        policy.setStartWithinHours(request.getStartWithinHours());
        policy.setResolveWithinHours(request.getResolveWithinHours());
        SlaPolicy saved = slaPolicyRepository.save(policy);
        return toPolicyResponse(saved);
    }

    public void deletePolicy(Long id) {
        SlaPolicy policy = getPolicyOrThrow(id);
        Long projectId = policy.getProject() == null ? null : policy.getProject().getId();
        if (projectId != null) {
            requireManager(projectId);
        }
        slaPolicyRepository.delete(policy);
    }

    @Transactional(readOnly = true)
    public List<SlaBreachResponse> listBreaches(Long projectId) {
        projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
        membershipService.requireAccess(projectId);
        List<SlaBreach> breaches = slaBreachRepository.findByProjectIdOrderByIdDesc(projectId);
        List<SlaBreachResponse> responses = new ArrayList<>();
        for (SlaBreach breach : breaches) {
            responses.add(toBreachResponse(breach));
        }
        return responses;
    }

    public SlaScanResultResponse scanProject(Long projectId) {
        projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
        requireManager(projectId);

        List<SlaPolicy> policies = slaPolicyRepository.findByProjectIdOrderByIdAsc(projectId);
        List<Task> tasks = taskRepository.findByProjectId(projectId);
        LocalDateTime now = LocalDateTime.now();
        List<SlaBreachResponse> detected = new ArrayList<>();

        if (tasks != null) {
            for (Task task : tasks) {
                if (task.getStatus() == TaskStatus.ARCHIVED) {
                    continue;
                }
                if (task.getCreatedAt() == null) {
                    continue;
                }
                TaskPriority priority = task.getPriority() == null ? TaskPriority.MEDIUM : task.getPriority();
                SlaPolicy policy = findPolicy(policies, priority);
                if (policy == null) {
                    continue;
                }

                if (isNotStarted(task.getStatus())) {
                    LocalDateTime startDeadline = task.getCreatedAt().plusHours(policy.getStartWithinHours());
                    if (now.isAfter(startDeadline)
                            && !slaBreachRepository.existsByTaskIdAndBreachType(task.getId(), SlaBreachType.START)) {
                        detected.add(recordBreachAndEscalate(task, policy, SlaBreachType.START, now));
                    }
                }

                if (isNotResolved(task.getStatus())) {
                    LocalDateTime resolveDeadline = task.getCreatedAt().plusHours(policy.getResolveWithinHours());
                    if (now.isAfter(resolveDeadline)
                            && !slaBreachRepository.existsByTaskIdAndBreachType(task.getId(), SlaBreachType.RESOLVE)) {
                        detected.add(recordBreachAndEscalate(task, policy, SlaBreachType.RESOLVE, now));
                    }
                }
            }
        }

        SlaScanResultResponse response = new SlaScanResultResponse();
        response.setProjectId(projectId);
        response.setBreachesDetected(detected.size());
        response.setBreaches(detected);
        return response;
    }

    private SlaBreachResponse recordBreachAndEscalate(Task task, SlaPolicy policy,
                                                      SlaBreachType type, LocalDateTime now) {
        TaskPriority original = task.getPriority() == null ? TaskPriority.MEDIUM : task.getPriority();
        TaskPriority escalated = escalate(original);
        Long projectId = policy.getProject() == null ? null : policy.getProject().getId();
        String ownerEmail = projectId == null ? null : findProjectOwner(projectId);

        task.setPriority(escalated);
        if (ownerEmail != null) {
            task.setAssigneeEmail(ownerEmail);
        }
        taskRepository.save(task);

        SlaBreach breach = new SlaBreach();
        breach.setTaskId(task.getId());
        breach.setProjectId(projectId);
        breach.setPolicyId(policy.getId());
        breach.setBreachType(type);
        breach.setDetectedAt(now);
        breach.setPreviousPriority(original);
        breach.setEscalatedPriority(escalated);
        breach.setReassignedTo(ownerEmail);
        SlaBreach saved = slaBreachRepository.save(breach);
        return toBreachResponse(saved);
    }

    private TaskPriority escalate(TaskPriority current) {
        if (current == null) {
            return TaskPriority.HIGH;
        }
        if (current == TaskPriority.LOW) {
            return TaskPriority.MEDIUM;
        }
        if (current == TaskPriority.MEDIUM) {
            return TaskPriority.HIGH;
        }
        if (current == TaskPriority.HIGH) {
            return TaskPriority.URGENT;
        }
        return TaskPriority.URGENT;
    }

    private boolean isNotStarted(TaskStatus status) {
        return status == TaskStatus.BACKLOG || status == TaskStatus.TODO;
    }

    private boolean isNotResolved(TaskStatus status) {
        return status != TaskStatus.DONE && status != TaskStatus.ARCHIVED;
    }

    private SlaPolicy findPolicy(List<SlaPolicy> policies, TaskPriority priority) {
        if (policies == null) {
            return null;
        }
        for (SlaPolicy policy : policies) {
            if (policy.getPriority() == priority) {
                return policy;
            }
        }
        return null;
    }

    private String findProjectOwner(Long projectId) {
        List<ProjectMembership> memberships = membershipRepository.findByProjectIdOrderByIdAsc(projectId);
        if (memberships == null) {
            return null;
        }
        for (ProjectMembership membership : memberships) {
            if (membership.getRole() == ProjectRole.OWNER) {
                return membership.getUserEmail();
            }
        }
        return null;
    }

    private void validate(SlaPolicyRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("SLA policy request must not be null");
        }
        if (request.getPriority() == null) {
            throw new IllegalArgumentException("Priority is required");
        }
        if (request.getStartWithinHours() == null || request.getStartWithinHours() <= 0) {
            throw new IllegalArgumentException("startWithinHours must be at least 1");
        }
        if (request.getResolveWithinHours() == null || request.getResolveWithinHours() <= 0) {
            throw new IllegalArgumentException("resolveWithinHours must be at least 1");
        }
        if (request.getResolveWithinHours() < request.getStartWithinHours()) {
            throw new IllegalArgumentException(
                    "resolveWithinHours must be greater than or equal to startWithinHours");
        }
    }

    private void requireManager(Long projectId) {
        if (projectId == null) {
            return;
        }
        membershipService.requireAccess(projectId);
        if (isAdmin()) {
            return;
        }
        long count = membershipRepository.countByProjectId(projectId);
        if (count == 0) {
            return;
        }
        String user = currentUserEmail();
        if (user == null) {
            throw new ForbiddenOperationException("Authentication is required to manage SLA policies");
        }
        ProjectMembership membership = membershipService.findByProjectAndEmail(projectId, user);
        if (membership == null || (membership.getRole() != ProjectRole.OWNER
                && membership.getRole() != ProjectRole.MAINTAINER)) {
            throw new ForbiddenOperationException(
                    "Only project owners or maintainers may manage SLA policies");
        }
    }

    private SlaPolicy getPolicyOrThrow(Long id) {
        return slaPolicyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("SLA policy not found with id: " + id));
    }

    private String currentUserEmail() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        String name = authentication.getName();
        if (name == null || name.trim().isEmpty() || "anonymousUser".equals(name)) {
            return null;
        }
        return name;
    }

    private boolean isAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return false;
        }
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            if ("ROLE_ADMIN".equals(authority.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    private SlaPolicyResponse toPolicyResponse(SlaPolicy policy) {
        return new SlaPolicyResponse(
                policy.getId(),
                policy.getProject() == null ? null : policy.getProject().getId(),
                policy.getPriority(),
                policy.getStartWithinHours(),
                policy.getResolveWithinHours(),
                policy.getCreatedAt());
    }

    private SlaBreachResponse toBreachResponse(SlaBreach breach) {
        SlaBreachResponse response = new SlaBreachResponse();
        response.setId(breach.getId());
        response.setTaskId(breach.getTaskId());
        response.setProjectId(breach.getProjectId());
        response.setPolicyId(breach.getPolicyId());
        response.setBreachType(breach.getBreachType());
        response.setDetectedAt(breach.getDetectedAt());
        response.setPreviousPriority(breach.getPreviousPriority());
        response.setEscalatedPriority(breach.getEscalatedPriority());
        response.setReassignedTo(breach.getReassignedTo());
        return response;
    }
}
