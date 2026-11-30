package com.research.tasktracker.service;

import com.research.tasktracker.dto.BulkAssignRequest;
import com.research.tasktracker.dto.BulkItemResult;
import com.research.tasktracker.dto.BulkLabelRequest;
import com.research.tasktracker.dto.BulkMode;
import com.research.tasktracker.dto.BulkResponse;
import com.research.tasktracker.dto.BulkStatusRequest;
import com.research.tasktracker.dto.TransitionRequest;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskLabelRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Bulk operations over the tasks of a project. In BEST_EFFORT mode every item is applied
 * independently; in TRANSACTIONAL mode either all items are applied or none.
 */
@Service
public class BulkService {

    public static final int MAX_ITEMS = 100;

    private interface Check {
        void run(Task task);
    }

    private interface Apply {
        void run(Long taskId);
    }

    private final TaskRepository tasks;
    private final ProjectRepository projects;
    private final WorkflowService workflowService;
    private final TaskService taskService;
    private final LabelService labelService;
    private final LabelRepository labels;
    private final TaskLabelRepository taskLabels;
    private final AuditService auditService;
    private final TransactionTemplate transactionTemplate;

    public BulkService(TaskRepository tasks, ProjectRepository projects, WorkflowService workflowService,
                       TaskService taskService, LabelService labelService, LabelRepository labels,
                       TaskLabelRepository taskLabels, AuditService auditService,
                       PlatformTransactionManager transactionManager) {
        this.tasks = tasks;
        this.projects = projects;
        this.workflowService = workflowService;
        this.taskService = taskService;
        this.labelService = labelService;
        this.labels = labels;
        this.taskLabels = taskLabels;
        this.auditService = auditService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public BulkResponse bulkStatus(final Long projectId, BulkStatusRequest request) {
        requireProject(projectId);
        List<Long> ids = normalize(request == null ? null : request.getTaskIds());
        if (request.getStatus() == null) {
            throw new InvalidRequestException("status is required");
        }
        final TransitionRequest tr = new TransitionRequest();
        tr.setStatus(request.getStatus());
        tr.setComment(request.getComment());
        Check check = new Check() {
            public void run(Task task) {
                workflowService.validate(task, tr);
            }
        };
        Apply apply = new Apply() {
            public void run(Long taskId) {
                workflowService.transition(taskId, tr);
            }
        };
        return execute(projectId, "STATUS", request.getMode(), ids, check, apply,
                "status=" + request.getStatus());
    }

    public BulkResponse bulkAssign(final Long projectId, BulkAssignRequest request) {
        requireProject(projectId);
        List<Long> ids = normalize(request == null ? null : request.getTaskIds());
        final String email = request.getEmail() == null ? "" : request.getEmail().trim();
        if (email.isEmpty() || !email.matches("^[^@\\s]+@[^@\\s]+$")) {
            throw new InvalidRequestException("A valid email is required");
        }
        Check check = new Check() {
            public void run(Task task) {
                // no additional rules: task membership is verified for every operation
            }
        };
        Apply apply = new Apply() {
            public void run(Long taskId) {
                taskService.assign(taskId, email);
            }
        };
        return execute(projectId, "ASSIGN", request.getMode(), ids, check, apply, "assignee=" + email);
    }

    public BulkResponse bulkLabel(final Long projectId, BulkLabelRequest request) {
        requireProject(projectId);
        List<Long> ids = normalize(request == null ? null : request.getTaskIds());
        final Long labelId = request.getLabelId();
        if (labelId == null) {
            throw new InvalidRequestException("labelId is required");
        }
        Label label = labels.findById(labelId)
                .orElseThrow(() -> new ResourceNotFoundException("Label not found with id " + labelId));
        if (!projectId.equals(label.getProjectId())) {
            throw new ResourceNotFoundException("Label not found with id " + labelId);
        }
        Check check = new Check() {
            public void run(Task task) {
                if (taskLabels.existsByTaskIdAndLabelId(task.getId(), labelId)) {
                    throw new DuplicateResourceException("Task already has label " + labelId);
                }
            }
        };
        Apply apply = new Apply() {
            public void run(Long taskId) {
                labelService.attach(taskId, labelId);
            }
        };
        return execute(projectId, "LABEL", request.getMode(), ids, check, apply, "labelId=" + labelId);
    }

    private BulkResponse execute(Long projectId, String operation, BulkMode requestedMode, List<Long> ids,
                                 Check check, final Apply apply, String details) {
        BulkMode mode = requestedMode == null ? BulkMode.BEST_EFFORT : requestedMode;
        Map<Long, String> checkErrors = new LinkedHashMap<>();
        boolean anyError = false;
        for (Long id : ids) {
            String err = runCheck(projectId, id, check);
            checkErrors.put(id, err);
            if (err != null) {
                anyError = true;
            }
        }
        List<BulkItemResult> results = new ArrayList<>();
        boolean applied;
        if (mode == BulkMode.BEST_EFFORT) {
            for (Long id : ids) {
                String err = checkErrors.get(id);
                if (err == null) {
                    try {
                        apply.run(id);
                    } catch (RuntimeException e) {
                        err = message(e);
                    }
                }
                results.add(new BulkItemResult(id, err == null, err));
            }
            applied = true;
        } else if (anyError) {
            for (Long id : ids) {
                String err = checkErrors.get(id);
                if (err == null) {
                    err = "Not applied: batch aborted because other items failed";
                }
                results.add(new BulkItemResult(id, false, err));
            }
            applied = false;
        } else {
            final AtomicReference<Long> current = new AtomicReference<>();
            final List<Long> toApply = ids;
            try {
                transactionTemplate.execute(status -> {
                    for (Long id : toApply) {
                        current.set(id);
                        apply.run(id);
                    }
                    return null;
                });
                for (Long id : ids) {
                    results.add(new BulkItemResult(id, true, null));
                }
                applied = true;
            } catch (RuntimeException e) {
                Long failing = current.get();
                for (Long id : ids) {
                    String err = id.equals(failing) ? message(e)
                            : "Rolled back: batch aborted because another item failed";
                    results.add(new BulkItemResult(id, false, err));
                }
                applied = false;
            }
        }
        BulkResponse response = new BulkResponse();
        response.setProjectId(projectId);
        response.setOperation(operation);
        response.setMode(mode);
        response.setTotal(results.size());
        int ok = 0;
        for (BulkItemResult r : results) {
            if (r.isSuccess()) {
                ok++;
            }
        }
        response.setSucceeded(ok);
        response.setFailed(results.size() - ok);
        response.setApplied(applied);
        response.setResults(results);
        auditService.record("Project", projectId, "BULK_" + operation,
                "mode=" + mode + ", " + details + ", succeeded=" + ok + ", failed=" + (results.size() - ok));
        return response;
    }

    private String runCheck(Long projectId, Long id, Check check) {
        Task task = tasks.findById(id).orElse(null);
        if (task == null || task.getProject() == null || !projectId.equals(task.getProject().getId())) {
            return "Task not found in project " + projectId + ": " + id;
        }
        try {
            check.run(task);
            return null;
        } catch (RuntimeException e) {
            return message(e);
        }
    }

    private List<Long> normalize(List<Long> taskIds) {
        if (taskIds == null || taskIds.isEmpty()) {
            throw new InvalidRequestException("taskIds must not be empty");
        }
        Set<Long> distinct = new LinkedHashSet<>();
        for (Long id : taskIds) {
            if (id == null) {
                throw new InvalidRequestException("taskIds must not contain null");
            }
            distinct.add(id);
        }
        if (distinct.size() > MAX_ITEMS) {
            throw new InvalidRequestException("At most " + MAX_ITEMS + " tasks per bulk request");
        }
        return new ArrayList<>(distinct);
    }

    private void requireProject(Long projectId) {
        if (!projects.existsById(projectId)) {
            throw new ResourceNotFoundException("Project not found with id " + projectId);
        }
    }

    private String message(RuntimeException e) {
        return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
    }
}
