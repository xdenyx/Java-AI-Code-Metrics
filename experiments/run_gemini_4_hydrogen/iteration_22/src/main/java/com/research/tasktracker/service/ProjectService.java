package com.research.tasktracker.service;

import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.dto.TaskChecklistItemDto;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.event.WebhookEventPublisher;
import com.research.tasktracker.exception.InvalidProjectStateException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.RecurringTaskTemplate;
import com.research.tasktracker.model.SlaPolicy;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskChecklistItem;
import com.research.tasktracker.model.TaskComment;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.model.WebhookEventType;
import com.research.tasktracker.model.WorkLog;
import com.research.tasktracker.repository.ProjectRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final AuditLogService auditLogService;
    private final WebhookEventPublisher webhookEventPublisher;

    public ProjectService(ProjectRepository projectRepository, AuditLogService auditLogService) {
        this(projectRepository, auditLogService, null);
    }

    @Autowired
    public ProjectService(
            ProjectRepository projectRepository,
            AuditLogService auditLogService,
            WebhookEventPublisher webhookEventPublisher) {
        this.projectRepository = projectRepository;
        this.auditLogService = auditLogService;
        this.webhookEventPublisher = webhookEventPublisher;
    }

    public ProjectResponse createProject(ProjectRequest request) {
        String ownerEmail = normalizeOptionalEmail(request.getOwnerEmail());
        Project project = new Project(request.getName(), request.getDescription(), ownerEmail);
        Project saved = projectRepository.save(project);
        if (auditLogService != null) {
            auditLogService.record(
                    "Project",
                    saved.getId(),
                    AuditAction.CREATE,
                    "Created project name='" + saved.getName() + "'"
                            + (saved.getOwnerEmail() != null ? ", ownerEmail='" + saved.getOwnerEmail() + "'" : "")
            );
        }
        return mapToResponse(saved, false);
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> getAllProjects() {
        return getAllProjects(false, null);
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> getAllProjects(boolean includeDeleted, Boolean archived) {
        List<Project> projects = projectRepository.findAll();
        List<ProjectResponse> responses = new ArrayList<>();
        for (Project project : projects) {
            if (project == null) {
                continue;
            }
            if (!includeDeleted && project.isDeleted()) {
                continue;
            }
            if (archived != null && project.isArchived() != archived) {
                continue;
            }
            responses.add(mapToResponse(project, includeDeleted));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public ProjectResponse getProjectById(Long id) {
        return getProjectById(id, false);
    }

    @Transactional(readOnly = true)
    public ProjectResponse getProjectById(Long id, boolean includeDeleted) {
        Project project = findProjectEntityById(id, includeDeleted);
        return mapToResponse(project, includeDeleted);
    }

    public ProjectResponse updateProject(Long id, ProjectRequest request) {
        Project project = findProjectEntityById(id);
        validateProjectNotArchived(project);
        String oldName = project.getName();
        String oldDescription = project.getDescription();
        String oldOwnerEmail = project.getOwnerEmail();
        project.setName(request.getName());
        project.setDescription(request.getDescription());
        if (request.getOwnerEmail() != null) {
            project.setOwnerEmail(normalizeOptionalEmail(request.getOwnerEmail()));
        }
        Project updated = projectRepository.save(project);
        if (auditLogService != null) {
            auditLogService.record(
                    "Project",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Updated project name from '" + oldName + "' to '" + updated.getName()
                            + "', description from '" + oldDescription + "' to '" + updated.getDescription() + "'"
                            + (!Objects.equals(oldOwnerEmail, updated.getOwnerEmail())
                                    ? ", ownerEmail from '" + oldOwnerEmail + "' to '" + updated.getOwnerEmail() + "'"
                                    : "")
            );
        }
        if (webhookEventPublisher != null) {
            webhookEventPublisher.publishProjectEvent(WebhookEventType.PROJECT_UPDATED, updated);
        }
        return mapToResponse(updated, false);
    }

    public ProjectResponse updateProjectOwner(Long id, String ownerEmail) {
        if (ownerEmail == null || ownerEmail.trim().isEmpty()) {
            throw new IllegalArgumentException("Owner email is required");
        }
        Project project = findProjectEntityById(id);
        validateProjectNotArchived(project);
        String oldOwnerEmail = project.getOwnerEmail();
        project.setOwnerEmail(ownerEmail.trim());
        Project updated = projectRepository.save(project);
        if (auditLogService != null) {
            auditLogService.record(
                    "Project",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Updated project ownerEmail from '" + oldOwnerEmail + "' to '" + updated.getOwnerEmail() + "'"
            );
        }
        if (webhookEventPublisher != null) {
            webhookEventPublisher.publishProjectEvent(WebhookEventType.PROJECT_UPDATED, updated);
        }
        return mapToResponse(updated, false);
    }

    public ProjectResponse archiveProject(Long id) {
        Project project = findProjectEntityById(id);
        if (project.isArchived()) {
            throw new InvalidProjectStateException("Project is already archived");
        }
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
        project.setArchived(true);
        project.setArchivedAt(now);
        Project saved = projectRepository.save(project);
        if (auditLogService != null) {
            auditLogService.record(
                    "Project",
                    saved.getId(),
                    AuditAction.UPDATE,
                    "Archived project name='" + saved.getName() + "'"
            );
        }
        if (webhookEventPublisher != null) {
            webhookEventPublisher.publishProjectEvent(WebhookEventType.PROJECT_ARCHIVED, saved);
        }
        return mapToResponse(saved, false);
    }

    public ProjectResponse unarchiveProject(Long id) {
        Project project = findProjectEntityById(id);
        if (!project.isArchived()) {
            throw new InvalidProjectStateException("Project is not archived");
        }
        project.setArchived(false);
        project.setArchivedAt(null);
        Project saved = projectRepository.save(project);
        if (auditLogService != null) {
            auditLogService.record(
                    "Project",
                    saved.getId(),
                    AuditAction.UPDATE,
                    "Unarchived project name='" + saved.getName() + "'"
            );
        }
        if (webhookEventPublisher != null) {
            webhookEventPublisher.publishProjectEvent(WebhookEventType.PROJECT_UNARCHIVED, saved);
        }
        return mapToResponse(saved, false);
    }

    public ProjectResponse softDeleteProject(Long id) {
        Project project = findProjectEntityById(id);
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
        project.setDeletedAt(now);
        List<Task> cascadedTasks = new ArrayList<>();
        if (project.getTasks() != null) {
            for (Task task : project.getTasks()) {
                if (task != null && !task.isDeleted()) {
                    task.setDeletedAt(now);
                    cascadedTasks.add(task);
                    if (task.getComments() != null) {
                        for (TaskComment comment : task.getComments()) {
                            if (comment != null && !comment.isDeleted()) {
                                comment.setDeletedAt(now);
                            }
                        }
                    }
                }
            }
        }
        Project saved = projectRepository.save(project);
        if (auditLogService != null) {
            for (Task task : cascadedTasks) {
                auditLogService.record(
                        "Task",
                        task.getId(),
                        AuditAction.DELETE,
                        "Soft-deleted task title='" + task.getTitle() + "' via project soft-deletion id=" + id
                );
            }
            auditLogService.record(
                    "Project",
                    saved.getId(),
                    AuditAction.DELETE,
                    "Soft-deleted project name='" + saved.getName() + "'"
            );
        }
        return mapToResponse(saved, true);
    }

    public ProjectResponse restoreProject(Long id) {
        Project project = findProjectEntityById(id, true);
        if (!project.isDeleted()) {
            throw new InvalidProjectStateException("Project is not soft-deleted");
        }
        LocalDateTime projectDeletedAt = project.getDeletedAt();
        project.setDeletedAt(null);
        List<Task> restoredTasks = new ArrayList<>();
        if (project.getTasks() != null) {
            for (Task task : project.getTasks()) {
                if (task != null && Objects.equals(task.getDeletedAt(), projectDeletedAt)) {
                    task.setDeletedAt(null);
                    restoredTasks.add(task);
                    if (task.getComments() != null) {
                        for (TaskComment comment : task.getComments()) {
                            if (comment != null && Objects.equals(comment.getDeletedAt(), projectDeletedAt)) {
                                comment.setDeletedAt(null);
                            }
                        }
                    }
                }
            }
        }
        Project saved = projectRepository.save(project);
        if (auditLogService != null) {
            auditLogService.record(
                    "Project",
                    saved.getId(),
                    AuditAction.UPDATE,
                    "Restored project name='" + saved.getName() + "' with " + restoredTasks.size() + " task(s)"
            );
            for (Task task : restoredTasks) {
                auditLogService.record(
                        "Task",
                        task.getId(),
                        AuditAction.UPDATE,
                        "Restored task title='" + task.getTitle() + "' via project restoration id=" + id
                );
            }
        }
        return mapToResponse(saved, false);
    }

    public void deleteProject(Long id) {
        Project project = findProjectEntityById(id);
        List<Task> tasksToDelete = project.getTasks() != null ? new ArrayList<>(project.getTasks()) : new ArrayList<>();
        List<Sprint> sprintsToDelete = project.getSprints() != null ? new ArrayList<>(project.getSprints()) : new ArrayList<>();
        List<Label> labelsToDelete = project.getLabels() != null ? new ArrayList<>(project.getLabels()) : new ArrayList<>();
        List<SlaPolicy> slaPoliciesToDelete = project.getSlaPolicies() != null ? new ArrayList<>(project.getSlaPolicies()) : new ArrayList<>();
        List<RecurringTaskTemplate> templatesToDelete = project.getRecurringTaskTemplates() != null
                ? new ArrayList<>(project.getRecurringTaskTemplates())
                : new ArrayList<>();
        String projectName = project.getName();
        if (!tasksToDelete.isEmpty() || !sprintsToDelete.isEmpty() || !labelsToDelete.isEmpty() || !templatesToDelete.isEmpty()) {
            for (Task task : tasksToDelete) {
                if (task.getParentTask() != null) {
                    task.setParentTask(null);
                }
                if (task.getSubtasks() != null) {
                    task.getSubtasks().clear();
                }
                if (task.getSprint() != null) {
                    task.setSprint(null);
                }
                if (task.getBlockedBy() != null) {
                    task.getBlockedBy().clear();
                }
                if (task.getBlocking() != null) {
                    for (Task blockedTask : new ArrayList<>(task.getBlocking())) {
                        if (blockedTask.getBlockedBy() != null) {
                            blockedTask.getBlockedBy().removeIf(b -> Objects.equals(b.getId(), task.getId()));
                        }
                    }
                    task.getBlocking().clear();
                }
                if (task.getLabels() != null) {
                    for (Label label : new ArrayList<>(task.getLabels())) {
                        if (label.getTasks() != null) {
                            label.getTasks().removeIf(t -> Objects.equals(t.getId(), task.getId()));
                        }
                    }
                    task.getLabels().clear();
                }
            }
            for (RecurringTaskTemplate template : templatesToDelete) {
                if (template.getLabels() != null) {
                    template.getLabels().clear();
                }
                if (template.getChecklistItems() != null) {
                    template.getChecklistItems().clear();
                }
            }
            for (Sprint sprint : sprintsToDelete) {
                if (sprint.getTasks() != null) {
                    sprint.getTasks().clear();
                }
            }
            for (Label label : labelsToDelete) {
                if (label.getTasks() != null) {
                    label.getTasks().clear();
                }
            }
            projectRepository.saveAndFlush(project);
        }
        projectRepository.delete(project);
        if (auditLogService != null) {
            for (Task task : tasksToDelete) {
                auditLogService.record(
                        "Task",
                        task.getId(),
                        AuditAction.DELETE,
                        "Deleted task title='" + task.getTitle() + "' via project deletion id=" + id
                );
            }
            for (Sprint sprint : sprintsToDelete) {
                auditLogService.record(
                        "Sprint",
                        sprint.getId(),
                        AuditAction.DELETE,
                        "Deleted sprint name='" + sprint.getName() + "' via project deletion id=" + id
                );
            }
            for (Label label : labelsToDelete) {
                auditLogService.record(
                        "Label",
                        label.getId(),
                        AuditAction.DELETE,
                        "Deleted label name='" + label.getName() + "' via project deletion id=" + id
                );
            }
            for (SlaPolicy policy : slaPoliciesToDelete) {
                auditLogService.record(
                        "SlaPolicy",
                        policy.getId(),
                        AuditAction.DELETE,
                        "Deleted SLA policy priority=" + policy.getPriority() + " via project deletion id=" + id
                );
            }
            for (RecurringTaskTemplate template : templatesToDelete) {
                auditLogService.record(
                        "RecurringTaskTemplate",
                        template.getId(),
                        AuditAction.DELETE,
                        "Deleted recurring task template title='" + template.getTitle() + "' via project deletion id=" + id
                );
            }
            auditLogService.record(
                    "Project",
                    id,
                    AuditAction.DELETE,
                    "Deleted project name='" + projectName + "'"
            );
        }
    }

    @Transactional(readOnly = true)
    public Project findProjectEntityById(Long id) {
        return findProjectEntityById(id, false);
    }

    @Transactional(readOnly = true)
    public Project findProjectEntityById(Long id, boolean includeDeleted) {
        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + id));
        if (!includeDeleted && project.isDeleted()) {
            throw new ResourceNotFoundException("Project not found with id: " + id);
        }
        return project;
    }

    public void validateProjectNotArchived(Project project) {
        if (project != null && project.isArchived()) {
            throw new InvalidProjectStateException("Cannot modify an archived project");
        }
    }

    private String normalizeOptionalEmail(String email) {
        if (email == null) {
            return null;
        }
        String trimmed = email.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private ProjectResponse mapToResponse(Project project, boolean includeDeleted) {
        List<TaskResponse> taskResponses = new ArrayList<>();
        LocalDate today = LocalDate.now();
        if (project.getTasks() != null) {
            for (Task task : project.getTasks()) {
                if (task == null || (!includeDeleted && task.isDeleted())) {
                    continue;
                }
                TaskPriority priority = task.getPriority() != null ? task.getPriority() : TaskPriority.MEDIUM;
                boolean overdue = task.getDueDate() != null
                        && task.getStatus() != TaskStatus.DONE
                        && task.getStatus() != TaskStatus.ARCHIVED
                        && task.getDueDate().isBefore(today);
                Long parentTaskId = task.getParentTask() != null ? task.getParentTask().getId() : null;
                List<Long> subtaskIds = extractIds(task.getSubtasks(), includeDeleted);
                List<Long> blockerTaskIds = extractIds(task.getBlockedBy(), includeDeleted);
                List<Long> blockingTaskIds = extractIds(task.getBlocking(), includeDeleted);
                double totalLoggedHours = calculateTotalLoggedHours(task.getWorkLogs());
                Long sprintId = task.getSprint() != null ? task.getSprint().getId() : null;
                String sprintName = task.getSprint() != null ? task.getSprint().getName() : null;
                List<LabelResponse> labelResponses = mapLabels(task.getLabels(), project.getId());
                List<Long> labelIds = extractLabelIds(labelResponses);
                List<TaskChecklistItemDto> checklistDtos = mapChecklistItems(task.getChecklistItems());
                taskResponses.add(new TaskResponse(
                        task.getId(),
                        project.getId(),
                        task.getTitle(),
                        task.getDescription(),
                        task.getStatus(),
                        priority,
                        task.getDueDate(),
                        task.getAssigneeEmail(),
                        task.getEstimatedHours(),
                        totalLoggedHours,
                        overdue,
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
                        task.getDeletedAt(),
                        task.isSlaBreached(),
                        task.getSlaBreachedAt(),
                        task.getRecurringTemplateId(),
                        checklistDtos
                ));
            }
        }
        return new ProjectResponse(
                project.getId(),
                project.getName(),
                project.getDescription(),
                project.getOwnerEmail(),
                project.isArchived(),
                project.getArchivedAt(),
                project.getDeletedAt(),
                project.getCreatedAt(),
                taskResponses
        );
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

    private List<LabelResponse> mapLabels(Iterable<Label> labels, Long projectId) {
        if (labels == null) {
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
            int taskCount = 0;
            if (label.getTasks() != null) {
                for (Task t : label.getTasks()) {
                    if (t != null && !t.isDeleted()) {
                        taskCount++;
                    }
                }
            }
            responses.add(new LabelResponse(label.getId(), projectId, label.getName(), label.getColor(), label.getCreatedAt(), taskCount));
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

    private List<Long> extractIds(Iterable<Task> tasks, boolean includeDeleted) {
        if (tasks == null) {
            return Collections.emptyList();
        }
        List<Long> ids = new ArrayList<>();
        for (Task related : tasks) {
            if (related != null && related.getId() != null && (includeDeleted || !related.isDeleted()) && !ids.contains(related.getId())) {
                ids.add(related.getId());
            }
        }
        Collections.sort(ids);
        return ids;
    }
}