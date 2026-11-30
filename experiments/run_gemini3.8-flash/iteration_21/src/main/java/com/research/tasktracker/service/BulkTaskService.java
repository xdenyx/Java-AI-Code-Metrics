package com.research.tasktracker.service;

import com.research.tasktracker.dto.BulkItemResult;
import com.research.tasktracker.dto.BulkLabelRequest;
import com.research.tasktracker.dto.BulkOperationMode;
import com.research.tasktracker.dto.BulkOperationResponse;
import com.research.tasktracker.dto.BulkReassignRequest;
import com.research.tasktracker.dto.BulkStatusUpdateRequest;
import com.research.tasktracker.dto.BulkTaskRequest;
import com.research.tasktracker.event.TaskAssignedEvent;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
@Transactional
public class BulkTaskService {

    private final TaskRepository taskRepository;
    private final TaskService taskService;
    private final ProjectService projectService;
    private final LabelRepository labelRepository;
    private final AuditLogService auditLogService;
    private final ApplicationEventPublisher eventPublisher;
    private final WorkflowStateMachine workflowStateMachine;

    public BulkTaskService(TaskRepository taskRepository,
                           TaskService taskService,
                           ProjectService projectService,
                           LabelRepository labelRepository,
                           AuditLogService auditLogService,
                           ApplicationEventPublisher eventPublisher,
                           WorkflowStateMachine workflowStateMachine) {
        this.taskRepository = taskRepository;
        this.taskService = taskService;
        this.projectService = projectService;
        this.labelRepository = labelRepository;
        this.auditLogService = auditLogService;
        this.eventPublisher = eventPublisher;
        this.workflowStateMachine = workflowStateMachine;
    }

    public BulkOperationResponse bulkUpdateStatus(Long projectId, BulkStatusUpdateRequest request, BulkOperationMode overrideMode) {
        if (request == null) {
            throw new IllegalArgumentException("Request cannot be null");
        }
        if (request.getTaskIds() == null || request.getTaskIds().isEmpty()) {
            throw new IllegalArgumentException("Task IDs list cannot be empty");
        }
        if (request.getStatus() == null) {
            throw new IllegalArgumentException("Target status is required");
        }

        if (projectId != null) {
            projectService.findProjectEntity(projectId);
        }

        BulkOperationMode mode = overrideMode != null ? overrideMode
                : (request.getMode() != null ? request.getMode() : BulkOperationMode.BEST_EFFORT);

        String userRole = getCurrentUserRole();
        TaskStatus targetStatus = request.getStatus();
        String comment = request.getComment();

        if (mode == BulkOperationMode.TRANSACTIONAL) {
            return executeTransactionalStatusUpdate(projectId, request.getTaskIds(), targetStatus, comment, userRole);
        } else {
            return executeBestEffortStatusUpdate(projectId, request.getTaskIds(), targetStatus, comment, userRole);
        }
    }

    private BulkOperationResponse executeTransactionalStatusUpdate(
            Long projectId, List<Long> taskIds, TaskStatus targetStatus, String comment, String userRole) {
        Map<Long, Task> validTasks = new LinkedHashMap<Long, Task>();
        Map<Long, BulkItemResult> failureMap = new LinkedHashMap<Long, BulkItemResult>();
        Long firstFailingTaskId = null;

        Set<Long> tasksBecomingDone = new HashSet<Long>();
        if (targetStatus == TaskStatus.DONE) {
            tasksBecomingDone.addAll(taskIds);
        }

        for (Long taskId : taskIds) {
            Optional<Task> taskOpt = taskRepository.findById(taskId);
            if (!taskOpt.isPresent()) {
                BulkItemResult failure = BulkItemResult.failure(taskId, 404, "Task not found with id: " + taskId);
                failureMap.put(taskId, failure);
                if (firstFailingTaskId == null) firstFailingTaskId = taskId;
                continue;
            }

            Task task = taskOpt.get();
            if (projectId != null && !task.getProject().getId().equals(projectId)) {
                BulkItemResult failure = BulkItemResult.failure(taskId, 400, "Task with id " + taskId + " does not belong to project " + projectId);
                failureMap.put(taskId, failure);
                if (firstFailingTaskId == null) firstFailingTaskId = taskId;
                continue;
            }

            TaskStatus currentStatus = task.getStatus();
            if (currentStatus == targetStatus) {
                BulkItemResult failure = BulkItemResult.failure(taskId, 400, "Task is already in status " + targetStatus);
                failureMap.put(taskId, failure);
                if (firstFailingTaskId == null) firstFailingTaskId = taskId;
                continue;
            }

            if (!workflowStateMachine.isTransitionAllowed(currentStatus, targetStatus, userRole)) {
                BulkItemResult failure = BulkItemResult.failure(taskId, 400, "Transition from " + currentStatus + " to " + targetStatus + " is not allowed for role " + userRole);
                failureMap.put(taskId, failure);
                if (firstFailingTaskId == null) firstFailingTaskId = taskId;
                continue;
            }

            if (targetStatus == TaskStatus.DONE) {
                boolean blockerFailed = false;
                for (Task blocker : task.getBlockers()) {
                    if (blocker.getStatus() != TaskStatus.DONE && !tasksBecomingDone.contains(blocker.getId())) {
                        BulkItemResult failure = BulkItemResult.failure(taskId, 400, "Cannot complete task because blocker task '" + blocker.getTitle() + "' (ID: " + blocker.getId() + ") is not DONE");
                        failureMap.put(taskId, failure);
                        if (firstFailingTaskId == null) firstFailingTaskId = taskId;
                        blockerFailed = true;
                        break;
                    }
                }
                if (blockerFailed) {
                    continue;
                }
            }

            boolean commentRequired = (targetStatus == TaskStatus.BLOCKED || targetStatus == TaskStatus.DONE);
            if (commentRequired && (comment == null || comment.trim().isEmpty())) {
                BulkItemResult failure = BulkItemResult.failure(taskId, 400, "Resolution comment is required when moving to " + targetStatus);
                failureMap.put(taskId, failure);
                if (firstFailingTaskId == null) firstFailingTaskId = taskId;
                continue;
            }

            validTasks.put(taskId, task);
        }

        if (!failureMap.isEmpty()) {
            List<BulkItemResult> results = new ArrayList<BulkItemResult>();
            for (Long taskId : taskIds) {
                if (failureMap.containsKey(taskId)) {
                    results.add(failureMap.get(taskId));
                } else {
                    results.add(BulkItemResult.rolledBack(taskId, "Transaction rolled back due to failure in task " + firstFailingTaskId));
                }
            }
            return new BulkOperationResponse(taskIds.size(), 0, taskIds.size(), BulkOperationMode.TRANSACTIONAL, results);
        }

        List<BulkItemResult> results = new ArrayList<BulkItemResult>();
        for (Long taskId : taskIds) {
            Task task = validTasks.get(taskId);
            taskService.validateAndApplyTransition(task, targetStatus, comment, true);
            Task saved = taskRepository.save(task);
            auditLogService.log("Task", saved.getId(), "BULK_STATUS", "Bulk updated task status to " + saved.getStatus());
            results.add(BulkItemResult.success(taskId, taskService.mapToResponse(saved)));
        }
        return new BulkOperationResponse(taskIds.size(), taskIds.size(), 0, BulkOperationMode.TRANSACTIONAL, results);
    }

    private BulkOperationResponse executeBestEffortStatusUpdate(
            Long projectId, List<Long> taskIds, TaskStatus targetStatus, String comment, String userRole) {
        List<BulkItemResult> results = new ArrayList<BulkItemResult>();
        int successCount = 0;
        int failureCount = 0;

        for (Long taskId : taskIds) {
            Optional<Task> taskOpt = taskRepository.findById(taskId);
            if (!taskOpt.isPresent()) {
                results.add(BulkItemResult.failure(taskId, 404, "Task not found with id: " + taskId));
                failureCount++;
                continue;
            }

            Task task = taskOpt.get();
            if (projectId != null && !task.getProject().getId().equals(projectId)) {
                results.add(BulkItemResult.failure(taskId, 400, "Task with id " + taskId + " does not belong to project " + projectId));
                failureCount++;
                continue;
            }

            try {
                taskService.validateAndApplyTransition(task, targetStatus, comment, true);
                Task saved = taskRepository.save(task);
                auditLogService.log("Task", saved.getId(), "BULK_STATUS", "Bulk updated task status to " + saved.getStatus());
                results.add(BulkItemResult.success(taskId, taskService.mapToResponse(saved)));
                successCount++;
            } catch (IllegalArgumentException ex) {
                results.add(BulkItemResult.failure(taskId, 400, ex.getMessage()));
                failureCount++;
            } catch (Exception ex) {
                results.add(BulkItemResult.failure(taskId, 500, ex.getMessage()));
                failureCount++;
            }
        }

        return new BulkOperationResponse(taskIds.size(), successCount, failureCount, BulkOperationMode.BEST_EFFORT, results);
    }

    public BulkOperationResponse bulkReassign(Long projectId, BulkReassignRequest request, BulkOperationMode overrideMode) {
        if (request == null) {
            throw new IllegalArgumentException("Request cannot be null");
        }
        if (request.getTaskIds() == null || request.getTaskIds().isEmpty()) {
            throw new IllegalArgumentException("Task IDs list cannot be empty");
        }

        if (projectId != null) {
            projectService.findProjectEntity(projectId);
        }

        BulkOperationMode mode = overrideMode != null ? overrideMode
                : (request.getMode() != null ? request.getMode() : BulkOperationMode.BEST_EFFORT);

        String effectiveEmail = request.getAssigneeEmail() != null ? request.getAssigneeEmail().trim() : null;
        if (effectiveEmail != null && effectiveEmail.isEmpty()) {
            effectiveEmail = null;
        }

        if (mode == BulkOperationMode.TRANSACTIONAL) {
            return executeTransactionalReassign(projectId, request.getTaskIds(), effectiveEmail);
        } else {
            return executeBestEffortReassign(projectId, request.getTaskIds(), effectiveEmail);
        }
    }

    private BulkOperationResponse executeTransactionalReassign(Long projectId, List<Long> taskIds, String assigneeEmail) {
        Map<Long, Task> validTasks = new LinkedHashMap<Long, Task>();
        Map<Long, BulkItemResult> failureMap = new LinkedHashMap<Long, BulkItemResult>();
        Long firstFailingTaskId = null;

        boolean validEmailFormat = isValidEmail(assigneeEmail);

        for (Long taskId : taskIds) {
            Optional<Task> taskOpt = taskRepository.findById(taskId);
            if (!taskOpt.isPresent()) {
                BulkItemResult failure = BulkItemResult.failure(taskId, 404, "Task not found with id: " + taskId);
                failureMap.put(taskId, failure);
                if (firstFailingTaskId == null) firstFailingTaskId = taskId;
                continue;
            }

            Task task = taskOpt.get();
            if (projectId != null && !task.getProject().getId().equals(projectId)) {
                BulkItemResult failure = BulkItemResult.failure(taskId, 400, "Task with id " + taskId + " does not belong to project " + projectId);
                failureMap.put(taskId, failure);
                if (firstFailingTaskId == null) firstFailingTaskId = taskId;
                continue;
            }

            if (!validEmailFormat) {
                BulkItemResult failure = BulkItemResult.failure(taskId, 400, "Invalid assignee email format: " + assigneeEmail);
                failureMap.put(taskId, failure);
                if (firstFailingTaskId == null) firstFailingTaskId = taskId;
                continue;
            }

            validTasks.put(taskId, task);
        }

        if (!failureMap.isEmpty()) {
            List<BulkItemResult> results = new ArrayList<BulkItemResult>();
            for (Long taskId : taskIds) {
                if (failureMap.containsKey(taskId)) {
                    results.add(failureMap.get(taskId));
                } else {
                    results.add(BulkItemResult.rolledBack(taskId, "Transaction rolled back due to failure in task " + firstFailingTaskId));
                }
            }
            return new BulkOperationResponse(taskIds.size(), 0, taskIds.size(), BulkOperationMode.TRANSACTIONAL, results);
        }

        List<BulkItemResult> results = new ArrayList<BulkItemResult>();
        for (Long taskId : taskIds) {
            Task task = validTasks.get(taskId);
            task.setAssigneeEmail(assigneeEmail);
            Task saved = taskRepository.save(task);
            auditLogService.log("Task", saved.getId(), "BULK_ASSIGN", "Bulk reassigned task to: " + assigneeEmail);

            if (assigneeEmail != null) {
                Long projId = saved.getProject() != null ? saved.getProject().getId() : null;
                eventPublisher.publishEvent(new TaskAssignedEvent(
                        saved.getId(),
                        saved.getTitle(),
                        projId,
                        saved.getAssigneeEmail(),
                        getCurrentPrincipal(),
                        LocalDateTime.now()
                ));
            }
            results.add(BulkItemResult.success(taskId, taskService.mapToResponse(saved)));
        }
        return new BulkOperationResponse(taskIds.size(), taskIds.size(), 0, BulkOperationMode.TRANSACTIONAL, results);
    }

    private BulkOperationResponse executeBestEffortReassign(Long projectId, List<Long> taskIds, String assigneeEmail) {
        List<BulkItemResult> results = new ArrayList<BulkItemResult>();
        int successCount = 0;
        int failureCount = 0;
        boolean validEmailFormat = isValidEmail(assigneeEmail);

        for (Long taskId : taskIds) {
            Optional<Task> taskOpt = taskRepository.findById(taskId);
            if (!taskOpt.isPresent()) {
                results.add(BulkItemResult.failure(taskId, 404, "Task not found with id: " + taskId));
                failureCount++;
                continue;
            }

            Task task = taskOpt.get();
            if (projectId != null && !task.getProject().getId().equals(projectId)) {
                results.add(BulkItemResult.failure(taskId, 400, "Task with id " + taskId + " does not belong to project " + projectId));
                failureCount++;
                continue;
            }

            if (!validEmailFormat) {
                results.add(BulkItemResult.failure(taskId, 400, "Invalid assignee email format: " + assigneeEmail));
                failureCount++;
                continue;
            }

            task.setAssigneeEmail(assigneeEmail);
            Task saved = taskRepository.save(task);
            auditLogService.log("Task", saved.getId(), "BULK_ASSIGN", "Bulk reassigned task to: " + assigneeEmail);

            if (assigneeEmail != null) {
                Long projId = saved.getProject() != null ? saved.getProject().getId() : null;
                eventPublisher.publishEvent(new TaskAssignedEvent(
                        saved.getId(),
                        saved.getTitle(),
                        projId,
                        saved.getAssigneeEmail(),
                        getCurrentPrincipal(),
                        LocalDateTime.now()
                ));
            }
            results.add(BulkItemResult.success(taskId, taskService.mapToResponse(saved)));
            successCount++;
        }

        return new BulkOperationResponse(taskIds.size(), successCount, failureCount, BulkOperationMode.BEST_EFFORT, results);
    }

    public BulkOperationResponse bulkLabels(Long projectId, BulkLabelRequest request, BulkOperationMode overrideMode) {
        if (request == null) {
            throw new IllegalArgumentException("Request cannot be null");
        }
        if (request.getTaskIds() == null || request.getTaskIds().isEmpty()) {
            throw new IllegalArgumentException("Task IDs list cannot be empty");
        }

        boolean hasLabelIds = request.getLabelIds() != null && !request.getLabelIds().isEmpty();
        boolean hasLabelNames = request.getLabelNames() != null && !request.getLabelNames().isEmpty();
        if (!hasLabelIds && !hasLabelNames) {
            throw new IllegalArgumentException("At least one label ID or label name must be provided");
        }

        if (projectId != null) {
            projectService.findProjectEntity(projectId);
        }

        BulkOperationMode mode = overrideMode != null ? overrideMode
                : (request.getMode() != null ? request.getMode() : BulkOperationMode.BEST_EFFORT);

        String action = request.getAction() != null ? request.getAction().trim().toUpperCase() : "ADD";

        if (mode == BulkOperationMode.TRANSACTIONAL) {
            return executeTransactionalLabels(projectId, request.getTaskIds(), request.getLabelIds(), request.getLabelNames(), action);
        } else {
            return executeBestEffortLabels(projectId, request.getTaskIds(), request.getLabelIds(), request.getLabelNames(), action);
        }
    }

    private BulkOperationResponse executeTransactionalLabels(
            Long projectId, List<Long> taskIds, List<Long> labelIds, List<String> labelNames, String action) {
        Map<Long, Task> validTasks = new LinkedHashMap<Long, Task>();
        Map<Long, List<Label>> taskLabelsMap = new LinkedHashMap<Long, List<Label>>();
        Map<Long, BulkItemResult> failureMap = new LinkedHashMap<Long, BulkItemResult>();
        Long firstFailingTaskId = null;

        for (Long taskId : taskIds) {
            Optional<Task> taskOpt = taskRepository.findById(taskId);
            if (!taskOpt.isPresent()) {
                BulkItemResult failure = BulkItemResult.failure(taskId, 404, "Task not found with id: " + taskId);
                failureMap.put(taskId, failure);
                if (firstFailingTaskId == null) firstFailingTaskId = taskId;
                continue;
            }

            Task task = taskOpt.get();
            if (projectId != null && !task.getProject().getId().equals(projectId)) {
                BulkItemResult failure = BulkItemResult.failure(taskId, 400, "Task with id " + taskId + " does not belong to project " + projectId);
                failureMap.put(taskId, failure);
                if (firstFailingTaskId == null) firstFailingTaskId = taskId;
                continue;
            }

            Long taskProjectId = task.getProject().getId();
            List<Label> resolvedLabels = new ArrayList<Label>();
            boolean labelError = false;

            if (labelIds != null) {
                for (Long lid : labelIds) {
                    Optional<Label> lOpt = labelRepository.findById(lid);
                    if (!lOpt.isPresent()) {
                        BulkItemResult failure = BulkItemResult.failure(taskId, 404, "Label not found with id: " + lid);
                        failureMap.put(taskId, failure);
                        if (firstFailingTaskId == null) firstFailingTaskId = taskId;
                        labelError = true;
                        break;
                    }
                    Label l = lOpt.get();
                    if (!l.getProject().getId().equals(taskProjectId)) {
                        BulkItemResult failure = BulkItemResult.failure(taskId, 400, "Label with id " + lid + " belongs to a different project");
                        failureMap.put(taskId, failure);
                        if (firstFailingTaskId == null) firstFailingTaskId = taskId;
                        labelError = true;
                        break;
                    }
                    resolvedLabels.add(l);
                }
            }

            if (!labelError && labelNames != null) {
                for (String lname : labelNames) {
                    if (lname != null && !lname.trim().isEmpty()) {
                        Optional<Label> lOpt = labelRepository.findByProjectIdAndNameIgnoreCase(taskProjectId, lname.trim());
                        if (!lOpt.isPresent()) {
                            BulkItemResult failure = BulkItemResult.failure(taskId, 404, "Label not found with name: " + lname.trim());
                            failureMap.put(taskId, failure);
                            if (firstFailingTaskId == null) firstFailingTaskId = taskId;
                            labelError = true;
                            break;
                        }
                        resolvedLabels.add(lOpt.get());
                    }
                }
            }

            if (labelError) {
                continue;
            }

            validTasks.put(taskId, task);
            taskLabelsMap.put(taskId, resolvedLabels);
        }

        if (!failureMap.isEmpty()) {
            List<BulkItemResult> results = new ArrayList<BulkItemResult>();
            for (Long taskId : taskIds) {
                if (failureMap.containsKey(taskId)) {
                    results.add(failureMap.get(taskId));
                } else {
                    results.add(BulkItemResult.rolledBack(taskId, "Transaction rolled back due to failure in task " + firstFailingTaskId));
                }
            }
            return new BulkOperationResponse(taskIds.size(), 0, taskIds.size(), BulkOperationMode.TRANSACTIONAL, results);
        }

        List<BulkItemResult> results = new ArrayList<BulkItemResult>();
        for (Long taskId : taskIds) {
            Task task = validTasks.get(taskId);
            List<Label> labelsToApply = taskLabelsMap.get(taskId);
            applyLabelsToTask(task, labelsToApply, action);
            Task saved = taskRepository.save(task);
            auditLogService.log("Task", saved.getId(), "BULK_LABEL", "Bulk updated labels (action: " + action + ")");
            results.add(BulkItemResult.success(taskId, taskService.mapToResponse(saved)));
        }
        return new BulkOperationResponse(taskIds.size(), taskIds.size(), 0, BulkOperationMode.TRANSACTIONAL, results);
    }

    private BulkOperationResponse executeBestEffortLabels(
            Long projectId, List<Long> taskIds, List<Long> labelIds, List<String> labelNames, String action) {
        List<BulkItemResult> results = new ArrayList<BulkItemResult>();
        int successCount = 0;
        int failureCount = 0;

        for (Long taskId : taskIds) {
            Optional<Task> taskOpt = taskRepository.findById(taskId);
            if (!taskOpt.isPresent()) {
                results.add(BulkItemResult.failure(taskId, 404, "Task not found with id: " + taskId));
                failureCount++;
                continue;
            }

            Task task = taskOpt.get();
            if (projectId != null && !task.getProject().getId().equals(projectId)) {
                results.add(BulkItemResult.failure(taskId, 400, "Task with id " + taskId + " does not belong to project " + projectId));
                failureCount++;
                continue;
            }

            Long taskProjectId = task.getProject().getId();
            List<Label> resolvedLabels = new ArrayList<Label>();
            boolean hasError = false;

            if (labelIds != null) {
                for (Long lid : labelIds) {
                    Optional<Label> lOpt = labelRepository.findById(lid);
                    if (!lOpt.isPresent()) {
                        results.add(BulkItemResult.failure(taskId, 404, "Label not found with id: " + lid));
                        failureCount++;
                        hasError = true;
                        break;
                    }
                    Label l = lOpt.get();
                    if (!l.getProject().getId().equals(taskProjectId)) {
                        results.add(BulkItemResult.failure(taskId, 400, "Label with id " + lid + " belongs to a different project"));
                        failureCount++;
                        hasError = true;
                        break;
                    }
                    resolvedLabels.add(l);
                }
            }

            if (!hasError && labelNames != null) {
                for (String lname : labelNames) {
                    if (lname != null && !lname.trim().isEmpty()) {
                        Optional<Label> lOpt = labelRepository.findByProjectIdAndNameIgnoreCase(taskProjectId, lname.trim());
                        if (!lOpt.isPresent()) {
                            results.add(BulkItemResult.failure(taskId, 404, "Label not found with name: " + lname.trim()));
                            failureCount++;
                            hasError = true;
                            break;
                        }
                        resolvedLabels.add(lOpt.get());
                    }
                }
            }

            if (hasError) {
                continue;
            }

            applyLabelsToTask(task, resolvedLabels, action);
            Task saved = taskRepository.save(task);
            auditLogService.log("Task", saved.getId(), "BULK_LABEL", "Bulk updated labels (action: " + action + ")");
            results.add(BulkItemResult.success(taskId, taskService.mapToResponse(saved)));
            successCount++;
        }

        return new BulkOperationResponse(taskIds.size(), successCount, failureCount, BulkOperationMode.BEST_EFFORT, results);
    }

    private void applyLabelsToTask(Task task, List<Label> labels, String action) {
        if ("REMOVE".equalsIgnoreCase(action)) {
            for (Label l : labels) {
                task.removeLabel(l);
            }
        } else if ("REPLACE".equalsIgnoreCase(action) || "SET".equalsIgnoreCase(action)) {
            for (Label existing : new ArrayList<Label>(task.getLabels())) {
                task.removeLabel(existing);
            }
            for (Label l : labels) {
                task.addLabel(l);
            }
        } else {
            for (Label l : labels) {
                task.addLabel(l);
            }
        }
    }

    public BulkOperationResponse bulkGeneralOperation(Long projectId, BulkTaskRequest request, BulkOperationMode overrideMode) {
        if (request == null) {
            throw new IllegalArgumentException("Request cannot be null");
        }
        if (request.getTaskIds() == null || request.getTaskIds().isEmpty()) {
            throw new IllegalArgumentException("Task IDs list cannot be empty");
        }

        boolean hasStatus = request.getStatus() != null;
        boolean hasAssignee = request.getAssigneeEmail() != null;
        boolean hasLabels = (request.getLabelIds() != null && !request.getLabelIds().isEmpty())
                || (request.getLabelNames() != null && !request.getLabelNames().isEmpty());

        if (!hasStatus && !hasAssignee && !hasLabels) {
            throw new IllegalArgumentException("At least one bulk action (status, assigneeEmail, or labels) must be specified");
        }

        BulkOperationMode mode = overrideMode != null ? overrideMode
                : (request.getMode() != null ? request.getMode() : BulkOperationMode.BEST_EFFORT);

        if (hasStatus) {
            BulkStatusUpdateRequest statusReq = new BulkStatusUpdateRequest(request.getTaskIds(), request.getStatus(), request.getComment(), mode);
            return bulkUpdateStatus(projectId, statusReq, mode);
        } else if (hasAssignee) {
            BulkReassignRequest reassignReq = new BulkReassignRequest(request.getTaskIds(), request.getAssigneeEmail(), mode);
            return bulkReassign(projectId, reassignReq, mode);
        } else {
            BulkLabelRequest labelReq = new BulkLabelRequest(request.getTaskIds(), request.getLabelIds(), request.getLabelAction(), mode);
            labelReq.setLabelNames(request.getLabelNames());
            return bulkLabels(projectId, labelReq, mode);
        }
    }

    private boolean isValidEmail(String email) {
        if (email == null) {
            return true;
        }
        String trimmed = email.trim();
        if (trimmed.isEmpty()) {
            return true;
        }
        return trimmed.contains("@") && trimmed.indexOf('@') > 0
                && trimmed.lastIndexOf('.') > trimmed.indexOf('@') + 1 && !trimmed.contains(" ");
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
}
