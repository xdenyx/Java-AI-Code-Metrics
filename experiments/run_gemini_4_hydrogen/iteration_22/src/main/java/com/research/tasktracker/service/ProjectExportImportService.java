package com.research.tasktracker.service;

import com.research.tasktracker.dto.LabelSnapshotDto;
import com.research.tasktracker.dto.ProjectImportRequest;
import com.research.tasktracker.dto.ProjectImportResponse;
import com.research.tasktracker.dto.ProjectSnapshotData;
import com.research.tasktracker.dto.ProjectSnapshotResponse;
import com.research.tasktracker.dto.SprintSnapshotDto;
import com.research.tasktracker.dto.TaskChecklistItemDto;
import com.research.tasktracker.dto.TaskCommentSnapshotDto;
import com.research.tasktracker.dto.TaskSnapshotDto;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.ConflictResolutionStrategy;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskChecklistItem;
import com.research.tasktracker.model.TaskComment;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskCommentRepository;
import com.research.tasktracker.repository.TaskRepository;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ProjectExportImportService {

    private static final String SNAPSHOT_VERSION = "1.0";
    private static final int MAX_PROJECT_NAME_LENGTH = 150;
    private static final int MAX_CHECKLIST_ITEM_LENGTH = 300;
    private static final Pattern HEX_COLOR_PATTERN = Pattern.compile("^#[0-9A-Fa-f]{6}$");

    private final ProjectService projectService;
    private final ProjectRepository projectRepository;
    private final LabelRepository labelRepository;
    private final SprintRepository sprintRepository;
    private final TaskRepository taskRepository;
    private final TaskCommentRepository taskCommentRepository;
    private final AuditLogService auditLogService;

    @Autowired
    public ProjectExportImportService(
            ProjectService projectService,
            ProjectRepository projectRepository,
            LabelRepository labelRepository,
            SprintRepository sprintRepository,
            TaskRepository taskRepository,
            TaskCommentRepository taskCommentRepository,
            AuditLogService auditLogService) {
        this.projectService = projectService;
        this.projectRepository = projectRepository;
        this.labelRepository = labelRepository;
        this.sprintRepository = sprintRepository;
        this.taskRepository = taskRepository;
        this.taskCommentRepository = taskCommentRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public ProjectSnapshotResponse exportProject(Long projectId) {
        Project project = projectService.findProjectEntityById(projectId);

        ProjectSnapshotData projectData = new ProjectSnapshotData(
                project.getId(),
                project.getName(),
                project.getDescription(),
                project.getOwnerEmail(),
                project.isArchived(),
                project.getArchivedAt(),
                project.getCreatedAt()
        );

        List<Label> labels = labelRepository.findByProjectIdOrderByNameAscIdAsc(projectId);
        List<LabelSnapshotDto> labelSnapshots = new ArrayList<>();
        if (labels != null) {
            for (Label label : labels) {
                if (label != null) {
                    labelSnapshots.add(new LabelSnapshotDto(
                            label.getId(),
                            label.getName(),
                            label.getColor(),
                            label.getCreatedAt()
                    ));
                }
            }
        }

        List<Sprint> sprints = sprintRepository.findByProjectIdOrderByStartDateAscIdAsc(projectId);
        List<SprintSnapshotDto> sprintSnapshots = new ArrayList<>();
        if (sprints != null) {
            for (Sprint sprint : sprints) {
                if (sprint != null) {
                    sprintSnapshots.add(new SprintSnapshotDto(
                            sprint.getId(),
                            sprint.getName(),
                            sprint.getGoal(),
                            sprint.getStatus(),
                            sprint.getStartDate(),
                            sprint.getEndDate(),
                            sprint.getCreatedAt(),
                            sprint.getCompletedAt()
                    ));
                }
            }
        }

        List<Task> tasks = new ArrayList<>(taskRepository.findByProjectId(projectId));
        tasks.sort(Comparator.comparing(Task::getId, Comparator.nullsLast(Comparator.naturalOrder())));

        List<TaskSnapshotDto> taskSnapshots = new ArrayList<>();
        for (Task task : tasks) {
            if (task == null || task.isDeleted()) {
                continue;
            }

            Long parentTaskOriginalId = (task.getParentTask() != null && !task.getParentTask().isDeleted())
                    ? task.getParentTask().getId()
                    : null;
            Long sprintOriginalId = task.getSprint() != null ? task.getSprint().getId() : null;

            List<String> labelNames = new ArrayList<>();
            if (task.getLabels() != null) {
                for (Label label : task.getLabels()) {
                    if (label != null && label.getName() != null) {
                        labelNames.add(label.getName());
                    }
                }
                Collections.sort(labelNames, String.CASE_INSENSITIVE_ORDER);
            }

            List<Long> blockerOriginalIds = new ArrayList<>();
            if (task.getBlockedBy() != null) {
                for (Task blocker : task.getBlockedBy()) {
                    if (blocker != null && !blocker.isDeleted() && blocker.getProject() != null
                            && Objects.equals(blocker.getProject().getId(), projectId)
                            && blocker.getId() != null) {
                        blockerOriginalIds.add(blocker.getId());
                    }
                }
                Collections.sort(blockerOriginalIds);
            }

            List<TaskChecklistItemDto> checklistDtos = new ArrayList<>();
            if (task.getChecklistItems() != null) {
                for (TaskChecklistItem item : task.getChecklistItems()) {
                    if (item != null) {
                        checklistDtos.add(new TaskChecklistItemDto(item.getTitle(), item.isCompleted()));
                    }
                }
            }

            List<TaskCommentSnapshotDto> commentSnapshots = new ArrayList<>();
            List<TaskComment> comments = taskCommentRepository.findByTaskIdOrderByCreatedAtAscIdAsc(task.getId());
            if (comments != null) {
                for (TaskComment comment : comments) {
                    if (comment != null && !comment.isDeleted()) {
                        commentSnapshots.add(new TaskCommentSnapshotDto(
                                comment.getId(),
                                comment.getAuthorEmail(),
                                comment.getAuthorName(),
                                comment.getContent(),
                                comment.getMentionedEmails(),
                                comment.getCreatedAt(),
                                comment.getUpdatedAt()
                        ));
                    }
                }
            }

            taskSnapshots.add(new TaskSnapshotDto(
                    task.getId(),
                    task.getTitle(),
                    task.getDescription(),
                    task.getStatus(),
                    task.getPriority(),
                    task.getDueDate(),
                    task.getAssigneeEmail(),
                    task.getEstimatedHours(),
                    task.getResolutionComment(),
                    parentTaskOriginalId,
                    sprintOriginalId,
                    labelNames,
                    blockerOriginalIds,
                    checklistDtos,
                    commentSnapshots,
                    task.getCreatedAt(),
                    task.getStartedAt(),
                    task.getResolvedAt()
            ));
        }

        return new ProjectSnapshotResponse(
                SNAPSHOT_VERSION,
                LocalDateTime.now(),
                projectData,
                labelSnapshots,
                sprintSnapshots,
                taskSnapshots
        );
    }

    public ProjectImportResponse importProject(ProjectImportRequest request) {
        if (request == null || request.getSnapshot() == null) {
            throw new IllegalArgumentException("Project import snapshot is required");
        }
        ProjectSnapshotResponse snapshot = request.getSnapshot();
        validateSnapshot(snapshot);

        ConflictResolutionStrategy strategy = request.getConflictStrategy() != null
                ? request.getConflictStrategy()
                : ConflictResolutionStrategy.SKIP;

        String requestedName = snapshot.getProject().getName().trim();
        Project conflictingProject = findExistingNonDeletedProjectByName(requestedName);
        boolean conflictDetected = conflictingProject != null;
        LocalDateTime now = LocalDateTime.now();

        if (conflictDetected && strategy == ConflictResolutionStrategy.SKIP) {
            return new ProjectImportResponse(
                    conflictingProject.getId(),
                    conflictingProject.getName(),
                    strategy,
                    "SKIPPED",
                    true,
                    0,
                    0,
                    0,
                    0,
                    now
            );
        }

        Project targetProject;
        String outcome;
        if (conflictDetected && strategy == ConflictResolutionStrategy.OVERWRITE) {
            targetProject = conflictingProject;
            clearProjectContentsForOverwrite(targetProject);
            targetProject.setDescription(normalizeOptionalText(snapshot.getProject().getDescription()));
            targetProject.setOwnerEmail(normalizeOptionalText(snapshot.getProject().getOwnerEmail()));
            targetProject.setArchived(snapshot.getProject().isArchived());
            targetProject.setArchivedAt(snapshot.getProject().isArchived() ? snapshot.getProject().getArchivedAt() : null);
            targetProject = projectRepository.save(targetProject);
            outcome = "OVERWRITTEN";
        } else {
            String finalName = conflictDetected
                    ? generateUniqueDuplicateName(requestedName)
                    : requestedName;
            targetProject = new Project(
                    finalName,
                    normalizeOptionalText(snapshot.getProject().getDescription()),
                    normalizeOptionalText(snapshot.getProject().getOwnerEmail())
            );
            targetProject.setArchived(snapshot.getProject().isArchived());
            if (snapshot.getProject().isArchived()) {
                targetProject.setArchivedAt(snapshot.getProject().getArchivedAt() != null
                        ? snapshot.getProject().getArchivedAt()
                        : now);
            }
            targetProject = projectRepository.save(targetProject);
            outcome = conflictDetected ? "DUPLICATED" : "CREATED";
        }

        ImportCounts counts = populateProjectFromSnapshot(targetProject, snapshot);

        if (auditLogService != null) {
            AuditAction action = "OVERWRITTEN".equals(outcome) ? AuditAction.UPDATE : AuditAction.CREATE;
            auditLogService.record(
                    "Project",
                    targetProject.getId(),
                    action,
                    "Imported project snapshot outcome=" + outcome
                            + ", strategy=" + strategy
                            + ", name='" + targetProject.getName() + "'"
                            + ", labels=" + counts.labels
                            + ", sprints=" + counts.sprints
                            + ", tasks=" + counts.tasks
                            + ", comments=" + counts.comments
            );
        }

        return new ProjectImportResponse(
                targetProject.getId(),
                targetProject.getName(),
                strategy,
                outcome,
                conflictDetected,
                counts.labels,
                counts.sprints,
                counts.tasks,
                counts.comments,
                now
        );
    }

    private ImportCounts populateProjectFromSnapshot(Project targetProject, ProjectSnapshotResponse snapshot) {
        Map<String, Label> labelsByNameLower = new LinkedHashMap<>();
        int labelCount = 0;
        if (snapshot.getLabels() != null) {
            for (LabelSnapshotDto labelDto : snapshot.getLabels()) {
                String normalizedName = labelDto.getName().trim();
                String key = normalizedName.toLowerCase();
                if (!labelsByNameLower.containsKey(key)) {
                    Label label = new Label(targetProject, normalizedName, labelDto.getColor().trim().toUpperCase());
                    Label saved = labelRepository.save(label);
                    if (targetProject.getLabels() != null) {
                        targetProject.getLabels().add(saved);
                    }
                    labelsByNameLower.put(key, saved);
                    labelCount++;
                }
            }
        }

        Map<Long, Sprint> sprintsByOriginalId = new HashMap<>();
        int sprintCount = 0;
        if (snapshot.getSprints() != null) {
            for (SprintSnapshotDto sprintDto : snapshot.getSprints()) {
                SprintStatus status = sprintDto.getStatus() != null ? sprintDto.getStatus() : SprintStatus.PLANNED;
                Sprint sprint = new Sprint(
                        targetProject,
                        sprintDto.getName().trim(),
                        normalizeOptionalText(sprintDto.getGoal()),
                        status,
                        sprintDto.getStartDate(),
                        sprintDto.getEndDate()
                );
                if (status == SprintStatus.COMPLETED) {
                    sprint.setCompletedAt(sprintDto.getCompletedAt() != null
                            ? sprintDto.getCompletedAt()
                            : LocalDateTime.now());
                }
                Sprint saved = sprintRepository.save(sprint);
                if (targetProject.getSprints() != null) {
                    targetProject.getSprints().add(saved);
                }
                if (sprintDto.getOriginalId() != null) {
                    sprintsByOriginalId.put(sprintDto.getOriginalId(), saved);
                }
                sprintCount++;
            }
        }

        Map<Long, Task> tasksByOriginalId = new HashMap<>();
        List<Task> createdTasks = new ArrayList<>();
        List<TaskSnapshotDto> taskDtos = snapshot.getTasks() != null ? snapshot.getTasks() : Collections.emptyList();
        int taskCount = 0;
        int commentCount = 0;

        for (TaskSnapshotDto taskDto : taskDtos) {
            TaskStatus status = taskDto.getStatus() != null ? taskDto.getStatus() : TaskStatus.TODO;
            TaskPriority priority = taskDto.getPriority() != null ? taskDto.getPriority() : TaskPriority.MEDIUM;
            Task task = new Task(
                    targetProject,
                    taskDto.getTitle().trim(),
                    normalizeOptionalText(taskDto.getDescription()),
                    status,
                    priority,
                    taskDto.getDueDate(),
                    normalizeOptionalText(taskDto.getAssigneeEmail())
            );
            task.setEstimatedHours(taskDto.getEstimatedHours());
            task.setResolutionComment(normalizeOptionalText(taskDto.getResolutionComment()));
            if (taskDto.getCreatedAt() != null) {
                task.setCreatedAt(taskDto.getCreatedAt());
            }
            if (taskDto.getStartedAt() != null) {
                task.setStartedAt(taskDto.getStartedAt());
            }
            if (taskDto.getResolvedAt() != null) {
                task.setResolvedAt(taskDto.getResolvedAt());
            }
            if (taskDto.getSprintOriginalId() != null) {
                Sprint sprint = sprintsByOriginalId.get(taskDto.getSprintOriginalId());
                if (sprint != null) {
                    task.setSprint(sprint);
                    if (sprint.getTasks() != null) {
                        sprint.getTasks().add(task);
                    }
                }
            }
            if (taskDto.getChecklistItems() != null && !taskDto.getChecklistItems().isEmpty()) {
                List<TaskChecklistItem> checklist = new ArrayList<>();
                for (TaskChecklistItemDto itemDto : taskDto.getChecklistItems()) {
                    checklist.add(new TaskChecklistItem(itemDto.getTitle().trim(), itemDto.isCompleted()));
                }
                task.setChecklistItems(checklist);
            }
            if (taskDto.getLabelNames() != null && !taskDto.getLabelNames().isEmpty()) {
                Set<Label> taskLabels = new LinkedHashSet<>();
                for (String labelName : taskDto.getLabelNames()) {
                    if (labelName != null && !labelName.trim().isEmpty()) {
                        Label label = labelsByNameLower.get(labelName.trim().toLowerCase());
                        if (label != null) {
                            taskLabels.add(label);
                            if (label.getTasks() != null) {
                                label.getTasks().add(task);
                            }
                        }
                    }
                }
                task.setLabels(taskLabels);
            }

            Task savedTask = taskRepository.save(task);
            if (targetProject.getTasks() != null) {
                targetProject.getTasks().add(savedTask);
            }
            if (taskDto.getOriginalId() != null) {
                tasksByOriginalId.put(taskDto.getOriginalId(), savedTask);
            }
            createdTasks.add(savedTask);
            taskCount++;

            if (taskDto.getComments() != null) {
                for (TaskCommentSnapshotDto commentDto : taskDto.getComments()) {
                    String authorEmail = commentDto.getAuthorEmail().trim();
                    String authorName = normalizeOptionalText(commentDto.getAuthorName());
                    if (authorName == null) {
                        authorName = authorEmail;
                    }
                    TaskComment comment = new TaskComment(
                            savedTask,
                            authorEmail,
                            authorName,
                            commentDto.getContent().trim(),
                            commentDto.getMentionedEmails()
                    );
                    if (commentDto.getCreatedAt() != null) {
                        comment.setCreatedAt(commentDto.getCreatedAt());
                    }
                    if (commentDto.getUpdatedAt() != null) {
                        comment.setUpdatedAt(commentDto.getUpdatedAt());
                    }
                    TaskComment savedComment = taskCommentRepository.save(comment);
                    if (savedTask.getComments() != null) {
                        savedTask.getComments().add(savedComment);
                    }
                    commentCount++;
                }
            }
        }

        for (int i = 0; i < taskDtos.size(); i++) {
            TaskSnapshotDto dto = taskDtos.get(i);
            Task task = createdTasks.get(i);
            boolean modified = false;

            if (dto.getParentTaskOriginalId() != null) {
                Task parent = tasksByOriginalId.get(dto.getParentTaskOriginalId());
                if (parent != null && !Objects.equals(parent.getId(), task.getId())) {
                    task.setParentTask(parent);
                    if (parent.getSubtasks() != null) {
                        parent.getSubtasks().add(task);
                    }
                    modified = true;
                }
            }
            if (dto.getBlockerTaskOriginalIds() != null && !dto.getBlockerTaskOriginalIds().isEmpty()) {
                for (Long blockerOrigId : dto.getBlockerTaskOriginalIds()) {
                    Task blocker = tasksByOriginalId.get(blockerOrigId);
                    if (blocker != null && !Objects.equals(blocker.getId(), task.getId())) {
                        task.getBlockedBy().add(blocker);
                        if (blocker.getBlocking() != null) {
                            blocker.getBlocking().add(task);
                        }
                        modified = true;
                    }
                }
            }
            if (modified) {
                taskRepository.save(task);
            }
        }

        return new ImportCounts(labelCount, sprintCount, taskCount, commentCount);
    }

    private void clearProjectContentsForOverwrite(Project project) {
        List<Task> existingTasks = project.getTasks() != null ? new ArrayList<>(project.getTasks()) : new ArrayList<>();
        List<Sprint> existingSprints = project.getSprints() != null ? new ArrayList<>(project.getSprints()) : new ArrayList<>();
        List<Label> existingLabels = project.getLabels() != null ? new ArrayList<>(project.getLabels()) : new ArrayList<>();

        for (Task task : existingTasks) {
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
                for (Task blocked : new ArrayList<>(task.getBlocking())) {
                    if (blocked.getBlockedBy() != null) {
                        blocked.getBlockedBy().removeIf(b -> Objects.equals(b.getId(), task.getId()));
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
        for (Sprint sprint : existingSprints) {
            if (sprint.getTasks() != null) {
                sprint.getTasks().clear();
            }
        }
        for (Label label : existingLabels) {
            if (label.getTasks() != null) {
                label.getTasks().clear();
            }
        }
        if (project.getTasks() != null) {
            project.getTasks().clear();
        }
        if (project.getSprints() != null) {
            project.getSprints().clear();
        }
        if (project.getLabels() != null) {
            project.getLabels().clear();
        }
        projectRepository.saveAndFlush(project);
    }

    private void validateSnapshot(ProjectSnapshotResponse snapshot) {
        if (snapshot.getProject() == null) {
            throw new IllegalArgumentException("Project snapshot data is required");
        }
        if (!hasText(snapshot.getProject().getName())) {
            throw new IllegalArgumentException("Project name is required in snapshot");
        }
        if (snapshot.getProject().getName().trim().length() > MAX_PROJECT_NAME_LENGTH) {
            throw new IllegalArgumentException("Project name must not exceed " + MAX_PROJECT_NAME_LENGTH + " characters");
        }

        if (snapshot.getLabels() != null) {
            for (LabelSnapshotDto label : snapshot.getLabels()) {
                if (label == null || !hasText(label.getName())) {
                    throw new IllegalArgumentException("Label name is required in snapshot");
                }
                if (label.getColor() == null || !HEX_COLOR_PATTERN.matcher(label.getColor().trim()).matches()) {
                    throw new IllegalArgumentException("Label color must be a valid 6-digit hex color code");
                }
            }
        }

        Set<Long> sprintOrigIds = new HashSet<>();
        if (snapshot.getSprints() != null) {
            for (SprintSnapshotDto sprint : snapshot.getSprints()) {
                if (sprint == null || !hasText(sprint.getName())) {
                    throw new IllegalArgumentException("Sprint name is required in snapshot");
                }
                if (sprint.getStartDate() == null || sprint.getEndDate() == null) {
                    throw new IllegalArgumentException("Sprint startDate and endDate are required in snapshot");
                }
                if (sprint.getEndDate().isBefore(sprint.getStartDate())) {
                    throw new IllegalArgumentException("Sprint endDate must not be before startDate");
                }
                if (sprint.getOriginalId() != null) {
                    sprintOrigIds.add(sprint.getOriginalId());
                }
            }
        }

        Map<Long, TaskSnapshotDto> taskByOrigId = new HashMap<>();
        if (snapshot.getTasks() != null) {
            for (TaskSnapshotDto task : snapshot.getTasks()) {
                if (task == null || !hasText(task.getTitle())) {
                    throw new IllegalArgumentException("Task title is required in snapshot");
                }
                if (task.getEstimatedHours() != null
                        && (!Double.isFinite(task.getEstimatedHours()) || task.getEstimatedHours() <= 0.0)) {
                    throw new IllegalArgumentException("Task estimatedHours must be greater than 0");
                }
                if (task.getChecklistItems() != null) {
                    for (TaskChecklistItemDto item : task.getChecklistItems()) {
                        if (item == null || !hasText(item.getTitle())) {
                            throw new IllegalArgumentException("Checklist item title is required");
                        }
                        if (item.getTitle().trim().length() > MAX_CHECKLIST_ITEM_LENGTH) {
                            throw new IllegalArgumentException("Checklist item title exceeds max length");
                        }
                    }
                }
                if (task.getComments() != null) {
                    for (TaskCommentSnapshotDto comment : task.getComments()) {
                        if (comment == null || !hasText(comment.getAuthorEmail()) || !hasText(comment.getContent())) {
                            throw new IllegalArgumentException("Comment authorEmail and content are required in snapshot");
                        }
                    }
                }
                if (task.getOriginalId() != null) {
                    taskByOrigId.put(task.getOriginalId(), task);
                }
            }

            for (TaskSnapshotDto task : snapshot.getTasks()) {
                if (task.getSprintOriginalId() != null && !sprintOrigIds.contains(task.getSprintOriginalId())) {
                    throw new IllegalArgumentException(
                            "Task references unknown sprintOriginalId: " + task.getSprintOriginalId());
                }
                if (task.getParentTaskOriginalId() != null) {
                    if (Objects.equals(task.getOriginalId(), task.getParentTaskOriginalId())) {
                        throw new IllegalArgumentException("A task cannot be its own parent in snapshot");
                    }
                    if (!taskByOrigId.containsKey(task.getParentTaskOriginalId())) {
                        throw new IllegalArgumentException(
                                "Task references unknown parentTaskOriginalId: " + task.getParentTaskOriginalId());
                    }
                    validateNoParentCycle(task, taskByOrigId);
                }
                if (task.getBlockerTaskOriginalIds() != null) {
                    for (Long blockerId : task.getBlockerTaskOriginalIds()) {
                        if (Objects.equals(task.getOriginalId(), blockerId)) {
                            throw new IllegalArgumentException("A task cannot block itself in snapshot");
                        }
                        if (!taskByOrigId.containsKey(blockerId)) {
                            throw new IllegalArgumentException(
                                    "Task references unknown blockerTaskOriginalId: " + blockerId);
                        }
                    }
                    validateNoBlockerCycle(task, taskByOrigId);
                }
            }
        }
    }

    private void validateNoParentCycle(TaskSnapshotDto start, Map<Long, TaskSnapshotDto> taskByOrigId) {
        Set<Long> visited = new HashSet<>();
        if (start.getOriginalId() != null) {
            visited.add(start.getOriginalId());
        }
        Long currentParentId = start.getParentTaskOriginalId();
        while (currentParentId != null) {
            if (!visited.add(currentParentId)) {
                throw new IllegalArgumentException("Circular parent-child task hierarchy detected in snapshot");
            }
            TaskSnapshotDto parent = taskByOrigId.get(currentParentId);
            currentParentId = parent != null ? parent.getParentTaskOriginalId() : null;
        }
    }

    private void validateNoBlockerCycle(TaskSnapshotDto start, Map<Long, TaskSnapshotDto> taskByOrigId) {
        if (start.getOriginalId() == null) {
            return;
        }
        Set<Long> visited = new HashSet<>();
        Queue<Long> queue = new ArrayDeque<>();
        if (start.getBlockerTaskOriginalIds() != null) {
            queue.addAll(start.getBlockerTaskOriginalIds());
        }
        while (!queue.isEmpty()) {
            Long currentId = queue.poll();
            if (Objects.equals(currentId, start.getOriginalId())) {
                throw new IllegalArgumentException("Circular task blocker dependency detected in snapshot");
            }
            if (visited.add(currentId)) {
                TaskSnapshotDto blocker = taskByOrigId.get(currentId);
                if (blocker != null && blocker.getBlockerTaskOriginalIds() != null) {
                    queue.addAll(blocker.getBlockerTaskOriginalIds());
                }
            }
        }
    }

    private Project findExistingNonDeletedProjectByName(String name) {
        List<Project> allProjects = projectRepository.findAll();
        if (allProjects == null) {
            return null;
        }
        for (Project project : allProjects) {
            if (project != null && !project.isDeleted() && project.getName() != null
                    && project.getName().trim().equalsIgnoreCase(name)) {
                return project;
            }
        }
        return null;
    }

    private String generateUniqueDuplicateName(String baseName) {
        Set<String> existingNamesLower = new HashSet<>();
        List<Project> allProjects = projectRepository.findAll();
        if (allProjects != null) {
            for (Project project : allProjects) {
                if (project != null && !project.isDeleted() && project.getName() != null) {
                    existingNamesLower.add(project.getName().trim().toLowerCase());
                }
            }
        }

        String suffix = " (Copy)";
        String candidate = buildTruncatedName(baseName, suffix);
        if (!existingNamesLower.contains(candidate.toLowerCase())) {
            return candidate;
        }
        int counter = 2;
        while (true) {
            String numberedSuffix = " (Copy " + counter + ")";
            candidate = buildTruncatedName(baseName, numberedSuffix);
            if (!existingNamesLower.contains(candidate.toLowerCase())) {
                return candidate;
            }
            counter++;
        }
    }

    private String buildTruncatedName(String baseName, String suffix) {
        int maxBaseLength = MAX_PROJECT_NAME_LENGTH - suffix.length();
        String trimmedBase = baseName.trim();
        if (trimmedBase.length() > maxBaseLength) {
            trimmedBase = trimmedBase.substring(0, maxBaseLength).trim();
        }
        return trimmedBase + suffix;
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private String normalizeOptionalText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static final class ImportCounts {
        private final int labels;
        private final int sprints;
        private final int tasks;
        private final int comments;

        private ImportCounts(int labels, int sprints, int tasks, int comments) {
            this.labels = labels;
            this.sprints = sprints;
            this.tasks = tasks;
            this.comments = comments;
        }
    }
}
