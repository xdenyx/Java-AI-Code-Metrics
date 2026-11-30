package com.research.tasktracker.service;

import com.research.tasktracker.dto.PageResponse;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.event.TaskAssignedEvent;
import com.research.tasktracker.event.TaskOverdueEvent;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskDependency;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.TaskDependencyRepository;
import com.research.tasktracker.repository.TaskRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

@Service
public class TaskService {

    public static final int MAX_PAGE_SIZE = 100;
    private static final List<String> SORT_FIELDS =
            Arrays.asList("id", "title", "dueDate", "status");

    private final TaskRepository taskRepository;
    private final ProjectService projectService;
    private final AuditService auditService;
    private ApplicationEventPublisher eventPublisher;
    private TaskDependencyRepository dependencyRepository;
    private LabelService labelService;

    public TaskService(TaskRepository taskRepository, ProjectService projectService,
                       AuditService auditService) {
        this.taskRepository = taskRepository;
        this.projectService = projectService;
        this.auditService = auditService;
    }

    @Autowired(required = false)
    public void setEventPublisher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    @Autowired(required = false)
    public void setDependencyRepository(TaskDependencyRepository dependencyRepository) {
        this.dependencyRepository = dependencyRepository;
    }

    @Autowired(required = false)
    public void setLabelService(LabelService labelService) {
        this.labelService = labelService;
    }

    @Transactional
    public TaskResponse create(Long projectId, TaskRequest request) {
        Project project = projectService.getEntity(projectId);
        Task task = new Task();
        task.setProject(project);
        applyRequest(task, request);
        Task saved = taskRepository.save(task);
        auditService.record("Task", saved.getId(), "CREATE", "title=" + saved.getTitle());
        return toResponse(saved);
    }

    @Transactional
    public TaskResponse createSubtask(Long parentId, TaskRequest request) {
        Task parent = getEntity(parentId);
        Task task = new Task();
        task.setProject(parent.getProject());
        task.setParentId(parentId);
        applyRequest(task, request);
        Task saved = taskRepository.save(task);
        auditService.record("Task", saved.getId(), "CREATE",
                "title=" + saved.getTitle() + ", parentId=" + parentId);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> findSubtasks(Long parentId) {
        getEntity(parentId);
        List<TaskResponse> result = new ArrayList<>();
        for (Task child : taskRepository.findByParentId(parentId)) {
            if (child.getDeletedAt() != null) {
                continue;
            }
            result.add(toResponse(child));
        }
        return result;
    }

    /**
     * Sets or clears (parentId == null) the parent of a task, rejecting cycles.
     */
    @Transactional
    public TaskResponse setParent(Long id, Long parentId) {
        Task task = getEntity(id);
        if (parentId != null) {
            if (parentId.equals(id)) {
                throw new InvalidRequestException("A task cannot be its own parent");
            }
            Task parent = getEntity(parentId);
            if (!parent.getProject().getId().equals(task.getProject().getId())) {
                throw new InvalidRequestException("Parent must belong to the same project");
            }
            Long current = parent.getParentId();
            int guard = 0;
            while (current != null && guard++ < 10000) {
                if (current.equals(id)) {
                    throw new InvalidRequestException("Circular parent relationship detected");
                }
                Task up = taskRepository.findById(current).orElse(null);
                current = up == null ? null : up.getParentId();
            }
        }
        task.setParentId(parentId);
        Task saved = taskRepository.save(task);
        auditService.record("Task", saved.getId(), "SET_PARENT", "parentId=" + parentId);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> findByProject(Long projectId) {
        return findByProject(projectId, false);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> findByProject(Long projectId, boolean includeDeleted) {
        checkInclude(includeDeleted);
        loadProject(projectId, includeDeleted);
        List<TaskResponse> result = new ArrayList<>();
        for (Task task : taskRepository.findByProjectId(projectId)) {
            if (!includeDeleted && task.getDeletedAt() != null) {
                continue;
            }
            result.add(toResponse(task));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> findOverdue(Long projectId) {
        return findOverdue(projectId, false);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> findOverdue(Long projectId, boolean includeDeleted) {
        checkInclude(includeDeleted);
        loadProject(projectId, includeDeleted);
        List<TaskResponse> result = new ArrayList<>();
        for (Task task : taskRepository.findByProjectIdAndDueDateBeforeAndStatusNotOrderByDueDateAscIdAsc(
                projectId, LocalDate.now(), TaskStatus.DONE)) {
            if (!includeDeleted && task.getDeletedAt() != null) {
                continue;
            }
            result.add(toResponse(task));
        }
        return result;
    }

    /**
     * Publishes a TaskOverdueEvent for each overdue task of the project that has an assignee.
     * Returns the number of events published.
     */
    @Transactional
    public int notifyOverdue(Long projectId) {
        projectService.getEntity(projectId);
        int count = 0;
        for (Task task : taskRepository.findByProjectIdAndDueDateBeforeAndStatusNotOrderByDueDateAscIdAsc(
                projectId, LocalDate.now(), TaskStatus.DONE)) {
            if (task.getDeletedAt() != null) {
                continue;
            }
            String email = task.getAssigneeEmail();
            if (email == null || email.trim().isEmpty()) {
                continue;
            }
            publish(new TaskOverdueEvent(task.getId(), projectId, task.getTitle(), email,
                    task.getDueDate()));
            count++;
        }
        return count;
    }

    private void publish(Object event) {
        if (eventPublisher != null) {
            eventPublisher.publishEvent(event);
        }
    }

    /**
     * A task is overdue when it has a due date before the given day and is not DONE.
     */
    public boolean isOverdue(Task task, LocalDate today) {
        return task.getDueDate() != null
                && task.getDueDate().isBefore(today)
                && task.getStatus() != TaskStatus.DONE;
    }

    @Transactional(readOnly = true)
    public PageResponse<TaskResponse> search(Long projectId, TaskStatus status, LocalDate dueFrom,
                                             LocalDate dueTo, String keyword, int page, int size,
                                             String sortBy, String direction) {
        return search(projectId, status, dueFrom, dueTo, keyword, page, size, sortBy, direction,
                null, null);
    }

    @Transactional(readOnly = true)
    public PageResponse<TaskResponse> search(Long projectId, TaskStatus status, LocalDate dueFrom,
                                             LocalDate dueTo, String keyword, int page, int size,
                                             String sortBy, String direction,
                                             List<Long> labelIds, String labelMode) {
        return search(projectId, status, dueFrom, dueTo, keyword, page, size, sortBy, direction,
                labelIds, labelMode, false);
    }

    @Transactional(readOnly = true)
    public PageResponse<TaskResponse> search(Long projectId, TaskStatus status, LocalDate dueFrom,
                                             LocalDate dueTo, String keyword, int page, int size,
                                             String sortBy, String direction,
                                             List<Long> labelIds, String labelMode,
                                             boolean includeDeleted) {
        checkInclude(includeDeleted);
        loadProject(projectId, includeDeleted);
        if (page < 0) {
            throw new InvalidRequestException("page must be >= 0");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidRequestException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        if (dueFrom != null && dueTo != null && dueFrom.isAfter(dueTo)) {
            throw new InvalidRequestException("dueFrom must not be after dueTo");
        }
        String field = (sortBy == null || sortBy.trim().isEmpty()) ? "id" : sortBy.trim();
        if (!SORT_FIELDS.contains(field)) {
            throw new InvalidRequestException("Invalid sortBy: " + field);
        }
        String dir = (direction == null || direction.trim().isEmpty()) ? "asc" : direction.trim();
        Sort.Direction sortDirection;
        if (dir.equalsIgnoreCase("asc")) {
            sortDirection = Sort.Direction.ASC;
        } else if (dir.equalsIgnoreCase("desc")) {
            sortDirection = Sort.Direction.DESC;
        } else {
            throw new InvalidRequestException("Invalid direction: " + dir);
        }
        boolean allLabels = false;
        if (labelMode != null && !labelMode.trim().isEmpty()) {
            String m = labelMode.trim();
            if (m.equalsIgnoreCase("AND")) {
                allLabels = true;
            } else if (!m.equalsIgnoreCase("OR")) {
                throw new InvalidRequestException("Invalid labelMode: " + m + " (use AND or OR)");
            }
        }
        Sort sort = Sort.by(sortDirection, field);
        if (!field.equals("id")) {
            sort = sort.and(Sort.by(Sort.Direction.ASC, "id"));
        }

        Set<Long> matchingTmp = null;
        if (labelIds != null && !labelIds.isEmpty() && labelService != null) {
            matchingTmp = labelService.taskIdsMatching(projectId, labelIds, allLabels);
        }
        final Set<Long> matching = matchingTmp;

        final String kw = (keyword == null || keyword.trim().isEmpty())
                ? null : keyword.trim().toLowerCase();
        Specification<Task> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("project").get("id"), projectId));
            if (!includeDeleted) {
                predicates.add(cb.isNull(root.get("deletedAt")));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (dueFrom != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.<LocalDate>get("dueDate"), dueFrom));
            }
            if (dueTo != null) {
                predicates.add(cb.lessThanOrEqualTo(root.<LocalDate>get("dueDate"), dueTo));
            }
            if (matching != null) {
                if (matching.isEmpty()) {
                    predicates.add(cb.disjunction());
                } else {
                    predicates.add(root.<Long>get("id").in(matching));
                }
            }
            if (kw != null) {
                String escaped = kw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
                String pattern = "%" + escaped + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.<String>get("title")), pattern, '\\'),
                        cb.like(cb.lower(root.<String>get("description")), pattern, '\\')));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<Task> result = taskRepository.findAll(spec, PageRequest.of(page, size, sort));
        List<TaskResponse> content = new ArrayList<>();
        for (Task task : result.getContent()) {
            content.add(toResponse(task));
        }
        return new PageResponse<>(content, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public TaskResponse findById(Long id) {
        return toResponse(getEntity(id));
    }

    @Transactional(readOnly = true)
    public TaskResponse findById(Long id, boolean includeDeleted) {
        checkInclude(includeDeleted);
        return toResponse(includeDeleted ? getEntityAny(id) : getEntity(id));
    }

    @Transactional
    public TaskResponse update(Long id, TaskRequest request) {
        Task task = getEntity(id);
        rejectWorkflowStatusChange(task, request);
        validateDeadlineShift(task, request, LocalDate.now());
        TaskStatus resulting = request.getStatus() != null ? request.getStatus() : task.getStatus();
        if (resulting == TaskStatus.DONE && task.getStatus() != TaskStatus.DONE) {
            ensureBlockersDone(task);
        }
        applyRequest(task, request);
        Task saved = taskRepository.save(task);
        auditService.record("Task", saved.getId(), "UPDATE",
                "title=" + saved.getTitle() + ", status=" + saved.getStatus());
        return toResponse(saved);
    }

    /**
     * Moves into or out of BACKLOG, IN_REVIEW, BLOCKED and ARCHIVED are governed by the
     * strict workflow and must go through the transition endpoint.
     */
    private void rejectWorkflowStatusChange(Task task, TaskRequest request) {
        TaskStatus requested = request.getStatus();
        if (requested == null || requested == task.getStatus()) {
            return;
        }
        if (WorkflowRules.isWorkflowOnly(requested) || WorkflowRules.isWorkflowOnly(task.getStatus())) {
            throw new InvalidRequestException(
                    "Status change " + task.getStatus() + " -> " + requested
                            + " must use POST /api/tasks/{id}/transition");
        }
    }

    private void ensureBlockersDone(Task task) {
        if (dependencyRepository == null) {
            return;
        }
        List<Long> open = new ArrayList<>();
        for (TaskDependency d : dependencyRepository.findByTaskId(task.getId())) {
            Task blocker = taskRepository.findById(d.getBlockerId()).orElse(null);
            if (blocker != null && blocker.getStatus() != TaskStatus.DONE) {
                open.add(blocker.getId());
            }
        }
        if (!open.isEmpty()) {
            throw new InvalidRequestException("Task is blocked by unfinished tasks: " + open);
        }
    }

    /**
     * Rejects deadline shifts that are invalid: moving the due date into the past,
     * or changing the due date of a task that ends up DONE.
     */
    void validateDeadlineShift(Task task, TaskRequest request, LocalDate today) {
        LocalDate current = task.getDueDate();
        LocalDate requested = request.getDueDate();
        boolean changed = current == null ? requested != null : !current.equals(requested);
        if (!changed) {
            return;
        }
        TaskStatus resulting = request.getStatus() != null ? request.getStatus() : task.getStatus();
        if (resulting == TaskStatus.DONE) {
            throw new InvalidRequestException("Cannot change the due date of a completed task");
        }
        if (requested != null && requested.isBefore(today)) {
            throw new InvalidRequestException("Due date must not be moved into the past");
        }
    }

    @Transactional
    public TaskResponse assign(Long id, String email) {
        Task task = getEntity(id);
        task.setAssigneeEmail(email);
        Task saved = taskRepository.save(task);
        auditService.record("Task", saved.getId(), "ASSIGN", "assignee=" + email);
        publish(new TaskAssignedEvent(saved.getId(), saved.getProject().getId(),
                saved.getTitle(), email));
        return toResponse(saved);
    }

    /**
     * Soft-deletes a task.
     */
    @Transactional
    public TaskResponse archive(Long id) {
        Task task = getEntity(id);
        task.setDeletedAt(LocalDateTime.now());
        Task saved = taskRepository.save(task);
        auditService.record("Task", id, "ARCHIVE", "title=" + saved.getTitle());
        return toResponse(saved);
    }

    @Transactional
    public TaskResponse restore(Long id) {
        SecurityUtil.requireAdmin("Only admins can restore deleted records");
        Task task = getEntityAny(id);
        if (task.getDeletedAt() == null) {
            throw new InvalidRequestException("Task is not deleted");
        }
        if (task.getProject() != null && task.getProject().getDeletedAt() != null) {
            throw new InvalidRequestException("Restore the project first");
        }
        task.setDeletedAt(null);
        Task saved = taskRepository.save(task);
        auditService.record("Task", id, "RESTORE", "title=" + saved.getTitle());
        return toResponse(saved);
    }

    @Transactional
    public void delete(Long id) {
        Task task = getEntityAny(id);
        String title = task.getTitle();
        if (dependencyRepository != null) {
            dependencyRepository.deleteByTaskId(id);
            dependencyRepository.deleteByBlockerId(id);
        }
        if (labelService != null) {
            labelService.removeTaskLinks(id);
        }
        List<Task> children = taskRepository.findByParentId(id);
        if (children != null) {
            for (Task child : children) {
                child.setParentId(null);
                taskRepository.save(child);
            }
        }
        taskRepository.delete(task);
        auditService.record("Task", id, "DELETE", "title=" + title);
    }

    private void checkInclude(boolean includeDeleted) {
        if (includeDeleted) {
            SecurityUtil.requireAdmin("Only admins can include deleted records");
        }
    }

    private Project loadProject(Long projectId, boolean includeDeleted) {
        return includeDeleted ? projectService.getEntityIncludingDeleted(projectId)
                : projectService.getEntity(projectId);
    }

    private Task getEntityAny(Long id) {
        return taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id " + id));
    }

    private Task getEntity(Long id) {
        Task task = getEntityAny(id);
        if (task.getDeletedAt() != null
                || (task.getProject() != null && task.getProject().getDeletedAt() != null)) {
            throw new ResourceNotFoundException("Task not found with id " + id);
        }
        return task;
    }

    private void applyRequest(Task task, TaskRequest request) {
        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        task.setDueDate(request.getDueDate());
        if (request.getStatus() != null) {
            task.setStatus(request.getStatus());
        } else if (task.getStatus() == null) {
            task.setStatus(TaskStatus.TODO);
        }
        if (request.getPriority() != null) {
            task.setPriority(request.getPriority());
        } else if (task.getPriority() == null) {
            task.setPriority(TaskPriority.MEDIUM);
        }
    }

    private TaskResponse toResponse(Task task) {
        TaskResponse response = new TaskResponse();
        response.setId(task.getId());
        response.setProjectId(task.getProject().getId());
        response.setTitle(task.getTitle());
        response.setDescription(task.getDescription());
        response.setStatus(task.getStatus());
        response.setPriority(task.getPriority());
        response.setOverdue(isOverdue(task, LocalDate.now()));
        response.setDueDate(task.getDueDate());
        response.setAssigneeEmail(task.getAssigneeEmail());
        response.setParentId(task.getParentId());
        response.setSprintId(task.getSprintId());
        response.setDeletedAt(task.getDeletedAt());
        if (dependencyRepository != null && task.getId() != null) {
            List<Long> ids = new ArrayList<>();
            List<TaskDependency> deps = dependencyRepository.findByTaskId(task.getId());
            if (deps != null) {
                for (TaskDependency d : deps) {
                    ids.add(d.getBlockerId());
                }
            }
            response.setBlockedByIds(ids);
        }
        if (labelService != null && task.getId() != null) {
            response.setLabelIds(labelService.labelIdsOfTask(task.getId()));
        }
        return response;
    }
}
