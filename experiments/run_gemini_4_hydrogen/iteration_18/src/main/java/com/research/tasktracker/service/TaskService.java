package com.research.tasktracker.service;

import com.research.tasktracker.dto.AllowedTransitionResponse;
import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.dto.PagedResponse;
import com.research.tasktracker.dto.TaskChecklistItemDto;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.dto.TaskStatusHistoryResponse;
import com.research.tasktracker.dto.TaskWorkflowResponse;
import com.research.tasktracker.event.TaskAssignedEvent;
import com.research.tasktracker.event.TaskOverdueEvent;
import com.research.tasktracker.exception.CircularDependencyException;
import com.research.tasktracker.exception.DuplicateResourceException;
import com.research.tasktracker.exception.InvalidDeadlineShiftException;
import com.research.tasktracker.exception.InvalidSprintStateException;
import com.research.tasktracker.exception.InvalidWorkflowTransitionException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.exception.TaskBlockedException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.BulkLabelAction;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.LabelMatchMode;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Role;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskChecklistItem;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.TaskStatusHistory;
import com.research.tasktracker.model.WorkLog;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.TaskSpecification;
import com.research.tasktracker.repository.TaskStatusHistoryRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TaskService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_CHECKLIST_ITEM_LENGTH = 300;
    private static final Set<String> ALLOWED_SORT_FIELDS = new HashSet<>(Arrays.asList(
            "id", "title", "description", "status", "priority", "dueDate", "assigneeEmail", "estimatedHours"
    ));

    private final TaskRepository taskRepository;
    private final ProjectService projectService;
    private final AuditLogService auditLogService;
    private final ApplicationEventPublisher eventPublisher;
    private final SprintRepository sprintRepository;
    private final LabelRepository labelRepository;
    private final TaskStatusHistoryRepository taskStatusHistoryRepository;
    private final WorkflowStateMachine workflowStateMachine;

    public TaskService(TaskRepository taskRepository, ProjectService projectService, AuditLogService auditLogService) {
        this(taskRepository, projectService, auditLogService, null, null, null, null, new WorkflowStateMachine());
    }

    public TaskService(
            TaskRepository taskRepository,
            ProjectService projectService,
            AuditLogService auditLogService,
            ApplicationEventPublisher eventPublisher) {
        this(taskRepository, projectService, auditLogService, eventPublisher, null, null, null, new WorkflowStateMachine());
    }

    public TaskService(
            TaskRepository taskRepository,
            ProjectService projectService,
            AuditLogService auditLogService,
            ApplicationEventPublisher eventPublisher,
            SprintRepository sprintRepository) {
        this(taskRepository, projectService, auditLogService, eventPublisher, sprintRepository, null, null, new WorkflowStateMachine());
    }

    public TaskService(
            TaskRepository taskRepository,
            ProjectService projectService,
            AuditLogService auditLogService,
            ApplicationEventPublisher eventPublisher,
            SprintRepository sprintRepository,
            LabelRepository labelRepository) {
        this(taskRepository, projectService, auditLogService, eventPublisher, sprintRepository, labelRepository, null, new WorkflowStateMachine());
    }

    @Autowired
    public TaskService(
            TaskRepository taskRepository,
            ProjectService projectService,
            AuditLogService auditLogService,
            ApplicationEventPublisher eventPublisher,
            SprintRepository sprintRepository,
            LabelRepository labelRepository,
            TaskStatusHistoryRepository taskStatusHistoryRepository,
            WorkflowStateMachine workflowStateMachine) {
        this.taskRepository = taskRepository;
        this.projectService = projectService;
        this.auditLogService = auditLogService;
        this.eventPublisher = eventPublisher;
        this.sprintRepository = sprintRepository;
        this.labelRepository = labelRepository;
        this.taskStatusHistoryRepository = taskStatusHistoryRepository;
        this.workflowStateMachine = workflowStateMachine != null ? workflowStateMachine : new WorkflowStateMachine();
    }

    public TaskResponse createTask(Long projectId, TaskRequest request) {
        Project project = projectService.findProjectEntityById(projectId);
        Task parentTask = null;
        if (request.getParentTaskId() != null) {
            parentTask = findTaskEntityById(request.getParentTaskId());
            validateSameProject(project.getId(), parentTask);
        }
        return createTaskWithParent(project, parentTask, null, request);
    }

    public TaskResponse createTaskFromRecurringTemplate(Long projectId, Long recurringTemplateId, TaskRequest request) {
        Project project = projectService.findProjectEntityById(projectId);
        return createTaskWithParent(project, null, recurringTemplateId, request);
    }

    public TaskResponse createSubtask(Long parentTaskId, TaskRequest request) {
        Task parentTask = findTaskEntityById(parentTaskId);
        if (request.getParentTaskId() != null && !Objects.equals(request.getParentTaskId(), parentTaskId)) {
            throw new IllegalArgumentException("parentTaskId in request body does not match path variable");
        }
        return createTaskWithParent(parentTask.getProject(), parentTask, null, request);
    }

    private TaskResponse createTaskWithParent(Project project, Task parentTask, Long recurringTemplateId, TaskRequest request) {
        TaskStatus status = request.getStatus() != null ? request.getStatus() : TaskStatus.TODO;
        TaskPriority priority = request.getPriority() != null ? request.getPriority() : TaskPriority.MEDIUM;
        validateEstimatedHours(request.getEstimatedHours());
        String resolutionComment = normalizeAndValidateOptionalResolutionComment(request.getResolutionComment());
        List<TaskChecklistItem> checklistItems = buildChecklistItems(request.getChecklistItems());

        Sprint sprint = null;
        if (request.getSprintId() != null) {
            sprint = validateAndResolveSprint(project.getId(), request.getSprintId());
        }

        Set<Label> resolvedLabels = new LinkedHashSet<>();
        if (request.getLabelIds() != null && !request.getLabelIds().isEmpty()) {
            resolvedLabels = resolveLabels(project.getId(), request.getLabelIds());
        }

        Set<Task> resolvedBlockers = new LinkedHashSet<>();
        if (request.getBlockerTaskIds() != null && !request.getBlockerTaskIds().isEmpty()) {
            resolvedBlockers = resolveBlockerTasks(null, request.getBlockerTaskIds());
        }
        if (status == TaskStatus.DONE) {
            validateNoIncompleteBlockers(resolvedBlockers);
        }

        Task task = new Task(
                project,
                request.getTitle(),
                request.getDescription(),
                status,
                priority,
                request.getDueDate(),
                request.getAssigneeEmail()
        );
        LocalDateTime now = LocalDateTime.now();
        task.setCreatedAt(now);
        applyStatusLifecycleTimestamps(task, status, now);
        task.setEstimatedHours(request.getEstimatedHours());
        task.setResolutionComment(resolutionComment);
        task.setRecurringTemplateId(recurringTemplateId);
        task.setChecklistItems(checklistItems);
        if (sprint != null) {
            task.setSprint(sprint);
            if (sprint.getTasks() != null) {
                sprint.getTasks().add(task);
            }
        }
        if (parentTask != null) {
            task.setParentTask(parentTask);
            parentTask.getSubtasks().add(task);
        }
        if (!resolvedBlockers.isEmpty()) {
            task.setBlockedBy(resolvedBlockers);
            for (Task blocker : resolvedBlockers) {
                blocker.getBlocking().add(task);
            }
        }
        if (!resolvedLabels.isEmpty()) {
            task.setLabels(resolvedLabels);
            for (Label label : resolvedLabels) {
                label.getTasks().add(task);
            }
        }

        Task saved = taskRepository.save(task);
        recordStatusHistory(
                saved,
                null,
                saved.getStatus(),
                resolvePrincipalFromSecurityContext(),
                resolveRoleFromSecurityContext(),
                saved.getResolutionComment()
        );
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    saved.getId(),
                    AuditAction.CREATE,
                    "Created task title='" + saved.getTitle() + "', status=" + saved.getStatus()
                            + ", priority=" + saved.getPriority() + ", projectId=" + project.getId()
                            + (parentTask != null ? ", parentTaskId=" + parentTask.getId() : "")
                            + (sprint != null ? ", sprintId=" + sprint.getId() : "")
                            + (recurringTemplateId != null ? ", recurringTemplateId=" + recurringTemplateId : "")
            );
        }
        LocalDate today = LocalDate.now();
        if (eventPublisher != null) {
            if (hasText(saved.getAssigneeEmail())) {
                publishTaskAssignedEvent(saved);
            }
            if (isTaskOverdue(saved, today)) {
                publishTaskOverdueEvent(saved);
            }
        }
        return mapToResponse(saved, today);
    }

    public TaskResponse updateChecklistItem(Long taskId, int itemIndex, Boolean completed) {
        if (itemIndex < 0) {
            throw new IllegalArgumentException("Checklist item index must be non-negative");
        }
        Task task = findTaskEntityById(taskId);
        List<TaskChecklistItem> items = task.getChecklistItems();
        if (items == null || itemIndex >= items.size()) {
            throw new ResourceNotFoundException("Checklist item not found at index: " + itemIndex);
        }
        TaskChecklistItem item = items.get(itemIndex);
        boolean newState = completed != null ? completed : !item.isCompleted();
        item.setCompleted(newState);
        Task updated = taskRepository.save(task);
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Updated checklist item[" + itemIndex + "] '" + item.getTitle() + "' completed=" + newState
            );
        }
        return mapToResponse(updated);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getTasksByProjectId(Long projectId) {
        projectService.findProjectEntityById(projectId);
        List<Task> tasks = taskRepository.findByProjectId(projectId);
        List<TaskResponse> responses = new ArrayList<>();
        for (Task task : tasks) {
            responses.add(mapToResponse(task));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getTasksBySprintId(Long sprintId) {
        findSprintEntityById(sprintId);
        List<Task> tasks = taskRepository.findBySprintIdOrderByIdAsc(sprintId);
        List<TaskResponse> responses = new ArrayList<>();
        for (Task task : tasks) {
            responses.add(mapToResponse(task));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getBacklogTasks(Long projectId) {
        projectService.findProjectEntityById(projectId);
        List<Task> tasks = taskRepository.findByProjectIdAndSprintIsNullOrderByIdAsc(projectId);
        List<TaskResponse> responses = new ArrayList<>();
        for (Task task : tasks) {
            responses.add(mapToResponse(task));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getSubtasks(Long taskId) {
        Task parentTask = findTaskEntityById(taskId);
        List<Task> subtasks = taskRepository.findByParentTaskIdOrderByIdAsc(taskId);
        if (subtasks.isEmpty() && parentTask.getSubtasks() != null && !parentTask.getSubtasks().isEmpty()) {
            subtasks = new ArrayList<>(parentTask.getSubtasks());
            subtasks.sort(Comparator.comparing(Task::getId, Comparator.nullsLast(Comparator.naturalOrder())));
        }
        List<TaskResponse> responses = new ArrayList<>();
        for (Task subtask : subtasks) {
            responses.add(mapToResponse(subtask));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getBlockers(Long taskId) {
        Task task = findTaskEntityById(taskId);
        List<Task> blockers = new ArrayList<>(task.getBlockedBy());
        blockers.sort(Comparator.comparing(Task::getId, Comparator.nullsLast(Comparator.naturalOrder())));
        List<TaskResponse> responses = new ArrayList<>();
        for (Task blocker : blockers) {
            responses.add(mapToResponse(blocker));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public List<LabelResponse> getTaskLabels(Long taskId) {
        Task task = findTaskEntityById(taskId);
        Long projectId = task.getProject() != null ? task.getProject().getId() : null;
        return mapLabels(task.getLabels(), projectId);
    }

    @Transactional(readOnly = true)
    public TaskWorkflowResponse getAllowedTransitions(Long taskId) {
        return getAllowedTransitions(taskId, resolveRoleFromSecurityContext());
    }

    @Transactional(readOnly = true)
    public TaskWorkflowResponse getAllowedTransitions(Long taskId, Role userRole) {
        Task task = findTaskEntityById(taskId);
        Role effectiveRole = userRole != null ? userRole : Role.MEMBER;
        List<TaskStatus> targets = workflowStateMachine.getAllowedTransitions(task.getStatus(), effectiveRole);
        List<AllowedTransitionResponse> transitions = new ArrayList<>();
        for (TaskStatus target : targets) {
            transitions.add(new AllowedTransitionResponse(
                    target,
                    workflowStateMachine.requiresResolutionComment(target)
            ));
        }
        return new TaskWorkflowResponse(task.getId(), task.getStatus(), effectiveRole, transitions);
    }

    @Transactional(readOnly = true)
    public List<TaskStatusHistoryResponse> getTaskStatusHistory(Long taskId) {
        findTaskEntityById(taskId);
        if (taskStatusHistoryRepository == null) {
            return Collections.emptyList();
        }
        List<TaskStatusHistory> entries = taskStatusHistoryRepository.findByTaskIdOrderByChangedAtAscIdAsc(taskId);
        List<TaskStatusHistoryResponse> responses = new ArrayList<>();
        for (TaskStatusHistory entry : entries) {
            responses.add(new TaskStatusHistoryResponse(
                    entry.getId(),
                    taskId,
                    entry.getFromStatus(),
                    entry.getToStatus(),
                    entry.getChangedByEmail(),
                    entry.getChangedByRole(),
                    entry.getResolutionComment(),
                    entry.getChangedAt()
            ));
        }
        return responses;
    }

    public TaskResponse setTaskLabels(Long taskId, List<Long> labelIds) {
        Task task = findTaskEntityById(taskId);
        Long projectId = task.getProject() != null ? task.getProject().getId() : null;
        List<Long> requestedIds = labelIds != null ? labelIds : Collections.emptyList();
        Set<Label> newLabels = resolveLabels(projectId, requestedIds);
        applyLabelsReplacement(task, newLabels);
        Task updated = taskRepository.save(task);
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Updated labels on taskId=" + taskId + " to labelIds=" + extractLabelIds(mapLabels(updated.getLabels(), projectId))
            );
        }
        return mapToResponse(updated);
    }

    public TaskResponse applyLabelsToTask(Long taskId, List<Long> labelIds, BulkLabelAction action) {
        if (labelIds == null || labelIds.isEmpty()) {
            throw new IllegalArgumentException("Label IDs list is required");
        }
        Task task = findTaskEntityById(taskId);
        Long projectId = task.getProject() != null ? task.getProject().getId() : null;
        Set<Label> targetLabels = resolveLabels(projectId, labelIds);
        BulkLabelAction effectiveAction = action != null ? action : BulkLabelAction.ADD;

        if (effectiveAction == BulkLabelAction.REPLACE) {
            applyLabelsReplacement(task, targetLabels);
            Task updated = taskRepository.save(task);
            if (auditLogService != null) {
                auditLogService.record(
                        "Task",
                        updated.getId(),
                        AuditAction.UPDATE,
                        "Replaced labels on taskId=" + taskId + " to labelIds="
                                + extractLabelIds(mapLabels(updated.getLabels(), projectId))
                );
            }
            return mapToResponse(updated);
        } else if (effectiveAction == BulkLabelAction.REMOVE) {
            List<Long> removedIds = new ArrayList<>();
            if (task.getLabels() != null) {
                for (Label label : targetLabels) {
                    boolean removed = task.getLabels().removeIf(l -> Objects.equals(l.getId(), label.getId()));
                    if (removed) {
                        removedIds.add(label.getId());
                        if (label.getTasks() != null) {
                            label.getTasks().removeIf(t -> Objects.equals(t.getId(), taskId));
                        }
                    }
                }
            }
            Task updated = taskRepository.save(task);
            if (auditLogService != null && !removedIds.isEmpty()) {
                auditLogService.record(
                        "Task",
                        updated.getId(),
                        AuditAction.UPDATE,
                        "Removed labels " + removedIds + " from taskId=" + taskId
                );
            }
            return mapToResponse(updated);
        } else {
            List<Long> addedIds = new ArrayList<>();
            if (task.getLabels() == null) {
                task.setLabels(new LinkedHashSet<>());
            }
            for (Label label : targetLabels) {
                if (!containsLabelWithId(task.getLabels(), label.getId())) {
                    task.getLabels().add(label);
                    if (label.getTasks() != null && !containsTaskWithId(label.getTasks(), task.getId())) {
                        label.getTasks().add(task);
                    }
                    addedIds.add(label.getId());
                }
            }
            Task updated = taskRepository.save(task);
            if (auditLogService != null && !addedIds.isEmpty()) {
                auditLogService.record(
                        "Task",
                        updated.getId(),
                        AuditAction.UPDATE,
                        "Added labels " + addedIds + " to taskId=" + taskId
                );
            }
            return mapToResponse(updated);
        }
    }

    public TaskResponse addLabelToTask(Long taskId, Long labelId) {
        if (labelId == null) {
            throw new IllegalArgumentException("Label ID is required");
        }
        Task task = findTaskEntityById(taskId);
        Label label = findLabelEntityById(labelId);
        Long taskProjectId = task.getProject() != null ? task.getProject().getId() : null;
        Long labelProjectId = label.getProject() != null ? label.getProject().getId() : null;
        if (!Objects.equals(taskProjectId, labelProjectId)) {
            throw new IllegalArgumentException("Label must belong to the same project as the task");
        }
        if (containsLabelWithId(task.getLabels(), labelId)) {
            throw new DuplicateResourceException("Task " + taskId + " already has label " + labelId);
        }
        task.getLabels().add(label);
        if (label.getTasks() != null) {
            label.getTasks().add(task);
        }
        Task updated = taskRepository.save(task);
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Added labelId=" + labelId + " to taskId=" + taskId
            );
        }
        return mapToResponse(updated);
    }

    public void removeLabelFromTask(Long taskId, Long labelId) {
        if (labelId == null) {
            throw new IllegalArgumentException("Label ID is required");
        }
        Task task = findTaskEntityById(taskId);
        Label label = findLabelEntityById(labelId);
        boolean removed = task.getLabels().removeIf(l -> Objects.equals(l.getId(), labelId));
        if (!removed) {
            throw new ResourceNotFoundException("Task " + taskId + " does not have label " + labelId);
        }
        if (label.getTasks() != null) {
            label.getTasks().removeIf(t -> Objects.equals(t.getId(), taskId));
        }
        taskRepository.save(task);
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    taskId,
                    AuditAction.UPDATE,
                    "Removed labelId=" + labelId + " from taskId=" + taskId
            );
        }
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getOverdueTasks(Long projectId) {
        return getOverdueTasks(projectId, LocalDate.now());
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getOverdueTasks(Long projectId, LocalDate referenceDate) {
        if (projectId != null) {
            projectService.findProjectEntityById(projectId);
        }
        LocalDate effectiveDate = referenceDate != null ? referenceDate : LocalDate.now();
        Specification<Task> spec = Specification.where(TaskSpecification.hasProjectId(projectId))
                .and(TaskSpecification.isOverdue(true, effectiveDate));
        Sort sort = Sort.by("dueDate").ascending().and(Sort.by("id").ascending());
        List<Task> overdueTasks = taskRepository.findAll(spec, sort);
        List<TaskResponse> responses = new ArrayList<>();
        for (Task task : overdueTasks) {
            responses.add(mapToResponse(task, effectiveDate));
        }
        return responses;
    }

    public int checkAndNotifyOverdueTasks() {
        return checkAndNotifyOverdueTasks(LocalDate.now());
    }

    public int checkAndNotifyOverdueTasks(LocalDate referenceDate) {
        LocalDate effectiveDate = referenceDate != null ? referenceDate : LocalDate.now();
        Specification<Task> spec = Specification.where(TaskSpecification.isOverdue(true, effectiveDate));
        Sort sort = Sort.by("dueDate").ascending().and(Sort.by("id").ascending());
        List<Task> overdueTasks = taskRepository.findAll(spec, sort);
        if (eventPublisher != null) {
            for (Task task : overdueTasks) {
                publishTaskOverdueEvent(task);
            }
        }
        return overdueTasks.size();
    }

    @Transactional(readOnly = true)
    public PagedResponse<TaskResponse> searchTasks(
            Long projectId,
            TaskStatus status,
            LocalDate dueDateFrom,
            LocalDate dueDateTo,
            String keyword,
            String assigneeEmail,
            Pageable pageable) {
        return searchTasks(projectId, status, null, null, null, null, null, null, null, null, dueDateFrom, dueDateTo, keyword, assigneeEmail, pageable);
    }

    @Transactional(readOnly = true)
    public PagedResponse<TaskResponse> searchTasks(
            Long projectId,
            TaskStatus status,
            TaskPriority priority,
            Boolean overdue,
            LocalDate dueDateFrom,
            LocalDate dueDateTo,
            String keyword,
            String assigneeEmail,
            Pageable pageable) {
        return searchTasks(projectId, status, priority, overdue, null, null, null, null, null, null, dueDateFrom, dueDateTo, keyword, assigneeEmail, pageable);
    }

    @Transactional(readOnly = true)
    public PagedResponse<TaskResponse> searchTasks(
            Long projectId,
            TaskStatus status,
            TaskPriority priority,
            Boolean overdue,
            Long parentTaskId,
            LocalDate dueDateFrom,
            LocalDate dueDateTo,
            String keyword,
            String assigneeEmail,
            Pageable pageable) {
        return searchTasks(projectId, status, priority, overdue, parentTaskId, null, null, null, null, null, dueDateFrom, dueDateTo, keyword, assigneeEmail, pageable);
    }

    @Transactional(readOnly = true)
    public PagedResponse<TaskResponse> searchTasks(
            Long projectId,
            TaskStatus status,
            TaskPriority priority,
            Boolean overdue,
            Long parentTaskId,
            Long sprintId,
            Boolean backlog,
            LocalDate dueDateFrom,
            LocalDate dueDateTo,
            String keyword,
            String assigneeEmail,
            Pageable pageable) {
        return searchTasks(projectId, status, priority, overdue, parentTaskId, sprintId, backlog, null, null, null, dueDateFrom, dueDateTo, keyword, assigneeEmail, pageable);
    }

    @Transactional(readOnly = true)
    public PagedResponse<TaskResponse> searchTasks(
            Long projectId,
            TaskStatus status,
            TaskPriority priority,
            Boolean overdue,
            Long parentTaskId,
            Long sprintId,
            Boolean backlog,
            List<Long> labelIds,
            List<String> labelNames,
            LabelMatchMode labelMode,
            LocalDate dueDateFrom,
            LocalDate dueDateTo,
            String keyword,
            String assigneeEmail,
            Pageable pageable) {

        if (projectId != null) {
            projectService.findProjectEntityById(projectId);
        }

        if (dueDateFrom != null && dueDateTo != null && dueDateFrom.isAfter(dueDateTo)) {
            throw new IllegalArgumentException("dueDateFrom must not be after dueDateTo");
        }

        if (labelIds != null) {
            for (Long labelId : labelIds) {
                if (labelId == null) {
                    throw new IllegalArgumentException("Label IDs must not contain null");
                }
            }
        }

        Pageable effectivePageable = pageable != null
                ? pageable
                : PageRequest.of(0, 20, Sort.by("id").ascending());

        if (effectivePageable.isPaged() && effectivePageable.getPageSize() > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("Page size must not exceed " + MAX_PAGE_SIZE);
        }

        for (Sort.Order order : effectivePageable.getSort()) {
            if (!ALLOWED_SORT_FIELDS.contains(order.getProperty())) {
                throw new IllegalArgumentException("Invalid sort field: " + order.getProperty());
            }
        }

        LocalDate today = LocalDate.now();
        LabelMatchMode effectiveLabelMode = labelMode != null ? labelMode : LabelMatchMode.OR;
        Specification<Task> spec = Specification.where(TaskSpecification.hasProjectId(projectId))
                .and(TaskSpecification.hasParentTaskId(parentTaskId))
                .and(TaskSpecification.hasSprintId(sprintId))
                .and(TaskSpecification.isBacklog(backlog))
                .and(TaskSpecification.hasStatus(status))
                .and(TaskSpecification.hasPriority(priority))
                .and(TaskSpecification.isOverdue(overdue, today))
                .and(TaskSpecification.hasLabelIds(labelIds, effectiveLabelMode))
                .and(TaskSpecification.hasLabelNames(labelNames, effectiveLabelMode))
                .and(TaskSpecification.dueDateFrom(dueDateFrom))
                .and(TaskSpecification.dueDateTo(dueDateTo))
                .and(TaskSpecification.keywordContains(keyword))
                .and(TaskSpecification.hasAssigneeEmail(assigneeEmail));

        Page<Task> taskPage = taskRepository.findAll(spec, effectivePageable);
        List<TaskResponse> content = new ArrayList<>();
        for (Task task : taskPage.getContent()) {
            content.add(mapToResponse(task, today));
        }

        return new PagedResponse<>(
                content,
                taskPage.getNumber(),
                taskPage.getSize(),
                taskPage.getTotalElements(),
                taskPage.getTotalPages(),
                taskPage.isFirst(),
                taskPage.isLast()
        );
    }

    @Transactional(readOnly = true)
    public TaskResponse getTaskById(Long taskId) {
        Task task = findTaskEntityById(taskId);
        return mapToResponse(task);
    }

    public TaskResponse updateTask(Long taskId, TaskRequest request) {
        return updateTask(taskId, request, LocalDate.now());
    }

    public TaskResponse updateTask(Long taskId, TaskRequest request, LocalDate referenceDate) {
        validateEstimatedHours(request.getEstimatedHours());
        Task task = findTaskEntityById(taskId);
        String oldTitle = task.getTitle();
        TaskStatus oldStatus = task.getStatus();
        TaskPriority oldPriority = task.getPriority() != null ? task.getPriority() : TaskPriority.MEDIUM;
        LocalDate oldDueDate = task.getDueDate();
        String oldAssignee = task.getAssigneeEmail();

        TaskStatus targetStatus = request.getStatus() != null ? request.getStatus() : oldStatus;
        boolean statusChanged = targetStatus != oldStatus;
        Role actorRole = resolveRoleFromSecurityContext();
        String actorEmail = resolvePrincipalFromSecurityContext();

        if (statusChanged) {
            workflowStateMachine.validateTransition(oldStatus, targetStatus, actorRole, request.getResolutionComment());
        }

        LocalDate newDueDate = request.getDueDate();
        LocalDate effectiveDate = referenceDate != null ? referenceDate : LocalDate.now();
        boolean wasOverdue = isTaskOverdue(task, effectiveDate);

        validateDeadlineShiftOnUpdate(oldStatus, targetStatus, oldDueDate, newDueDate, effectiveDate);

        Task newParentTask = null;
        if (request.getParentTaskId() != null) {
            newParentTask = validateAndResolveParentTask(task, request.getParentTaskId());
        }

        Sprint newSprint = null;
        Long taskProjectId = task.getProject() != null ? task.getProject().getId() : null;
        if (request.getSprintId() != null) {
            newSprint = validateAndResolveSprint(taskProjectId, request.getSprintId());
        }

        Set<Label> newLabels = null;
        if (request.getLabelIds() != null) {
            newLabels = resolveLabels(taskProjectId, request.getLabelIds());
        }

        Set<Task> newBlockers = null;
        if (request.getBlockerTaskIds() != null) {
            newBlockers = resolveBlockerTasks(task.getId(), request.getBlockerTaskIds());
        }

        List<TaskChecklistItem> updatedChecklist = null;
        if (request.getChecklistItems() != null) {
            updatedChecklist = buildChecklistItems(request.getChecklistItems());
        }

        Collection<Task> effectiveBlockers = newBlockers != null ? newBlockers : task.getBlockedBy();
        if (targetStatus == TaskStatus.DONE) {
            validateNoIncompleteBlockers(effectiveBlockers);
        }

        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        if (statusChanged) {
            applyStatusAndResolutionComment(task, targetStatus, request.getResolutionComment());
        } else if (request.getResolutionComment() != null) {
            String normalizedComment = normalizeAndValidateOptionalResolutionComment(request.getResolutionComment());
            if (normalizedComment != null) {
                task.setResolutionComment(normalizedComment);
            }
        }
        if (request.getPriority() != null) {
            task.setPriority(request.getPriority());
        } else if (task.getPriority() == null) {
            task.setPriority(TaskPriority.MEDIUM);
        }
        task.setDueDate(newDueDate);
        task.setAssigneeEmail(request.getAssigneeEmail());
        if (request.getEstimatedHours() != null) {
            task.setEstimatedHours(request.getEstimatedHours());
        }
        if (updatedChecklist != null) {
            task.getChecklistItems().clear();
            task.getChecklistItems().addAll(updatedChecklist);
        }

        if (request.getParentTaskId() != null) {
            applyParentTaskChange(task, newParentTask);
        }
        if (request.getSprintId() != null) {
            applySprintChange(task, newSprint);
        }
        if (newLabels != null) {
            applyLabelsReplacement(task, newLabels);
        }
        if (newBlockers != null) {
            applyBlockersReplacement(task, newBlockers);
        }

        Task updated = taskRepository.save(task);
        if (statusChanged) {
            recordStatusHistory(
                    updated,
                    oldStatus,
                    updated.getStatus(),
                    actorEmail,
                    actorRole,
                    updated.getResolutionComment()
            );
        }
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Updated task title from '" + oldTitle + "' to '" + updated.getTitle()
                            + "', status from " + oldStatus + " to " + updated.getStatus()
                            + ", priority from " + oldPriority + " to " + updated.getPriority()
                            + ", dueDate from " + oldDueDate + " to " + updated.getDueDate()
                            + ", assignee from '" + oldAssignee + "' to '" + updated.getAssigneeEmail() + "'"
                            + (statusChanged && updated.getResolutionComment() != null
                                    ? ", resolutionComment='" + updated.getResolutionComment() + "'"
                                    : "")
            );
        }
        if (eventPublisher != null) {
            String newAssignee = updated.getAssigneeEmail();
            if (hasText(newAssignee) && !equalsIgnoreCaseTrimmed(oldAssignee, newAssignee)) {
                publishTaskAssignedEvent(updated);
            }
            if (isTaskOverdue(updated, effectiveDate) && !wasOverdue) {
                publishTaskOverdueEvent(updated);
            }
        }
        return mapToResponse(updated, effectiveDate);
    }

    public TaskResponse assignTaskToSprint(Long taskId, Long sprintId) {
        Task task = findTaskEntityById(taskId);
        Long oldSprintId = task.getSprint() != null ? task.getSprint().getId() : null;
        Sprint targetSprint = null;
        if (sprintId != null) {
            Long taskProjectId = task.getProject() != null ? task.getProject().getId() : null;
            targetSprint = validateAndResolveSprint(taskProjectId, sprintId);
        }
        applySprintChange(task, targetSprint);
        Task updated = taskRepository.save(task);
        if (auditLogService != null) {
            String details = sprintId != null
                    ? "Assigned task from sprintId=" + oldSprintId + " to sprintId=" + sprintId
                    : "Moved task from sprintId=" + oldSprintId + " to backlog";
            auditLogService.record(
                    "Task",
                    updated.getId(),
                    AuditAction.UPDATE,
                    details
            );
        }
        return mapToResponse(updated);
    }

    public TaskResponse updateTaskEstimate(Long taskId, Double estimatedHours) {
        validateEstimatedHours(estimatedHours);
        Task task = findTaskEntityById(taskId);
        Double oldEstimate = task.getEstimatedHours();
        task.setEstimatedHours(estimatedHours);
        Task updated = taskRepository.save(task);
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Updated estimatedHours from " + oldEstimate + " to " + updated.getEstimatedHours()
            );
        }
        return mapToResponse(updated);
    }

    public TaskResponse updateTaskStatus(Long taskId, TaskStatus status) {
        return updateTaskStatus(taskId, status, null);
    }

    public TaskResponse updateTaskStatus(Long taskId, TaskStatus status, String resolutionComment) {
        return updateTaskStatus(
                taskId,
                status,
                resolutionComment,
                resolveRoleFromSecurityContext(),
                resolvePrincipalFromSecurityContext()
        );
    }

    public TaskResponse updateTaskStatus(
            Long taskId,
            TaskStatus status,
            String resolutionComment,
            Role actorRole,
            String actorEmail) {
        if (status == null) {
            throw new IllegalArgumentException("Status is required");
        }
        Task task = findTaskEntityById(taskId);
        TaskStatus oldStatus = task.getStatus();
        Role effectiveRole = actorRole != null ? actorRole : Role.MEMBER;
        String effectiveEmail = (actorEmail != null && !actorEmail.trim().isEmpty())
                ? actorEmail.trim()
                : "SYSTEM";

        workflowStateMachine.validateTransition(oldStatus, status, effectiveRole, resolutionComment);

        if (status == TaskStatus.DONE) {
            validateNoIncompleteBlockers(task.getBlockedBy());
        }

        applyStatusAndResolutionComment(task, status, resolutionComment);
        Task updated = taskRepository.save(task);
        recordStatusHistory(
                updated,
                oldStatus,
                updated.getStatus(),
                effectiveEmail,
                effectiveRole,
                updated.getResolutionComment()
        );
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Updated task status from " + oldStatus + " to " + updated.getStatus()
                            + (updated.getResolutionComment() != null
                                    ? ", resolutionComment='" + updated.getResolutionComment() + "'"
                                    : "")
            );
        }
        return mapToResponse(updated);
    }

    public TaskResponse updateParentTask(Long taskId, Long parentTaskId) {
        Task task = findTaskEntityById(taskId);
        Long oldParentId = task.getParentTask() != null ? task.getParentTask().getId() : null;
        Task newParent = null;
        if (parentTaskId != null) {
            newParent = validateAndResolveParentTask(task, parentTaskId);
        }
        applyParentTaskChange(task, newParent);
        Task updated = taskRepository.save(task);
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Updated parentTaskId from " + oldParentId + " to " + parentTaskId
            );
        }
        return mapToResponse(updated);
    }

    public TaskResponse addBlocker(Long taskId, Long blockerTaskId) {
        if (blockerTaskId == null) {
            throw new IllegalArgumentException("Blocker task ID is required");
        }
        Task task = findTaskEntityById(taskId);
        if (Objects.equals(taskId, blockerTaskId)) {
            throw new IllegalArgumentException("A task cannot block itself");
        }
        Task blocker = findTaskEntityById(blockerTaskId);
        if (containsTaskWithId(task.getBlockedBy(), blockerTaskId)) {
            throw new DuplicateResourceException("Task " + taskId + " is already blocked by task " + blockerTaskId);
        }
        if (wouldCreateBlockerCycle(taskId, blocker)) {
            throw new CircularDependencyException(
                    "Adding blocker task " + blockerTaskId + " to task " + taskId + " would create a circular dependency"
            );
        }
        task.getBlockedBy().add(blocker);
        blocker.getBlocking().add(task);
        Task updated = taskRepository.save(task);
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Added blocker taskId=" + blockerTaskId + " to taskId=" + taskId
            );
        }
        return mapToResponse(updated);
    }

    public void removeBlocker(Long taskId, Long blockerTaskId) {
        if (blockerTaskId == null) {
            throw new IllegalArgumentException("Blocker task ID is required");
        }
        Task task = findTaskEntityById(taskId);
        Task blocker = findTaskEntityById(blockerTaskId);
        boolean removed = task.getBlockedBy().removeIf(b -> Objects.equals(b.getId(), blockerTaskId));
        if (!removed) {
            throw new ResourceNotFoundException("Task " + taskId + " is not blocked by task " + blockerTaskId);
        }
        blocker.getBlocking().removeIf(t -> Objects.equals(t.getId(), taskId));
        taskRepository.save(task);
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    taskId,
                    AuditAction.UPDATE,
                    "Removed blocker taskId=" + blockerTaskId + " from taskId=" + taskId
            );
        }
    }

    public TaskResponse updateTaskPriority(Long taskId, TaskPriority priority) {
        if (priority == null) {
            throw new IllegalArgumentException("Priority is required");
        }
        Task task = findTaskEntityById(taskId);
        TaskPriority oldPriority = task.getPriority() != null ? task.getPriority() : TaskPriority.MEDIUM;
        task.setPriority(priority);
        Task updated = taskRepository.save(task);
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Updated task priority from " + oldPriority + " to " + updated.getPriority()
            );
        }
        return mapToResponse(updated);
    }

    public TaskResponse shiftDeadline(Long taskId, LocalDate newDueDate) {
        return shiftDeadline(taskId, newDueDate, LocalDate.now());
    }

    public TaskResponse shiftDeadline(Long taskId, LocalDate newDueDate, LocalDate referenceDate) {
        if (newDueDate == null) {
            throw new InvalidDeadlineShiftException("Due date is required");
        }
        Task task = findTaskEntityById(taskId);
        if (task.getStatus() == TaskStatus.DONE || task.getStatus() == TaskStatus.ARCHIVED) {
            throw new InvalidDeadlineShiftException("Cannot shift deadline of a completed or archived task");
        }
        LocalDate effectiveDate = referenceDate != null ? referenceDate : LocalDate.now();
        if (newDueDate.isBefore(effectiveDate)) {
            throw new InvalidDeadlineShiftException("Cannot shift deadline to a past date");
        }
        LocalDate oldDueDate = task.getDueDate();
        if (oldDueDate != null && newDueDate.isBefore(oldDueDate)) {
            throw new InvalidDeadlineShiftException("Cannot shift deadline to an earlier date than the current due date");
        }
        task.setDueDate(newDueDate);
        Task updated = taskRepository.save(task);
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Shifted task deadline from " + oldDueDate + " to " + updated.getDueDate()
            );
        }
        return mapToResponse(updated, effectiveDate);
    }

    public TaskResponse assignTask(Long taskId, String assigneeEmail) {
        Task task = findTaskEntityById(taskId);
        if (task.getStatus() == TaskStatus.ARCHIVED) {
            throw new InvalidWorkflowTransitionException("Cannot reassign an archived task");
        }
        String oldAssignee = task.getAssigneeEmail();
        String normalizedAssignee = assigneeEmail != null ? assigneeEmail.trim() : null;
        task.setAssigneeEmail(normalizedAssignee);
        Task updated = taskRepository.save(task);
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Assigned task from '" + oldAssignee + "' to '" + updated.getAssigneeEmail() + "'"
            );
        }
        if (eventPublisher != null
                && hasText(updated.getAssigneeEmail())
                && !equalsIgnoreCaseTrimmed(oldAssignee, updated.getAssigneeEmail())) {
            publishTaskAssignedEvent(updated);
        }
        return mapToResponse(updated);
    }

    public void deleteTask(Long taskId) {
        Task task = findTaskEntityById(taskId);
        deleteTaskRecursively(task);
    }

    private void deleteTaskRecursively(Task task) {
        List<Task> subtasks = new ArrayList<>(taskRepository.findByParentTaskIdOrderByIdAsc(task.getId()));
        if (subtasks.isEmpty() && task.getSubtasks() != null && !task.getSubtasks().isEmpty()) {
            subtasks = new ArrayList<>(task.getSubtasks());
        }
        for (Task subtask : subtasks) {
            deleteTaskRecursively(subtask);
        }

        List<Task> blockedTasks = taskRepository.findTasksBlockedBy(task.getId());
        if (blockedTasks != null) {
            for (Task blockedTask : blockedTasks) {
                blockedTask.getBlockedBy().removeIf(b -> Objects.equals(b.getId(), task.getId()));
                taskRepository.save(blockedTask);
            }
        }
        if (task.getBlocking() != null) {
            for (Task blockedTask : new ArrayList<>(task.getBlocking())) {
                blockedTask.getBlockedBy().removeIf(b -> Objects.equals(b.getId(), task.getId()));
            }
            task.getBlocking().clear();
        }
        if (task.getBlockedBy() != null) {
            for (Task blocker : new ArrayList<>(task.getBlockedBy())) {
                if (blocker.getBlocking() != null) {
                    blocker.getBlocking().removeIf(t -> Objects.equals(t.getId(), task.getId()));
                }
            }
            task.getBlockedBy().clear();
        }
        if (task.getLabels() != null) {
            for (Label label : new ArrayList<>(task.getLabels())) {
                if (label.getTasks() != null) {
                    label.getTasks().removeIf(t -> Objects.equals(t.getId(), task.getId()));
                }
            }
            task.getLabels().clear();
        }
        if (task.getParentTask() != null) {
            task.getParentTask().getSubtasks().removeIf(s -> Objects.equals(s.getId(), task.getId()));
            task.setParentTask(null);
        }
        if (task.getSprint() != null) {
            if (task.getSprint().getTasks() != null) {
                task.getSprint().getTasks().removeIf(t -> Objects.equals(t.getId(), task.getId()));
            }
            task.setSprint(null);
        }

        Long id = task.getId();
        String title = task.getTitle();
        taskRepository.delete(task);
        if (auditLogService != null) {
            auditLogService.record(
                    "Task",
                    id,
                    AuditAction.DELETE,
                    "Deleted task title='" + title + "'"
            );
        }
    }

    @Transactional(readOnly = true)
    public boolean isTaskOverdue(Task task) {
        return isTaskOverdue(task, LocalDate.now());
    }

    @Transactional(readOnly = true)
    public boolean isTaskOverdue(Task task, LocalDate referenceDate) {
        if (task == null
                || task.getDueDate() == null
                || task.getStatus() == TaskStatus.DONE
                || task.getStatus() == TaskStatus.ARCHIVED) {
            return false;
        }
        LocalDate effectiveDate = referenceDate != null ? referenceDate : LocalDate.now();
        return task.getDueDate().isBefore(effectiveDate);
    }

    private List<TaskChecklistItem> buildChecklistItems(List<TaskChecklistItemDto> itemDtos) {
        List<TaskChecklistItem> items = new ArrayList<>();
        if (itemDtos == null || itemDtos.isEmpty()) {
            return items;
        }
        for (TaskChecklistItemDto dto : itemDtos) {
            if (dto == null || dto.getTitle() == null || dto.getTitle().trim().isEmpty()) {
                throw new IllegalArgumentException("Checklist item title is required");
            }
            String trimmed = dto.getTitle().trim();
            if (trimmed.length() > MAX_CHECKLIST_ITEM_LENGTH) {
                throw new IllegalArgumentException(
                        "Checklist item title must not exceed " + MAX_CHECKLIST_ITEM_LENGTH + " characters"
                );
            }
            items.add(new TaskChecklistItem(trimmed, dto.isCompleted()));
        }
        return items;
    }

    private List<TaskChecklistItemDto> mapChecklistItems(List<TaskChecklistItem> items) {
        if (items == null || items.isEmpty()) {
            return Collections.emptyList();
        }
        List<TaskChecklistItemDto> dtos = new ArrayList<>();
        for (TaskChecklistItem item : items) {
            if (item != null) {
                dtos.add(new TaskChecklistItemDto(item.getTitle(), item.isCompleted()));
            }
        }
        return dtos;
    }

    private void applyStatusAndResolutionComment(Task task, TaskStatus targetStatus, String resolutionComment) {
        task.setStatus(targetStatus);
        applyStatusLifecycleTimestamps(task, targetStatus, LocalDateTime.now());
        if (workflowStateMachine.requiresResolutionComment(targetStatus)) {
            task.setResolutionComment(resolutionComment.trim());
        } else if (targetStatus == TaskStatus.ARCHIVED || targetStatus == TaskStatus.DONE) {
            if (hasText(resolutionComment)) {
                task.setResolutionComment(resolutionComment.trim());
            } else if (targetStatus == TaskStatus.DONE) {
                task.setResolutionComment(null);
            }
        } else {
            task.setResolutionComment(null);
        }
    }

    private void applyStatusLifecycleTimestamps(Task task, TaskStatus targetStatus, LocalDateTime timestamp) {
        if (targetStatus == TaskStatus.IN_PROGRESS || targetStatus == TaskStatus.IN_REVIEW) {
            if (task.getStartedAt() == null) {
                task.setStartedAt(timestamp);
            }
            task.setResolvedAt(null);
        } else if (targetStatus == TaskStatus.DONE || targetStatus == TaskStatus.ARCHIVED) {
            if (task.getStartedAt() == null) {
                task.setStartedAt(timestamp);
            }
            if (task.getResolvedAt() == null) {
                task.setResolvedAt(timestamp);
            }
        } else {
            task.setResolvedAt(null);
        }
    }

    private String normalizeAndValidateOptionalResolutionComment(String resolutionComment) {
        if (resolutionComment == null || resolutionComment.trim().isEmpty()) {
            return null;
        }
        String trimmed = resolutionComment.trim();
        if (trimmed.length() > WorkflowStateMachine.MAX_RESOLUTION_COMMENT_LENGTH) {
            throw new IllegalArgumentException(
                    "Resolution comment must not exceed " + WorkflowStateMachine.MAX_RESOLUTION_COMMENT_LENGTH + " characters"
            );
        }
        return trimmed;
    }

    private void recordStatusHistory(
            Task task,
            TaskStatus fromStatus,
            TaskStatus toStatus,
            String actorEmail,
            Role actorRole,
            String resolutionComment) {
        if (taskStatusHistoryRepository == null || task == null) {
            return;
        }
        String email = (actorEmail != null && !actorEmail.trim().isEmpty()) ? actorEmail.trim() : "SYSTEM";
        String roleLabel = actorRole != null ? "ROLE_" + actorRole.name() : "SYSTEM";
        TaskStatusHistory entry = new TaskStatusHistory(
                task,
                fromStatus,
                toStatus,
                email,
                roleLabel,
                resolutionComment
        );
        TaskStatusHistory saved = taskStatusHistoryRepository.save(entry);
        if (task.getStatusHistory() != null) {
            task.getStatusHistory().add(saved);
        }
    }

    private Role resolveRoleFromSecurityContext() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (isRealAuthenticatedUser(authentication) && authentication.getAuthorities() != null) {
            for (GrantedAuthority authority : authentication.getAuthorities()) {
                if ("ROLE_ADMIN".equals(authority.getAuthority())) {
                    return Role.ADMIN;
                }
            }
        }
        return Role.MEMBER;
    }

    private String resolvePrincipalFromSecurityContext() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (isRealAuthenticatedUser(authentication)) {
            return authentication.getName();
        }
        return "SYSTEM";
    }

    private boolean isRealAuthenticatedUser(Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)
                && authentication.getName() != null
                && !"anonymousUser".equals(authentication.getName());
    }

    private Set<Label> resolveLabels(Long projectId, List<Long> labelIds) {
        if (labelIds == null || labelIds.isEmpty()) {
            return new LinkedHashSet<>();
        }
        Map<Long, Label> resolvedById = new LinkedHashMap<>();
        for (Long labelId : labelIds) {
            if (labelId == null) {
                throw new IllegalArgumentException("Label ID must not be null");
            }
            if (!resolvedById.containsKey(labelId)) {
                Label label = findLabelEntityById(labelId);
                Long labelProjectId = label.getProject() != null ? label.getProject().getId() : null;
                if (!Objects.equals(projectId, labelProjectId)) {
                    throw new IllegalArgumentException("Label must belong to the same project as the task");
                }
                resolvedById.put(labelId, label);
            }
        }
        return new LinkedHashSet<>(resolvedById.values());
    }

    private Label findLabelEntityById(Long labelId) {
        if (labelRepository == null) {
            throw new IllegalStateException("LabelRepository is not configured");
        }
        return labelRepository.findById(labelId)
                .orElseThrow(() -> new ResourceNotFoundException("Label not found with id: " + labelId));
    }

    private void applyLabelsReplacement(Task task, Set<Label> newLabels) {
        if (task.getLabels() != null) {
            for (Label oldLabel : new ArrayList<>(task.getLabels())) {
                if (!containsLabelWithId(newLabels, oldLabel.getId()) && oldLabel.getTasks() != null) {
                    oldLabel.getTasks().removeIf(t -> Objects.equals(t.getId(), task.getId()));
                }
            }
            task.getLabels().clear();
            task.getLabels().addAll(newLabels);
        } else {
            task.setLabels(new LinkedHashSet<>(newLabels));
        }
        for (Label label : newLabels) {
            if (label.getTasks() != null && !containsTaskWithId(label.getTasks(), task.getId())) {
                label.getTasks().add(task);
            }
        }
    }

    private boolean containsLabelWithId(Collection<Label> labels, Long labelId) {
        if (labels == null || labelId == null) {
            return false;
        }
        for (Label l : labels) {
            if (l != null && Objects.equals(l.getId(), labelId)) {
                return true;
            }
        }
        return false;
    }

    private void validateEstimatedHours(Double estimatedHours) {
        if (estimatedHours != null && (!Double.isFinite(estimatedHours) || estimatedHours <= 0.0)) {
            throw new IllegalArgumentException("Estimated hours must be greater than 0");
        }
    }

    private Sprint validateAndResolveSprint(Long taskProjectId, Long sprintId) {
        Sprint sprint = findSprintEntityById(sprintId);
        Long sprintProjectId = sprint.getProject() != null ? sprint.getProject().getId() : null;
        if (!Objects.equals(taskProjectId, sprintProjectId)) {
            throw new IllegalArgumentException("Sprint must belong to the same project as the task");
        }
        if (sprint.getStatus() == SprintStatus.COMPLETED) {
            throw new InvalidSprintStateException("Cannot assign task to a completed sprint");
        }
        return sprint;
    }

    private void applySprintChange(Task task, Sprint newSprint) {
        Sprint oldSprint = task.getSprint();
        if (oldSprint != null && (newSprint == null || !Objects.equals(oldSprint.getId(), newSprint.getId()))) {
            if (oldSprint.getTasks() != null) {
                oldSprint.getTasks().removeIf(t -> Objects.equals(t.getId(), task.getId()));
            }
        }
        task.setSprint(newSprint);
        if (newSprint != null && newSprint.getTasks() != null && !containsTaskWithId(newSprint.getTasks(), task.getId())) {
            newSprint.getTasks().add(task);
        }
    }

    private Sprint findSprintEntityById(Long sprintId) {
        if (sprintRepository == null) {
            throw new IllegalStateException("SprintRepository is not configured");
        }
        return sprintRepository.findById(sprintId)
                .orElseThrow(() -> new ResourceNotFoundException("Sprint not found with id: " + sprintId));
    }

    private Task validateAndResolveParentTask(Task task, Long parentTaskId) {
        if (Objects.equals(task.getId(), parentTaskId)) {
            throw new IllegalArgumentException("A task cannot be its own parent");
        }
        Task candidateParent = findTaskEntityById(parentTaskId);
        Long taskProjectId = task.getProject() != null ? task.getProject().getId() : null;
        validateSameProject(taskProjectId, candidateParent);
        if (wouldCreateParentCycle(task.getId(), candidateParent)) {
            throw new CircularDependencyException(
                    "Setting parent task " + parentTaskId + " on task " + task.getId() + " would create a circular subtask hierarchy"
            );
        }
        return candidateParent;
    }

    private void validateSameProject(Long projectId, Task parentTask) {
        Long parentProjectId = parentTask.getProject() != null ? parentTask.getProject().getId() : null;
        if (!Objects.equals(projectId, parentProjectId)) {
            throw new IllegalArgumentException("Parent task must belong to the same project");
        }
    }

    private boolean wouldCreateParentCycle(Long taskId, Task candidateParent) {
        if (taskId == null || candidateParent == null) {
            return false;
        }
        Set<Long> visited = new HashSet<>();
        Task current = candidateParent;
        while (current != null) {
            if (Objects.equals(taskId, current.getId())) {
                return true;
            }
            if (current.getId() != null && !visited.add(current.getId())) {
                break;
            }
            current = current.getParentTask();
        }
        return false;
    }

    private Set<Task> resolveBlockerTasks(Long taskId, List<Long> blockerTaskIds) {
        Map<Long, Task> resolvedById = new LinkedHashMap<>();
        for (Long blockerId : blockerTaskIds) {
            if (blockerId == null) {
                throw new IllegalArgumentException("Blocker task ID must not be null");
            }
            if (taskId != null && Objects.equals(taskId, blockerId)) {
                throw new IllegalArgumentException("A task cannot block itself");
            }
            if (!resolvedById.containsKey(blockerId)) {
                Task blocker = findTaskEntityById(blockerId);
                if (taskId != null && wouldCreateBlockerCycle(taskId, blocker)) {
                    throw new CircularDependencyException(
                            "Adding blocker task " + blockerId + " to task " + taskId + " would create a circular dependency"
                    );
                }
                resolvedById.put(blockerId, blocker);
            }
        }
        return new LinkedHashSet<>(resolvedById.values());
    }

    private boolean wouldCreateBlockerCycle(Long taskId, Task candidateBlocker) {
        if (taskId == null || candidateBlocker == null) {
            return false;
        }
        if (Objects.equals(taskId, candidateBlocker.getId())) {
            return true;
        }
        Set<Long> visited = new HashSet<>();
        Queue<Task> queue = new ArrayDeque<>();
        queue.add(candidateBlocker);
        if (candidateBlocker.getId() != null) {
            visited.add(candidateBlocker.getId());
        }
        while (!queue.isEmpty()) {
            Task current = queue.poll();
            if (current.getBlockedBy() != null) {
                for (Task nextBlocker : current.getBlockedBy()) {
                    if (nextBlocker == null) {
                        continue;
                    }
                    if (Objects.equals(taskId, nextBlocker.getId())) {
                        return true;
                    }
                    if (nextBlocker.getId() == null || visited.add(nextBlocker.getId())) {
                        queue.add(nextBlocker);
                    }
                }
            }
        }
        return false;
    }

    private void validateNoIncompleteBlockers(Collection<Task> blockers) {
        if (blockers == null || blockers.isEmpty()) {
            return;
        }
        List<Long> incompleteIds = new ArrayList<>();
        for (Task blocker : blockers) {
            if (blocker != null
                    && blocker.getStatus() != TaskStatus.DONE
                    && blocker.getStatus() != TaskStatus.ARCHIVED) {
                incompleteIds.add(blocker.getId());
            }
        }
        if (!incompleteIds.isEmpty()) {
            throw new TaskBlockedException(
                    "Cannot move task to DONE while blocker tasks are not DONE: " + incompleteIds
            );
        }
    }

    private void applyParentTaskChange(Task task, Task newParent) {
        Task oldParent = task.getParentTask();
        if (oldParent != null && (newParent == null || !Objects.equals(oldParent.getId(), newParent.getId()))) {
            if (oldParent.getSubtasks() != null) {
                oldParent.getSubtasks().removeIf(s -> Objects.equals(s.getId(), task.getId()));
            }
        }
        task.setParentTask(newParent);
        if (newParent != null && newParent.getSubtasks() != null && !containsTaskWithId(newParent.getSubtasks(), task.getId())) {
            newParent.getSubtasks().add(task);
        }
    }

    private void applyBlockersReplacement(Task task, Set<Task> newBlockers) {
        if (task.getBlockedBy() != null) {
            for (Task oldBlocker : new ArrayList<>(task.getBlockedBy())) {
                if (!containsTaskWithId(newBlockers, oldBlocker.getId()) && oldBlocker.getBlocking() != null) {
                    oldBlocker.getBlocking().removeIf(t -> Objects.equals(t.getId(), task.getId()));
                }
            }
            task.getBlockedBy().clear();
            task.getBlockedBy().addAll(newBlockers);
        } else {
            task.setBlockedBy(new LinkedHashSet<>(newBlockers));
        }
        for (Task blocker : newBlockers) {
            if (blocker.getBlocking() != null && !containsTaskWithId(blocker.getBlocking(), task.getId())) {
                blocker.getBlocking().add(task);
            }
        }
    }

    private boolean containsTaskWithId(Collection<Task> tasks, Long targetId) {
        if (tasks == null || targetId == null) {
            return false;
        }
        for (Task t : tasks) {
            if (t != null && Objects.equals(t.getId(), targetId)) {
                return true;
            }
        }
        return false;
    }

    private void publishTaskAssignedEvent(Task task) {
        TaskPriority priority = task.getPriority() != null ? task.getPriority() : TaskPriority.MEDIUM;
        eventPublisher.publishEvent((Object) new TaskAssignedEvent(
                this,
                task.getId(),
                task.getProject().getId(),
                task.getTitle(),
                task.getAssigneeEmail().trim(),
                task.getDueDate(),
                priority,
                LocalDateTime.now()
        ));
    }

    private void publishTaskOverdueEvent(Task task) {
        TaskPriority priority = task.getPriority() != null ? task.getPriority() : TaskPriority.MEDIUM;
        eventPublisher.publishEvent((Object) new TaskOverdueEvent(
                this,
                task.getId(),
                task.getProject().getId(),
                task.getTitle(),
                task.getDueDate(),
                task.getAssigneeEmail(),
                priority,
                task.getStatus(),
                LocalDateTime.now()
        ));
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

    private void validateDeadlineShiftOnUpdate(
            TaskStatus oldStatus,
            TaskStatus targetStatus,
            LocalDate oldDueDate,
            LocalDate newDueDate,
            LocalDate referenceDate) {
        if (Objects.equals(oldDueDate, newDueDate)) {
            return;
        }
        if (oldStatus == TaskStatus.DONE || oldStatus == TaskStatus.ARCHIVED) {
            throw new InvalidDeadlineShiftException("Cannot shift deadline of a completed or archived task");
        }
        if (oldDueDate != null && newDueDate == null) {
            if (targetStatus != TaskStatus.DONE && targetStatus != TaskStatus.ARCHIVED) {
                throw new InvalidDeadlineShiftException("Cannot remove due date from an active task");
            }
            return;
        }
        if (oldDueDate != null && newDueDate.isBefore(oldDueDate)) {
            throw new InvalidDeadlineShiftException("Cannot shift deadline to an earlier date than the current due date");
        }
        if (oldDueDate == null && newDueDate != null && newDueDate.isBefore(referenceDate)) {
            throw new InvalidDeadlineShiftException("Cannot set deadline to a past date");
        }
    }

    private Task findTaskEntityById(Long taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));
    }

    private TaskResponse mapToResponse(Task task) {
        return mapToResponse(task, LocalDate.now());
    }

    private TaskResponse mapToResponse(Task task, LocalDate referenceDate) {
        TaskPriority priority = task.getPriority() != null ? task.getPriority() : TaskPriority.MEDIUM;
        Long parentTaskId = task.getParentTask() != null ? task.getParentTask().getId() : null;
        List<Long> subtaskIds = extractSortedIds(task.getSubtasks());
        List<Long> blockerTaskIds = extractSortedIds(task.getBlockedBy());
        List<Long> blockingTaskIds = extractSortedIds(task.getBlocking());
        double totalLoggedHours = calculateTotalLoggedHours(task.getWorkLogs());
        Long sprintId = task.getSprint() != null ? task.getSprint().getId() : null;
        String sprintName = task.getSprint() != null ? task.getSprint().getName() : null;
        Long projectId = task.getProject() != null ? task.getProject().getId() : null;
        List<LabelResponse> labelResponses = mapLabels(task.getLabels(), projectId);
        List<Long> labelIds = extractLabelIds(labelResponses);
        List<TaskChecklistItemDto> checklistDtos = mapChecklistItems(task.getChecklistItems());
        return new TaskResponse(
                task.getId(),
                projectId,
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                priority,
                task.getDueDate(),
                task.getAssigneeEmail(),
                task.getEstimatedHours(),
                totalLoggedHours,
                isTaskOverdue(task, referenceDate),
                parentTaskId,
                subtaskIds,
                blockerTaskIds,
                blockingTaskIds,
                sprintId,
                sprintName,
                labelIds,
                labelResponses,
                task.getResolutionComment(),
                task.getCreatedAt(),
                task.getStartedAt(),
                task.getResolvedAt(),
                task.isSlaBreached(),
                task.getSlaBreachedAt(),
                task.getRecurringTemplateId(),
                checklistDtos
        );
    }

    private List<LabelResponse> mapLabels(Collection<Label> labels, Long projectId) {
        if (labels == null || labels.isEmpty()) {
            return Collections.emptyList();
        }
        List<Label> sorted = new ArrayList<>();
        for (Label label : labels) {
            if (label != null) {
                sorted.add(label);
            }
        }
        sorted.sort(Comparator.comparing(Label::getName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                .thenComparing(Label::getId, Comparator.nullsLast(Comparator.naturalOrder())));
        List<LabelResponse> responses = new ArrayList<>();
        for (Label label : sorted) {
            int taskCount = label.getTasks() != null ? label.getTasks().size() : 0;
            Long labelProjectId = label.getProject() != null ? label.getProject().getId() : projectId;
            responses.add(new LabelResponse(label.getId(), labelProjectId, label.getName(), label.getColor(), label.getCreatedAt(), taskCount));
        }
        return responses;
    }

    private List<Long> extractLabelIds(List<LabelResponse> labelResponses) {
        if (labelResponses == null || labelResponses.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> ids = new ArrayList<>();
        for (LabelResponse lr : labelResponses) {
            if (lr.getId() != null) {
                ids.add(lr.getId());
            }
        }
        return ids;
    }

    private double calculateTotalLoggedHours(List<WorkLog> workLogs) {
        if (workLogs == null || workLogs.isEmpty()) {
            return 0.0;
        }
        BigDecimal sum = BigDecimal.ZERO;
        for (WorkLog workLog : workLogs) {
            if (workLog != null && workLog.getSpentHours() != null) {
                sum = sum.add(BigDecimal.valueOf(workLog.getSpentHours()));
            }
        }
        return sum.doubleValue();
    }

    private List<Long> extractSortedIds(Collection<Task> tasks) {
        if (tasks == null || tasks.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> ids = new ArrayList<>();
        for (Task related : tasks) {
            if (related != null && related.getId() != null && !ids.contains(related.getId())) {
                ids.add(related.getId());
            }
        }
        Collections.sort(ids);
        return ids;
    }
}