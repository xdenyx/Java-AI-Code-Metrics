package com.research.tasktracker.service;

import com.research.tasktracker.dto.AssigneeRequest;
import com.research.tasktracker.dto.PageResponse;
import com.research.tasktracker.dto.StatusTransitionRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.dto.TaskSearchCriteria;
import com.research.tasktracker.exception.ForbiddenOperationException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.mapper.DtoMapper;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskComment;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.event.TaskAssignedEvent;
import com.research.tasktracker.model.event.TaskOverdueEvent;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskCommentRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.WorkLogRepository;
import com.research.tasktracker.repository.specification.TaskSpecifications;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
@Transactional
public class TaskService {

    public static final String AUDIT_ENTITY_TYPE = "TASK";

    private static final Set<String> ALLOWED_SORT_FIELDS =
            new HashSet<>(Arrays.asList("id", "title", "status", "dueDate", "assigneeEmail", "priority"));
    private static final int MAX_PAGE_SIZE = 100;

    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;

    private AuditLogService auditLogService;

    private ApplicationEventPublisher eventPublisher;

    private WorkLogRepository workLogRepository;

    private MembershipService membershipService;

    private TaskWorkflowService workflowService;

    private TaskCommentRepository commentRepository;

    private RateLimiterService rateLimiterService;

    public TaskService(TaskRepository taskRepository, ProjectRepository projectRepository) {
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
    }

    @Autowired(required = false)
    public void setAuditLogService(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @Autowired(required = false)
    public void setEventPublisher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    @Autowired(required = false)
    public void setWorkLogRepository(WorkLogRepository workLogRepository) {
        this.workLogRepository = workLogRepository;
    }

    @Autowired(required = false)
    public void setMembershipService(MembershipService membershipService) {
        this.membershipService = membershipService;
    }

    @Autowired(required = false)
    public void setWorkflowService(TaskWorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    @Autowired(required = false)
    public void setCommentRepository(TaskCommentRepository commentRepository) {
        this.commentRepository = commentRepository;
    }

    @Autowired(required = false)
    public void setRateLimiterService(RateLimiterService rateLimiterService) {
        this.rateLimiterService = rateLimiterService;
    }

    private void checkTaskRateLimit() {
        if (rateLimiterService == null) {
            return;
        }
        rateLimiterService.checkTaskCreation(currentUserPrincipal());
    }

    private String currentUserPrincipal() {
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

    private void requireProjectAccess(Project project) {
        if (membershipService != null && project != null && project.getId() != null) {
            membershipService.requireAccess(project.getId());
        }
    }

    private void requireProjectAccessForTask(Task task) {
        if (task != null) {
            requireProjectAccess(task.getProject());
        }
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> findAll() {
        return findAll(false);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> findAll(boolean includeDeleted) {
        if (includeDeleted) {
            requireAdmin();
            return DtoMapper.toTaskResponses(taskRepository.findAllIncludingDeleted());
        }
        return DtoMapper.toTaskResponses(taskRepository.findAll());
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> findByProjectId(Long projectId) {
        if (membershipService != null) {
            membershipService.requireAccess(projectId);
        }
        return DtoMapper.toTaskResponses(taskRepository.findByProjectId(projectId));
    }

    @Transactional(readOnly = true)
    public TaskResponse findById(Long id) {
        Task task = getTaskOrThrow(id);
        requireProjectAccessForTask(task);
        return DtoMapper.toTaskResponse(task);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> findOverdueTasks() {
        List<Task> tasks = taskRepository.findByDueDateBeforeAndStatusNot(LocalDate.now(), TaskStatus.DONE);
        return DtoMapper.toTaskResponses(tasks);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> findByPriority(TaskPriority priority) {
        if (priority == null) {
            throw new IllegalArgumentException("Priority must not be null");
        }
        return DtoMapper.toTaskResponses(taskRepository.findByPriority(priority));
    }

    public TaskResponse create(Long projectId, TaskRequest request) {
        checkTaskRateLimit();
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
        requireProjectAccess(project);
        Task task = new Task();
        task.setProject(project);
        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        task.setStatus(request.getStatus() == null ? TaskStatus.TODO : request.getStatus());
        task.setPriority(request.getPriority() == null ? TaskPriority.MEDIUM : request.getPriority());
        task.setDueDate(request.getDueDate());
        task.setEstimatedHours(request.getEstimatedHours());
        if (task.getStatus() == TaskStatus.DONE) {
            task.setCompletedAt(LocalDateTime.now());
        }
        Task saved = taskRepository.save(task);
        recordAudit(saved.getId(), AuditAction.CREATE, "Task created: " + saved.getTitle());
        return DtoMapper.toTaskResponse(saved);
    }

    public TaskResponse createSubtask(Long parentTaskId, TaskRequest request) {
        checkTaskRateLimit();
        Task parent = getTaskOrThrow(parentTaskId);
        requireProjectAccessForTask(parent);
        Task subtask = new Task();
        if (parent.getProject() != null) {
            parent.getProject().addTask(subtask);
        }
        subtask.setParentTask(parent);
        subtask.setTitle(request.getTitle());
        subtask.setDescription(request.getDescription());
        subtask.setStatus(request.getStatus() == null ? TaskStatus.TODO : request.getStatus());
        subtask.setPriority(request.getPriority() == null ? TaskPriority.MEDIUM : request.getPriority());
        subtask.setDueDate(request.getDueDate());
        subtask.setEstimatedHours(request.getEstimatedHours());
        if (subtask.getStatus() == TaskStatus.DONE) {
            subtask.setCompletedAt(LocalDateTime.now());
        }
        Task saved = taskRepository.save(subtask);
        recordAudit(saved.getId(), AuditAction.CREATE, "Subtask created under task " + parentTaskId + ": " + saved.getTitle());
        return DtoMapper.toTaskResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> findSubtasks(Long parentTaskId) {
        Task parent = getTaskOrThrow(parentTaskId);
        requireProjectAccessForTask(parent);
        return DtoMapper.toTaskResponses(taskRepository.findByParentTaskIdOrderByIdAsc(parentTaskId));
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> findBlockers(Long taskId) {
        Task task = getTaskOrThrow(taskId);
        requireProjectAccessForTask(task);
        return DtoMapper.toTaskResponses(new ArrayList<>(task.getBlockers()));
    }

    public TaskResponse addBlocker(Long taskId, Long blockerId) {
        if (taskId == null || blockerId == null) {
            throw new IllegalArgumentException("Both taskId and blockerId are required");
        }
        if (taskId.equals(blockerId)) {
            throw new IllegalArgumentException("A task cannot be its own blocker");
        }
        Task task = getTaskOrThrow(taskId);
        requireProjectAccessForTask(task);
        Task blocker = getTaskOrThrow(blockerId);
        if (dependsTransitivelyOn(blocker, task.getId())) {
            throw new IllegalArgumentException(
                    "Circular blocker dependency detected between task " + taskId + " and task " + blockerId);
        }
        if (task.getBlockers().contains(blocker)) {
            return DtoMapper.toTaskResponse(task);
        }
        task.getBlockers().add(blocker);
        Task saved = taskRepository.save(task);
        recordAudit(saved.getId(), AuditAction.UPDATE,
                "Blocker " + blockerId + " added to task " + taskId);
        return DtoMapper.toTaskResponse(saved);
    }

    public void removeBlocker(Long taskId, Long blockerId) {
        Task task = getTaskOrThrow(taskId);
        requireProjectAccessForTask(task);
        Task blocker = getTaskOrThrow(blockerId);
        boolean removed = task.getBlockers().remove(blocker);
        if (!removed) {
            throw new ResourceNotFoundException(
                    "Task " + blockerId + " is not a blocker of task " + taskId);
        }
        taskRepository.save(task);
        recordAudit(taskId, AuditAction.UPDATE,
                "Blocker " + blockerId + " removed from task " + taskId);
    }

    public TaskResponse transitionStatus(Long id, StatusTransitionRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Transition request must not be null");
        }
        if (request.getStatus() == null) {
            throw new IllegalArgumentException("Target status must not be null");
        }
        Task task = getTaskOrThrow(id);
        requireProjectAccessForTask(task);
        TaskStatus currentStatus = task.getStatus();
        TaskStatus targetStatus = request.getStatus();
        if (workflowService != null && currentStatus != targetStatus) {
            workflowService.validateTransition(task, currentStatus, targetStatus, request.getResolutionComment());
        }
        if (targetStatus == TaskStatus.DONE) {
            validateBlockersCompleted(task);
        }
        task.setStatus(targetStatus);
        if (targetStatus == TaskStatus.BLOCKED || targetStatus == TaskStatus.DONE) {
            task.setResolutionComment(request.getResolutionComment());
        } else if (currentStatus != targetStatus) {
            task.setResolutionComment(null);
        }
        applyCompletionTimestamp(task, currentStatus, targetStatus);
        Task saved = taskRepository.save(task);
        if (currentStatus != targetStatus) {
            recordAudit(saved.getId(), AuditAction.UPDATE,
                    "Task status changed from " + currentStatus + " to " + targetStatus);
        }
        return DtoMapper.toTaskResponse(saved);
    }

    public TaskResponse update(Long id, TaskRequest request) {
        Task task = getTaskOrThrow(id);
        requireProjectAccessForTask(task);
        validateDeadlineShift(task, request.getDueDate());
        TaskStatus currentStatus = task.getStatus();
        TaskStatus effectiveStatus = request.getStatus() == null ? currentStatus : request.getStatus();

        if (workflowService != null && effectiveStatus != currentStatus) {
            workflowService.validateTransition(task, currentStatus, effectiveStatus, request.getResolutionComment());
        }

        if (effectiveStatus == TaskStatus.DONE) {
            validateBlockersCompleted(task);
        }

        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        if (request.getStatus() != null && request.getStatus() != currentStatus) {
            task.setStatus(request.getStatus());
            if (request.getStatus() == TaskStatus.BLOCKED || request.getStatus() == TaskStatus.DONE) {
                task.setResolutionComment(request.getResolutionComment());
            } else {
                task.setResolutionComment(null);
            }
            applyCompletionTimestamp(task, currentStatus, request.getStatus());
        }
        if (request.getPriority() != null) {
            task.setPriority(request.getPriority());
        }
        if (request.getEstimatedHours() != null) {
            task.setEstimatedHours(request.getEstimatedHours());
        }
        task.setDueDate(request.getDueDate());
        Task saved = taskRepository.save(task);
        recordAudit(saved.getId(), AuditAction.UPDATE, "Task updated: " + saved.getTitle());
        return DtoMapper.toTaskResponse(saved);
    }

    public void delete(Long id) {
        Task task = getTaskOrThrow(id);
        requireProjectAccessForTask(task);
        List<Task> dependents = taskRepository.findByBlockersId(id);
        for (Task dependent : dependents) {
            dependent.getBlockers().remove(task);
            taskRepository.save(dependent);
        }
        if (workLogRepository != null) {
            workLogRepository.deleteByTaskId(id);
        }
        if (commentRepository != null) {
            List<TaskComment> comments = commentRepository.findByTaskIdOrderByCreatedAtAsc(id);
            for (TaskComment comment : comments) {
                commentRepository.delete(comment);
            }
        }
        taskRepository.delete(task);
        recordAudit(id, AuditAction.DELETE, "Task deleted: " + task.getTitle());
    }

    public TaskResponse restore(Long id) {
        requireAdmin();
        taskRepository.findByIdIncludingDeleted(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + id));
        taskRepository.restoreById(id);
        Task restored = taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + id));
        recordAudit(id, AuditAction.UPDATE, "Task restored: " + restored.getTitle());
        return DtoMapper.toTaskResponse(restored);
    }

    public TaskResponse assignTask(Long id, AssigneeRequest request) {
        Task task = getTaskOrThrow(id);
        requireProjectAccessForTask(task);
        task.setAssigneeEmail(request.getEmail());
        Task saved = taskRepository.save(task);
        recordAudit(saved.getId(), AuditAction.ASSIGN, "Task assigned to " + request.getEmail());
        publishTaskAssigned(saved, request.getEmail());
        return DtoMapper.toTaskResponse(saved);
    }

    public TaskResponse assignTask(Long id, String email) {
        AssigneeRequest request = new AssigneeRequest(email);
        return assignTask(id, request);
    }

    public int publishOverdueTaskEvents() {
        List<Task> overdueTasks = taskRepository.findByDueDateBeforeAndStatusNot(LocalDate.now(), TaskStatus.DONE);
        int publishedCount = 0;
        for (Task task : overdueTasks) {
            publishTaskOverdue(task);
            publishedCount++;
        }
        return publishedCount;
    }

    @Transactional(readOnly = true)
    public PageResponse<TaskResponse> search(TaskSearchCriteria criteria) {
        TaskSearchCriteria effective = criteria == null ? new TaskSearchCriteria() : criteria;

        if (effective.getPage() < 0) {
            throw new IllegalArgumentException("Page must not be negative");
        }
        if (effective.getSize() < 1 || effective.getSize() > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("Size must be between 1 and " + MAX_PAGE_SIZE);
        }
        if (effective.getDueDateFrom() != null && effective.getDueDateTo() != null
                && effective.getDueDateFrom().isAfter(effective.getDueDateTo())) {
            throw new IllegalArgumentException("dueDateFrom must not be after dueDateTo");
        }

        String sortBy = effective.getSortBy() == null || effective.getSortBy().trim().isEmpty()
                ? "id"
                : effective.getSortBy().trim();
        if (!ALLOWED_SORT_FIELDS.contains(sortBy)) {
            throw new IllegalArgumentException("Invalid sortBy field: " + sortBy);
        }

        String sortDirInput = effective.getSortDir() == null || effective.getSortDir().trim().isEmpty()
                ? "asc"
                : effective.getSortDir().trim();
        Sort.Direction direction;
        try {
            direction = Sort.Direction.fromString(sortDirInput);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid sortDir: " + sortDirInput);
        }

        Pageable pageable = PageRequest.of(effective.getPage(), effective.getSize(), Sort.by(direction, sortBy));

        List<Specification<Task>> specifications = new ArrayList<>();
        if (effective.getStatus() != null) {
            specifications.add(TaskSpecifications.hasStatus(effective.getStatus()));
        }
        if (effective.getDueDateFrom() != null) {
            specifications.add(TaskSpecifications.dueDateFrom(effective.getDueDateFrom()));
        }
        if (effective.getDueDateTo() != null) {
            specifications.add(TaskSpecifications.dueDateTo(effective.getDueDateTo()));
        }
        if (effective.getKeyword() != null && !effective.getKeyword().trim().isEmpty()) {
            specifications.add(TaskSpecifications.keywordMatches(effective.getKeyword()));
        }
        if (effective.getLabelIds() != null && !effective.getLabelIds().isEmpty()) {
            for (Long labelId : effective.getLabelIds()) {
                if (labelId == null) {
                    throw new IllegalArgumentException("Label id must not be null");
                }
            }
            String labelMode = effective.getLabelMode() == null
                    ? "OR"
                    : effective.getLabelMode().trim().toUpperCase();
            if (!"OR".equals(labelMode) && !"AND".equals(labelMode)) {
                throw new IllegalArgumentException("Invalid labelMode: " + effective.getLabelMode());
            }
            if ("AND".equals(labelMode)) {
                specifications.add(TaskSpecifications.hasAllLabels(effective.getLabelIds()));
            } else {
                specifications.add(TaskSpecifications.hasAnyLabel(effective.getLabelIds()));
            }
        }

        Specification<Task> combined = null;
        for (Specification<Task> specification : specifications) {
            combined = (combined == null) ? specification : combined.and(specification);
        }

        Page<Task> page = combined == null
                ? taskRepository.findAll(pageable)
                : taskRepository.findAll(combined, pageable);

        List<TaskResponse> content = DtoMapper.toTaskResponses(page.getContent());
        return PageResponse.of(content, page);
    }

    private void applyCompletionTimestamp(Task task, TaskStatus currentStatus, TaskStatus targetStatus) {
        if (targetStatus == TaskStatus.DONE) {
            if (currentStatus != TaskStatus.DONE) {
                task.setCompletedAt(LocalDateTime.now());
            }
        } else if (currentStatus == TaskStatus.DONE) {
            task.setCompletedAt(null);
        }
    }

    private void validateDeadlineShift(Task task, LocalDate newDueDate) {
        LocalDate currentDueDate = task.getDueDate();
        boolean changed = !Objects.equals(currentDueDate, newDueDate);
        if (!changed) {
            return;
        }
        if (task.getStatus() == TaskStatus.DONE) {
            throw new IllegalArgumentException("Cannot change the deadline of a completed task");
        }
        if (newDueDate != null && newDueDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Cannot shift deadline to a past date: " + newDueDate);
        }
    }

    private void validateBlockersCompleted(Task task) {
        for (Task blocker : task.getBlockers()) {
            if (blocker.getStatus() != TaskStatus.DONE) {
                throw new IllegalArgumentException(
                        "Cannot mark task as DONE while blocker task '" + blocker.getTitle()
                                + "' (id " + blocker.getId() + ") is not DONE");
            }
        }
    }

    private boolean dependsTransitivelyOn(Task from, Long targetId) {
        if (from == null || targetId == null) {
            return false;
        }
        Set<Long> visited = new HashSet<>();
        Deque<Task> stack = new ArrayDeque<>();
        if (from.getBlockers() != null) {
            for (Task blocker : from.getBlockers()) {
                stack.push(blocker);
            }
        }
        while (!stack.isEmpty()) {
            Task current = stack.pop();
            if (current == null || current.getId() == null) {
                continue;
            }
            if (current.getId().equals(targetId)) {
                return true;
            }
            if (!visited.add(current.getId())) {
                continue;
            }
            if (current.getBlockers() != null) {
                for (Task transitive : current.getBlockers()) {
                    stack.push(transitive);
                }
            }
        }
        return false;
    }

    private Task getTaskOrThrow(Long id) {
        return taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + id));
    }

    private void requireAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            throw new ForbiddenOperationException("Authentication is required");
        }
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            if ("ROLE_ADMIN".equals(authority.getAuthority())) {
                return;
            }
        }
        throw new ForbiddenOperationException("Only ADMINs may perform this operation");
    }

    private void recordAudit(Long entityId, AuditAction action, String details) {
        if (auditLogService != null) {
            auditLogService.record(AUDIT_ENTITY_TYPE, entityId, action, details);
        }
    }

    private void publishTaskAssigned(Task task, String assigneeEmail) {
        if (eventPublisher == null) {
            return;
        }
        eventPublisher.publishEvent(new TaskAssignedEvent(task.getId(), task.getTitle(), assigneeEmail));
    }

    private void publishTaskOverdue(Task task) {
        if (eventPublisher == null) {
            return;
        }
        eventPublisher.publishEvent(new TaskOverdueEvent(
                task.getId(), task.getTitle(), task.getDueDate(), task.getAssigneeEmail()));
    }
}
