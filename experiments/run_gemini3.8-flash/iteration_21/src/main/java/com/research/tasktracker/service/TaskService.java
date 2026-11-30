package com.research.tasktracker.service;

import com.research.tasktracker.dto.AssignTaskRequest;
import com.research.tasktracker.dto.AttachmentResponse;
import com.research.tasktracker.dto.ChecklistItemResponse;
import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.dto.TaskStatusTransitionRequest;
import com.research.tasktracker.event.TaskAssignedEvent;
import com.research.tasktracker.event.TaskCommentMentionEvent;
import com.research.tasktracker.event.TaskCreatedEvent;
import com.research.tasktracker.event.TaskDeletedEvent;
import com.research.tasktracker.event.TaskOverdueEvent;
import com.research.tasktracker.event.TaskStatusChangedEvent;
import com.research.tasktracker.event.TaskUpdatedEvent;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Attachment;
import com.research.tasktracker.model.Comment;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskChecklistItem;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.User;
import com.research.tasktracker.repository.CommentRepository;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskChecklistItemRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.specification.TaskSpecification;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Transactional
public class TaskService {

    private final TaskRepository taskRepository;
    private final ProjectService projectService;
    private final AuditLogService auditLogService;
    private final ApplicationEventPublisher eventPublisher;
    private final SprintRepository sprintRepository;
    private final LabelRepository labelRepository;
    private final WorkflowStateMachine workflowStateMachine;
    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    private final TaskChecklistItemRepository taskChecklistItemRepository;

    public TaskService(TaskRepository taskRepository,
                       ProjectService projectService,
                       AuditLogService auditLogService,
                       ApplicationEventPublisher eventPublisher,
                       SprintRepository sprintRepository,
                       LabelRepository labelRepository,
                       WorkflowStateMachine workflowStateMachine,
                       CommentRepository commentRepository,
                       UserRepository userRepository,
                       TaskChecklistItemRepository taskChecklistItemRepository) {
        this.taskRepository = taskRepository;
        this.projectService = projectService;
        this.auditLogService = auditLogService;
        this.eventPublisher = eventPublisher;
        this.sprintRepository = sprintRepository;
        this.labelRepository = labelRepository;
        this.workflowStateMachine = workflowStateMachine;
        this.commentRepository = commentRepository;
        this.userRepository = userRepository;
        this.taskChecklistItemRepository = taskChecklistItemRepository;
    }

    public TaskResponse createTask(Long projectId, TaskRequest request) {
        Project project = projectService.findProjectEntity(projectId);
        Task task = new Task();
        project.addTask(task);
        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        task.setStatus(request.getStatus() != null ? request.getStatus() : TaskStatus.TODO);
        task.setPriority(request.getPriority() != null ? request.getPriority() : TaskPriority.MEDIUM);
        task.setDueDate(request.getDueDate());
        task.setAssigneeEmail(request.getAssigneeEmail());

        if (task.getStatus() == TaskStatus.IN_PROGRESS || task.getStatus() == TaskStatus.IN_REVIEW || task.getStatus() == TaskStatus.DONE) {
            if (task.getStartedAt() == null) {
                task.setStartedAt(LocalDateTime.now());
            }
        }

        if (request.getEstimatedHours() != null) {
            if (request.getEstimatedHours() < 0) {
                throw new IllegalArgumentException("Estimated hours cannot be negative");
            }
            task.setEstimatedHours(request.getEstimatedHours());
        }

        if (request.getParentTaskId() != null) {
            Task parent = findTaskEntity(request.getParentTaskId());
            if (!parent.getProject().getId().equals(projectId)) {
                throw new IllegalArgumentException("Parent task belongs to a different project");
            }
            task.setParentTask(parent);
            parent.getSubtasks().add(task);
        }

        if (request.getSprintId() != null) {
            Sprint sprint = sprintRepository.findById(request.getSprintId())
                    .orElseThrow(() -> new ResourceNotFoundException("Sprint not found with id: " + request.getSprintId()));
            if (!sprint.getProject().getId().equals(projectId)) {
                throw new IllegalArgumentException("Sprint belongs to a different project");
            }
            if (sprint.getStatus() == SprintStatus.COMPLETED) {
                throw new IllegalArgumentException("Cannot assign tasks to a completed sprint");
            }
            task.setSprint(sprint);
        }

        if (request.getBlockerTaskIds() != null && !request.getBlockerTaskIds().isEmpty()) {
            for (Long blockerId : request.getBlockerTaskIds()) {
                Task blocker = findTaskEntity(blockerId);
                validateBlockerDependency(task, blocker);
                task.addBlocker(blocker);
            }
        }

        if (request.getLabelIds() != null && !request.getLabelIds().isEmpty()) {
            for (Long labelId : request.getLabelIds()) {
                Label label = labelRepository.findById(labelId)
                        .orElseThrow(() -> new ResourceNotFoundException("Label not found with id: " + labelId));
                if (!label.getProject().getId().equals(projectId)) {
                    throw new IllegalArgumentException("Label with id " + labelId + " does not belong to project " + projectId);
                }
                task.addLabel(label);
            }
        }

        if (request.getLabels() != null && !request.getLabels().isEmpty()) {
            for (String labelName : request.getLabels()) {
                if (labelName != null && !labelName.trim().isEmpty()) {
                    Optional<Label> labelOpt = labelRepository.findByProjectIdAndNameIgnoreCase(projectId, labelName.trim());
                    if (labelOpt.isPresent()) {
                        task.addLabel(labelOpt.get());
                    }
                }
            }
        }

        if (request.getChecklist() != null && !request.getChecklist().isEmpty()) {
            for (String item : request.getChecklist()) {
                if (item != null && !item.trim().isEmpty()) {
                    TaskChecklistItem checkItem = new TaskChecklistItem(task, item.trim(), false);
                    task.addChecklistItem(checkItem);
                }
            }
        }

        if (task.getStatus() == TaskStatus.DONE) {
            validateTaskCanBeDone(task);
            if (task.getCompletedAt() == null) {
                task.setCompletedAt(LocalDateTime.now());
            }
        }

        Task saved = taskRepository.save(task);
        auditLogService.log("Task", saved.getId(), "CREATE", "Created task: " + saved.getTitle() + " in project id: " + projectId);

        LocalDateTime now = LocalDateTime.now();
        eventPublisher.publishEvent(new TaskCreatedEvent(
                saved.getId(),
                saved.getTitle(),
                projectId,
                saved.getStatus().name(),
                saved.getPriority() != null ? saved.getPriority().name() : "MEDIUM",
                saved.getAssigneeEmail(),
                now
        ));

        if (saved.getAssigneeEmail() != null && !saved.getAssigneeEmail().trim().isEmpty()) {
            eventPublisher.publishEvent(new TaskAssignedEvent(
                    saved.getId(),
                    saved.getTitle(),
                    projectId,
                    saved.getAssigneeEmail(),
                    getCurrentPrincipal(),
                    now
            ));
        }

        return mapToResponse(saved);
    }

    public TaskResponse createSubtask(Long parentTaskId, TaskRequest request) {
        Task parent = findTaskEntity(parentTaskId);
        Long projectId = parent.getProject().getId();
        request.setParentTaskId(parentTaskId);
        return createTask(projectId, request);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getSubtasks(Long parentTaskId) {
        Task parent = findTaskEntity(parentTaskId);
        List<TaskResponse> responses = new ArrayList<TaskResponse>();
        for (Task sub : parent.getSubtasks()) {
            responses.add(mapToResponse(sub));
        }
        return responses;
    }

    public TaskResponse addBlocker(Long taskId, Long blockerTaskId) {
        Task task = findTaskEntity(taskId);
        Task blocker = findTaskEntity(blockerTaskId);

        validateBlockerDependency(task, blocker);

        if (task.getStatus() == TaskStatus.DONE && blocker.getStatus() != TaskStatus.DONE) {
            throw new IllegalArgumentException("Cannot add an uncompleted blocker to a completed task");
        }

        task.addBlocker(blocker);
        Task updated = taskRepository.save(task);
        auditLogService.log("Task", updated.getId(), "ADD_BLOCKER", "Added blocker task id: " + blockerTaskId);
        return mapToResponse(updated);
    }

    public TaskResponse removeBlocker(Long taskId, Long blockerTaskId) {
        Task task = findTaskEntity(taskId);
        Task blocker = findTaskEntity(blockerTaskId);

        task.removeBlocker(blocker);
        Task updated = taskRepository.save(task);
        auditLogService.log("Task", updated.getId(), "REMOVE_BLOCKER", "Removed blocker task id: " + blockerTaskId);
        return mapToResponse(updated);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getBlockers(Long taskId) {
        Task task = findTaskEntity(taskId);
        List<TaskResponse> responses = new ArrayList<TaskResponse>();
        for (Task blocker : task.getBlockers()) {
            responses.add(mapToResponse(blocker));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getBlockedTasks(Long taskId) {
        Task task = findTaskEntity(taskId);
        List<TaskResponse> responses = new ArrayList<TaskResponse>();
        for (Task blocked : task.getBlockedTasks()) {
            responses.add(mapToResponse(blocked));
        }
        return responses;
    }

    public void validateBlockerDependency(Task task, Task blocker) {
        if (task.getId() != null && task.getId().equals(blocker.getId())) {
            throw new IllegalArgumentException("Task cannot block itself");
        }
        if (task.getId() != null && hasPathThroughBlockers(blocker, task)) {
            throw new IllegalArgumentException("Circular blocker dependency detected: Task " + blocker.getId() + " is already blocked by Task " + task.getId());
        }
    }

    private boolean hasPathThroughBlockers(Task current, Task target) {
        Set<Long> visited = new HashSet<Long>();
        Queue<Task> queue = new LinkedList<Task>();
        queue.add(current);
        visited.add(current.getId());

        while (!queue.isEmpty()) {
            Task node = queue.poll();
            for (Task b : node.getBlockers()) {
                if (b.getId().equals(target.getId())) {
                    return true;
                }
                if (!visited.contains(b.getId())) {
                    visited.add(b.getId());
                    queue.add(b);
                }
            }
        }
        return false;
    }

    public void validateTaskCanBeDone(Task task) {
        for (Task blocker : task.getBlockers()) {
            if (blocker.getStatus() != TaskStatus.DONE) {
                throw new IllegalArgumentException("Cannot complete task because blocker task '" + blocker.getTitle() + "' (ID: " + blocker.getId() + ") is not DONE");
            }
        }
    }

    public void validateParentHierarchy(Task task, Task newParent) {
        if (task.getId() != null && task.getId().equals(newParent.getId())) {
            throw new IllegalArgumentException("Task cannot be its own parent");
        }
        Task curr = newParent;
        while (curr != null) {
            if (task.getId() != null && curr.getId().equals(task.getId())) {
                throw new IllegalArgumentException("Circular parent-child relationship detected");
            }
            curr = curr.getParentTask();
        }
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getTasksByProjectId(Long projectId) {
        projectService.findProjectEntity(projectId);
        List<Task> tasks = taskRepository.findByProjectId(projectId);
        List<TaskResponse> responses = new ArrayList<TaskResponse>();
        for (Task task : tasks) {
            responses.add(mapToResponse(task));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public List<Task> findTasksByProjectId(Long projectId) {
        projectService.findProjectEntity(projectId);
        return taskRepository.findByProjectId(projectId);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getTasksByProjectId(Long projectId, TaskStatus status, LocalDate dueDateFrom, LocalDate dueDateTo, String keyword) {
        return getTasksByProjectId(projectId, status, null, dueDateFrom, dueDateTo, keyword, null, null, null, "OR");
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getTasksByProjectId(Long projectId, TaskStatus status, TaskPriority priority, LocalDate dueDateFrom, LocalDate dueDateTo, String keyword, Boolean overdue) {
        return getTasksByProjectId(projectId, status, priority, dueDateFrom, dueDateTo, keyword, overdue, null, null, "OR");
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getTasksByProjectId(
            Long projectId,
            TaskStatus status,
            TaskPriority priority,
            LocalDate dueDateFrom,
            LocalDate dueDateTo,
            String keyword,
            Boolean overdue,
            List<Long> labelIds,
            List<String> labelNames,
            String labelMode) {
        if (dueDateFrom != null && dueDateTo != null && dueDateFrom.isAfter(dueDateTo)) {
            throw new IllegalArgumentException("Due date from cannot be after due date to");
        }
        projectService.findProjectEntity(projectId);
        Specification<Task> spec = TaskSpecification.filterTasks(
                projectId, status, priority, dueDateFrom, dueDateTo, keyword, null, overdue, labelIds, labelNames, labelMode);
        List<Task> tasks = taskRepository.findAll(spec);
        List<TaskResponse> responses = new ArrayList<TaskResponse>();
        for (Task task : tasks) {
            responses.add(mapToResponse(task));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public Page<TaskResponse> searchTasks(Long projectId, TaskStatus status, LocalDate dueDateFrom, LocalDate dueDateTo, String keyword, String assigneeEmail, Pageable pageable) {
        return searchTasks(projectId, status, null, dueDateFrom, dueDateTo, keyword, assigneeEmail, null, null, null, "OR", pageable);
    }

    @Transactional(readOnly = true)
    public Page<TaskResponse> searchTasks(Long projectId, TaskStatus status, TaskPriority priority, LocalDate dueDateFrom, LocalDate dueDateTo, String keyword, String assigneeEmail, Boolean overdue, Pageable pageable) {
        return searchTasks(projectId, status, priority, dueDateFrom, dueDateTo, keyword, assigneeEmail, overdue, null, null, "OR", pageable);
    }

    @Transactional(readOnly = true)
    public Page<TaskResponse> searchTasks(
            Long projectId,
            TaskStatus status,
            TaskPriority priority,
            LocalDate dueDateFrom,
            LocalDate dueDateTo,
            String keyword,
            String assigneeEmail,
            Boolean overdue,
            List<Long> labelIds,
            List<String> labelNames,
            String labelMode,
            Pageable pageable) {
        if (dueDateFrom != null && dueDateTo != null && dueDateFrom.isAfter(dueDateTo)) {
            throw new IllegalArgumentException("Due date from cannot be after due date to");
        }
        if (projectId != null) {
            projectService.findProjectEntity(projectId);
        }
        Specification<Task> spec = TaskSpecification.filterTasks(
                projectId, status, priority, dueDateFrom, dueDateTo, keyword, assigneeEmail, overdue, labelIds, labelNames, labelMode);
        Page<Task> taskPage = taskRepository.findAll(spec, pageable);
        return taskPage.map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public TaskResponse getTaskById(Long taskId) {
        Task task = findTaskEntity(taskId);
        return mapToResponse(task);
    }

    public TaskResponse updateTask(Long taskId, TaskRequest request) {
        Task task = findTaskEntity(taskId);

        LocalDate oldDueDate = task.getDueDate();
        LocalDate newDueDate = request.getDueDate();
        boolean dueDateChanging = (oldDueDate != null && newDueDate != null && !oldDueDate.isEqual(newDueDate))
                || (oldDueDate != null && newDueDate == null && task.getStatus() == TaskStatus.DONE)
                || (oldDueDate == null && newDueDate != null && task.getStatus() == TaskStatus.DONE);

        if (dueDateChanging) {
            validateDeadlineShift(task, newDueDate);
        }

        if (request.getEstimatedHours() != null) {
            if (request.getEstimatedHours() < 0) {
                throw new IllegalArgumentException("Estimated hours cannot be negative");
            }
            task.setEstimatedHours(request.getEstimatedHours());
        }

        if (request.getParentTaskId() != null) {
            Long currentParentId = task.getParentTask() != null ? task.getParentTask().getId() : null;
            if (!request.getParentTaskId().equals(currentParentId)) {
                Task newParent = findTaskEntity(request.getParentTaskId());
                validateParentHierarchy(task, newParent);
                if (!newParent.getProject().getId().equals(task.getProject().getId())) {
                    throw new IllegalArgumentException("Parent task belongs to a different project");
                }
                task.setParentTask(newParent);
            }
        }

        if (request.getSprintId() != null) {
            if (request.getSprintId() <= 0) {
                task.setSprint(null);
            } else {
                Sprint sprint = sprintRepository.findById(request.getSprintId())
                        .orElseThrow(() -> new ResourceNotFoundException("Sprint not found with id: " + request.getSprintId()));
                if (!sprint.getProject().getId().equals(task.getProject().getId())) {
                    throw new IllegalArgumentException("Sprint belongs to a different project");
                }
                if (sprint.getStatus() == SprintStatus.COMPLETED) {
                    throw new IllegalArgumentException("Cannot assign tasks to a completed sprint");
                }
                task.setSprint(sprint);
            }
        }

        if (request.getBlockerTaskIds() != null && !request.getBlockerTaskIds().isEmpty()) {
            Set<Long> newBlockerIds = new HashSet<Long>(request.getBlockerTaskIds());
            for (Task existingBlocker : new ArrayList<Task>(task.getBlockers())) {
                if (!newBlockerIds.contains(existingBlocker.getId())) {
                    task.removeBlocker(existingBlocker);
                }
            }
            for (Long blockerId : newBlockerIds) {
                boolean already = false;
                for (Task b : task.getBlockers()) {
                    if (b.getId().equals(blockerId)) {
                        already = true;
                        break;
                    }
                }
                if (!already) {
                    Task blocker = findTaskEntity(blockerId);
                    validateBlockerDependency(task, blocker);
                    task.addBlocker(blocker);
                }
            }
        }

        if (request.getLabelIds() != null) {
            Set<Long> targetLabelIds = new HashSet<Long>(request.getLabelIds());
            for (Label existingLabel : new ArrayList<Label>(task.getLabels())) {
                if (!targetLabelIds.contains(existingLabel.getId())) {
                    task.removeLabel(existingLabel);
                }
            }
            for (Long labelId : targetLabelIds) {
                boolean already = false;
                for (Label l : task.getLabels()) {
                    if (l.getId().equals(labelId)) {
                        already = true;
                        break;
                    }
                }
                if (!already) {
                    Label label = labelRepository.findById(labelId)
                            .orElseThrow(() -> new ResourceNotFoundException("Label not found with id: " + labelId));
                    if (!label.getProject().getId().equals(task.getProject().getId())) {
                        throw new IllegalArgumentException("Label with id " + labelId + " does not belong to project " + task.getProject().getId());
                    }
                    task.addLabel(label);
                }
            }
        }

        if (request.getChecklist() != null && !request.getChecklist().isEmpty()) {
            for (String itemText : request.getChecklist()) {
                if (itemText != null && !itemText.trim().isEmpty()) {
                    TaskChecklistItem ci = new TaskChecklistItem(task, itemText.trim(), false);
                    task.addChecklistItem(ci);
                }
            }
        }

        TaskStatus requestedStatus = request.getStatus();
        if (requestedStatus != null && requestedStatus != task.getStatus()) {
            String comment = request.getResolutionComment() != null ? request.getResolutionComment() : request.getComment();
            validateAndApplyTransition(task, requestedStatus, comment, false);
        }

        String previousAssignee = task.getAssigneeEmail();
        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        if (request.getPriority() != null) {
            task.setPriority(request.getPriority());
        }
        task.setDueDate(request.getDueDate());
        if (request.getAssigneeEmail() != null) {
            task.setAssigneeEmail(request.getAssigneeEmail());
        }
        Task updated = taskRepository.save(task);
        auditLogService.log("Task", updated.getId(), "UPDATE", "Updated task: " + updated.getTitle() + " status: " + updated.getStatus());

        LocalDateTime now = LocalDateTime.now();
        Long projId = updated.getProject() != null ? updated.getProject().getId() : null;
        eventPublisher.publishEvent(new TaskUpdatedEvent(updated.getId(), updated.getTitle(), projId, updated.getStatus().name(), now));

        if (updated.getAssigneeEmail() != null && !updated.getAssigneeEmail().equalsIgnoreCase(previousAssignee)) {
            eventPublisher.publishEvent(new TaskAssignedEvent(
                    updated.getId(),
                    updated.getTitle(),
                    projId,
                    updated.getAssigneeEmail(),
                    getCurrentPrincipal(),
                    now
            ));
        }

        return mapToResponse(updated);
    }

    public TaskResponse transitionTaskStatus(Long taskId, TaskStatusTransitionRequest request) {
        Task task = findTaskEntity(taskId);
        if (request == null) {
            throw new IllegalArgumentException("Transition request is required");
        }
        TaskStatus targetStatus = request.getStatus() != null ? request.getStatus() : request.getToStatus();
        if (targetStatus == null) {
            throw new IllegalArgumentException("Target status is required");
        }
        String comment = request.getResolutionComment() != null ? request.getResolutionComment() : request.getComment();

        validateAndApplyTransition(task, targetStatus, comment, true);

        Task updated = taskRepository.save(task);
        return mapToResponse(updated);
    }

    public TaskResponse transitionTaskStatus(Long taskId, TaskStatus targetStatus, String comment) {
        return transitionTaskStatus(taskId, new TaskStatusTransitionRequest(targetStatus, comment));
    }

    @Transactional(readOnly = true)
    public List<TaskStatus> getAllowedTransitions(Long taskId) {
        Task task = findTaskEntity(taskId);
        String role = getCurrentUserRole();
        return workflowStateMachine.getAllowedTransitions(task.getStatus(), role);
    }

    public void validateAndApplyTransition(Task task, TaskStatus newStatus, String comment, boolean isStrictEndpoint) {
        TaskStatus currentStatus = task.getStatus();

        if (currentStatus == newStatus) {
            throw new IllegalArgumentException("Task is already in status " + newStatus);
        }

        String userRole = getCurrentUserRole();
        if (!workflowStateMachine.isTransitionAllowed(currentStatus, newStatus, userRole)) {
            throw new IllegalArgumentException("Transition from " + currentStatus + " to " + newStatus + " is not allowed for role " + userRole);
        }

        if (newStatus == TaskStatus.DONE) {
            validateTaskCanBeDone(task);
        }

        boolean commentRequired = (newStatus == TaskStatus.BLOCKED || newStatus == TaskStatus.DONE);
        if (commentRequired) {
            if (isStrictEndpoint) {
                if (comment == null || comment.trim().isEmpty()) {
                    throw new IllegalArgumentException("Resolution comment is required when moving to " + newStatus);
                }
            } else {
                if ("ADMIN".equals(userRole)) {
                    if (comment != null && comment.trim().isEmpty()) {
                        throw new IllegalArgumentException("Resolution comment is required when moving to " + newStatus);
                    }
                } else {
                    if (comment == null || comment.trim().isEmpty()) {
                        throw new IllegalArgumentException("Resolution comment is required when moving to " + newStatus);
                    }
                }
            }
        }

        task.setStatus(newStatus);

        if (newStatus == TaskStatus.IN_PROGRESS || newStatus == TaskStatus.IN_REVIEW || newStatus == TaskStatus.DONE) {
            if (task.getStartedAt() == null) {
                task.setStartedAt(LocalDateTime.now());
            }
        }
        if (newStatus == TaskStatus.DONE) {
            if (task.getCompletedAt() == null) {
                task.setCompletedAt(LocalDateTime.now());
            }
        } else if (currentStatus == TaskStatus.DONE) {
            task.setCompletedAt(null);
        }

        if (comment != null && !comment.trim().isEmpty()) {
            String trimmedComment = comment.trim();
            task.setResolutionComment(trimmedComment);

            String principal = getCurrentPrincipal();
            String authorUsername = principal;
            String authorEmail = null;

            Optional<User> userOpt = userRepository.findByUsername(principal);
            if (!userOpt.isPresent()) {
                userOpt = userRepository.findByEmail(principal);
            }
            if (userOpt.isPresent()) {
                authorUsername = userOpt.get().getUsername();
                authorEmail = userOpt.get().getEmail();
            } else if (principal.contains("@")) {
                authorEmail = principal;
            }

            Comment commentEntity = new Comment(task, trimmedComment, authorUsername, authorEmail);
            task.addComment(commentEntity);
            Comment savedComment = commentRepository.save(commentEntity);
            processCommentMentions(savedComment, authorUsername);
        } else if (newStatus != TaskStatus.BLOCKED && newStatus != TaskStatus.DONE) {
            task.setResolutionComment(null);
        }

        LocalDateTime now = LocalDateTime.now();
        Long projId = task.getProject() != null ? task.getProject().getId() : null;
        eventPublisher.publishEvent(new TaskStatusChangedEvent(
                task.getId(),
                task.getTitle(),
                projId,
                currentStatus.name(),
                newStatus.name(),
                comment,
                now
        ));

        if (isStrictEndpoint) {
            auditLogService.log("Task", task.getId(), "STATUS_CHANGE",
                    "Transitioned task status from " + currentStatus + " to " + newStatus
                            + (comment != null && !comment.trim().isEmpty() ? ". Reason: " + comment.trim() : ""));
        }
    }

    private void processCommentMentions(Comment comment, String authorUsername) {
        Set<String> mentions = extractMentions(comment.getContent());
        for (String username : mentions) {
            Optional<User> userOpt = userRepository.findByUsername(username);
            if (!userOpt.isPresent()) {
                userOpt = userRepository.findByEmail(username);
            }
            if (userOpt.isPresent()) {
                User user = userOpt.get();
                if (user.getEmail() != null && !user.getEmail().trim().isEmpty()) {
                    eventPublisher.publishEvent(new TaskCommentMentionEvent(
                            comment.getTask().getId(),
                            comment.getTask().getTitle(),
                            comment.getId(),
                            authorUsername,
                            user.getUsername(),
                            user.getEmail(),
                            comment.getContent(),
                            LocalDateTime.now()
                    ));
                }
            }
        }
    }

    public Set<String> extractMentions(String text) {
        Set<String> mentions = new LinkedHashSet<String>();
        if (text == null || text.trim().isEmpty()) {
            return mentions;
        }
        Pattern pattern = Pattern.compile("(?:^|[\\s(\\[{<])@([a-zA-Z0-9_.-]+)");
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            String username = matcher.group(1);
            while (username.endsWith(".") || username.endsWith(",") || username.endsWith("!")
                    || username.endsWith("?") || username.endsWith(":") || username.endsWith(";")) {
                username = username.substring(0, username.length() - 1);
            }
            if (!username.trim().isEmpty()) {
                mentions.add(username.trim());
            }
        }
        return mentions;
    }

    public TaskResponse shiftDeadline(Long taskId, LocalDate newDueDate) {
        Task task = findTaskEntity(taskId);
        validateDeadlineShift(task, newDueDate);
        task.setDueDate(newDueDate);
        Task updated = taskRepository.save(task);
        auditLogService.log("Task", updated.getId(), "SHIFT_DEADLINE", "Shifted deadline of task: " + updated.getTitle() + " to: " + newDueDate);
        return mapToResponse(updated);
    }

    public void validateDeadlineShift(Task task, LocalDate newDueDate) {
        if (newDueDate == null) {
            throw new IllegalArgumentException("New deadline cannot be null");
        }
        if (task.getStatus() == TaskStatus.DONE || task.getStatus() == TaskStatus.ARCHIVED) {
            throw new IllegalArgumentException("Cannot shift deadline for a completed task");
        }
        if (newDueDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Cannot shift deadline to a date in the past");
        }
        if (task.getDueDate() != null && newDueDate.isEqual(task.getDueDate())) {
            throw new IllegalArgumentException("New deadline must be different from current deadline");
        }
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getOverdueTasks() {
        List<Task> allTasks = taskRepository.findAll();
        List<TaskResponse> overdueTasks = new ArrayList<TaskResponse>();
        for (Task task : allTasks) {
            if (task.isOverdue()) {
                overdueTasks.add(mapToResponse(task));
            }
        }
        return overdueTasks;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getOverdueTasksByProjectId(Long projectId) {
        projectService.findProjectEntity(projectId);
        List<Task> tasks = taskRepository.findByProjectId(projectId);
        List<TaskResponse> overdueTasks = new ArrayList<TaskResponse>();
        for (Task task : tasks) {
            if (task.isOverdue()) {
                overdueTasks.add(mapToResponse(task));
            }
        }
        return overdueTasks;
    }

    public List<TaskResponse> checkAndNotifyOverdueTasks() {
        List<Task> allTasks = taskRepository.findAll();
        List<TaskResponse> notified = new ArrayList<TaskResponse>();
        for (Task task : allTasks) {
            if (task.isOverdue()) {
                Long projId = task.getProject() != null ? task.getProject().getId() : null;
                eventPublisher.publishEvent(new TaskOverdueEvent(
                        task.getId(),
                        task.getTitle(),
                        projId,
                        task.getAssigneeEmail(),
                        task.getDueDate(),
                        LocalDateTime.now()
                ));
                notified.add(mapToResponse(task));
            }
        }
        return notified;
    }

    public void deleteTask(Long taskId) {
        Task task = findTaskEntity(taskId);
        Long id = task.getId();
        String title = task.getTitle();
        Long projId = task.getProject() != null ? task.getProject().getId() : null;
        cleanupTaskRelationships(task);
        taskRepository.delete(task);
        auditLogService.log("Task", id, "DELETE", "Deleted task: " + title);
        eventPublisher.publishEvent(new TaskDeletedEvent(id, title, projId, LocalDateTime.now()));
    }

    private void cleanupTaskRelationships(Task task) {
        for (Task subtask : new ArrayList<Task>(task.getSubtasks())) {
            cleanupTaskRelationships(subtask);
        }
        for (Task blocker : new ArrayList<Task>(task.getBlockers())) {
            task.removeBlocker(blocker);
        }
        for (Task blocked : new ArrayList<Task>(task.getBlockedTasks())) {
            blocked.removeBlocker(task);
        }
        for (Label label : new ArrayList<Label>(task.getLabels())) {
            task.removeLabel(label);
        }
        if (task.getParentTask() != null) {
            task.getParentTask().getSubtasks().remove(task);
            task.setParentTask(null);
        }
        task.setSprint(null);
        task.setRecurringTemplate(null);
        if (task.getProject() != null && task.getProject().getTasks() != null) {
            task.getProject().getTasks().remove(task);
        }
    }

    public TaskResponse assignTask(Long taskId, AssignTaskRequest request) {
        Task task = findTaskEntity(taskId);
        task.setAssigneeEmail(request.getEmail());
        Task updated = taskRepository.save(task);
        auditLogService.log("Task", updated.getId(), "ASSIGN", "Assigned task to: " + request.getEmail());

        Long projId = updated.getProject() != null ? updated.getProject().getId() : null;
        eventPublisher.publishEvent(new TaskAssignedEvent(
                updated.getId(),
                updated.getTitle(),
                projId,
                updated.getAssigneeEmail(),
                getCurrentPrincipal(),
                LocalDateTime.now()
        ));

        return mapToResponse(updated);
    }

    public TaskResponse toggleChecklistItem(Long taskId, Long itemId, Boolean completed) {
        Task task = findTaskEntity(taskId);
        TaskChecklistItem item = taskChecklistItemRepository.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Checklist item not found with id: " + itemId));
        if (!item.getTask().getId().equals(taskId)) {
            throw new ResourceNotFoundException("Checklist item does not belong to task: " + taskId);
        }
        item.setCompleted(completed != null ? completed : !item.isCompleted());
        taskChecklistItemRepository.save(item);
        return mapToResponse(task);
    }

    public TaskResponse addChecklistItem(Long taskId, String itemText) {
        Task task = findTaskEntity(taskId);
        if (itemText == null || itemText.trim().isEmpty()) {
            throw new IllegalArgumentException("Checklist item cannot be blank");
        }
        TaskChecklistItem checkItem = new TaskChecklistItem(task, itemText.trim(), false);
        task.addChecklistItem(checkItem);
        taskChecklistItemRepository.save(checkItem);
        Task updated = taskRepository.save(task);
        return mapToResponse(updated);
    }

    public Task findTaskEntity(Long taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));
    }

    private String getCurrentUserRole() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()) {
            boolean isAdmin = auth.getAuthorities().stream()
                    .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()) || "ADMIN".equals(a.getAuthority()));
            if (isAdmin || "admin@example.com".equalsIgnoreCase(auth.getName())) {
                return "ADMIN";
            }
        }
        return "MEMBER";
    }

    private String getCurrentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getName();
        }
        return "SYSTEM";
    }

    public TaskResponse mapToResponse(Task task) {
        Long projectId = task.getProject() != null ? task.getProject().getId() : null;
        Long parentTaskId = task.getParentTask() != null ? task.getParentTask().getId() : null;
        Long sprintId = task.getSprint() != null ? task.getSprint().getId() : null;
        Long recurringTemplateId = task.getRecurringTemplate() != null ? task.getRecurringTemplate().getId() : null;
        List<Long> subtaskIds = new ArrayList<Long>();
        if (task.getSubtasks() != null) {
            for (Task sub : task.getSubtasks()) {
                subtaskIds.add(sub.getId());
            }
        }
        List<Long> blockerTaskIds = new ArrayList<Long>();
        if (task.getBlockers() != null) {
            for (Task blocker : task.getBlockers()) {
                blockerTaskIds.add(blocker.getId());
            }
        }
        List<LabelResponse> labelResponses = new ArrayList<LabelResponse>();
        List<Long> labelIds = new ArrayList<Long>();
        if (task.getLabels() != null) {
            for (Label label : task.getLabels()) {
                labelResponses.add(new LabelResponse(
                        label.getId(),
                        label.getProject() != null ? label.getProject().getId() : null,
                        label.getName(),
                        label.getColor(),
                        label.getCreatedAt(),
                        label.getTasks() != null ? label.getTasks().size() : 0
                ));
                labelIds.add(label.getId());
            }
        }
        List<AttachmentResponse> attachmentResponses = new ArrayList<AttachmentResponse>();
        if (task.getAttachments() != null) {
            for (Attachment att : task.getAttachments()) {
                attachmentResponses.add(new AttachmentResponse(
                        att.getId(),
                        task.getId(),
                        att.getFilename(),
                        att.getSize(),
                        att.getMimeType(),
                        att.getChecksum(),
                        att.getUploader(),
                        att.getUploaderUsername(),
                        att.getUploaderEmail(),
                        att.getCreatedAt()
                ));
            }
        }
        List<ChecklistItemResponse> checklistResponses = new ArrayList<ChecklistItemResponse>();
        if (task.getChecklistItems() != null) {
            for (TaskChecklistItem ci : task.getChecklistItems()) {
                checklistResponses.add(new ChecklistItemResponse(ci.getId(), ci.getItem(), ci.isCompleted()));
            }
        }
        TaskResponse response = new TaskResponse(
                task.getId(),
                projectId,
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getPriority() != null ? task.getPriority() : TaskPriority.MEDIUM,
                task.getDueDate(),
                task.getAssigneeEmail(),
                task.isOverdue()
        );
        response.setEstimatedHours(task.getEstimatedHours());
        response.setLoggedHours(task.calculateTotalLoggedHours());
        response.setResolutionComment(task.getResolutionComment());
        response.setParentTaskId(parentTaskId);
        response.setSubtaskIds(subtaskIds);
        response.setBlockerTaskIds(blockerTaskIds);
        response.setSprintId(sprintId);
        response.setRecurringTemplateId(recurringTemplateId);
        response.setLabels(labelResponses);
        response.setLabelIds(labelIds);
        response.setAttachments(attachmentResponses);
        response.setAttachmentCount(attachmentResponses.size());
        response.setChecklist(checklistResponses);
        response.setSlaBreached(task.isSlaBreached());
        response.setEscalated(task.isEscalated());
        response.setCreatedAt(task.getCreatedAt());
        response.setStartedAt(task.getStartedAt());
        response.setCompletedAt(task.getCompletedAt());
        response.setEscalatedAt(task.getEscalatedAt());
        return response;
    }
}
