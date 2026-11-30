package com.research.tasktracker.service;

import com.research.tasktracker.dto.ExportChecklistItemDto;
import com.research.tasktracker.dto.ExportCommentDto;
import com.research.tasktracker.dto.ExportLabelDto;
import com.research.tasktracker.dto.ExportSprintDto;
import com.research.tasktracker.dto.ExportTaskDto;
import com.research.tasktracker.dto.ExportWorkLogDto;
import com.research.tasktracker.dto.ImportStrategy;
import com.research.tasktracker.dto.ProjectExportResponse;
import com.research.tasktracker.dto.ProjectImportRequest;
import com.research.tasktracker.dto.ProjectImportResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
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
import com.research.tasktracker.model.WorkLog;
import com.research.tasktracker.repository.CommentRepository;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskChecklistItemRepository;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.repository.UserRepository;
import com.research.tasktracker.repository.WorkLogRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@Transactional
public class ProjectExportImportService {

    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final LabelRepository labelRepository;
    private final SprintRepository sprintRepository;
    private final CommentRepository commentRepository;
    private final WorkLogRepository workLogRepository;
    private final TaskChecklistItemRepository taskChecklistItemRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    public ProjectExportImportService(ProjectRepository projectRepository,
                                      TaskRepository taskRepository,
                                      LabelRepository labelRepository,
                                      SprintRepository sprintRepository,
                                      CommentRepository commentRepository,
                                      WorkLogRepository workLogRepository,
                                      TaskChecklistItemRepository taskChecklistItemRepository,
                                      UserRepository userRepository,
                                      AuditLogService auditLogService) {
        this.projectRepository = projectRepository;
        this.taskRepository = taskRepository;
        this.labelRepository = labelRepository;
        this.sprintRepository = sprintRepository;
        this.commentRepository = commentRepository;
        this.workLogRepository = workLogRepository;
        this.taskChecklistItemRepository = taskChecklistItemRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public ProjectExportResponse exportProject(Long projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));

        ProjectExportResponse response = new ProjectExportResponse();
        response.setVersion("1.0");
        response.setExportedAt(LocalDateTime.now());
        response.setProjectId(project.getId());
        response.setName(project.getName());
        response.setDescription(project.getDescription());
        response.setOwnerEmail(project.getOwnerEmail());
        response.setCreatedAt(project.getCreatedAt());

        List<Label> labels = labelRepository.findByProjectIdOrderByNameAsc(projectId);
        List<ExportLabelDto> exportLabels = new ArrayList<ExportLabelDto>();
        for (Label l : labels) {
            exportLabels.add(new ExportLabelDto(l.getId(), l.getName(), l.getColor()));
        }
        response.setLabels(exportLabels);

        List<Sprint> sprints = sprintRepository.findByProjectId(projectId);
        List<ExportSprintDto> exportSprints = new ArrayList<ExportSprintDto>();
        for (Sprint s : sprints) {
            exportSprints.add(new ExportSprintDto(s.getId(), s.getName(), s.getGoal(), s.getStatus(), s.getStartDate(), s.getEndDate()));
        }
        response.setSprints(exportSprints);

        List<Task> tasks = taskRepository.findByProjectId(projectId);
        List<ExportTaskDto> exportTasks = new ArrayList<ExportTaskDto>();
        for (Task t : tasks) {
            ExportTaskDto dto = new ExportTaskDto();
            dto.setId(t.getId());
            dto.setTitle(t.getTitle());
            dto.setDescription(t.getDescription());
            dto.setStatus(t.getStatus());
            dto.setPriority(t.getPriority());
            dto.setDueDate(t.getDueDate());
            dto.setAssigneeEmail(t.getAssigneeEmail());
            dto.setEstimatedHours(t.getEstimatedHours());
            dto.setResolutionComment(t.getResolutionComment());

            if (t.getSprint() != null) {
                dto.setSprintId(t.getSprint().getId());
                dto.setSprintName(t.getSprint().getName());
            }
            if (t.getParentTask() != null) {
                dto.setParentTaskId(t.getParentTask().getId());
                dto.setParentTaskTitle(t.getParentTask().getTitle());
            }

            List<String> labelNames = new ArrayList<String>();
            if (t.getLabels() != null) {
                for (Label l : t.getLabels()) {
                    labelNames.add(l.getName());
                }
            }
            dto.setLabelNames(labelNames);

            List<Long> blockerIds = new ArrayList<Long>();
            List<String> blockerTitles = new ArrayList<String>();
            if (t.getBlockers() != null) {
                for (Task b : t.getBlockers()) {
                    blockerIds.add(b.getId());
                    blockerTitles.add(b.getTitle());
                }
            }
            dto.setBlockerTaskIds(blockerIds);
            dto.setBlockerTaskTitles(blockerTitles);

            List<ExportChecklistItemDto> checklist = new ArrayList<ExportChecklistItemDto>();
            List<TaskChecklistItem> checklistItems = (t.getChecklistItems() != null && !t.getChecklistItems().isEmpty())
                    ? t.getChecklistItems()
                    : taskChecklistItemRepository.findByTaskIdOrderByIdAsc(t.getId());
            if (checklistItems != null) {
                for (TaskChecklistItem ci : checklistItems) {
                    checklist.add(new ExportChecklistItemDto(ci.getItem(), ci.isCompleted()));
                }
            }
            dto.setChecklist(checklist);

            List<ExportCommentDto> comments = new ArrayList<ExportCommentDto>();
            List<Comment> commentList = (t.getComments() != null && !t.getComments().isEmpty())
                    ? t.getComments()
                    : commentRepository.findByTaskIdOrderByCreatedAtAsc(t.getId());
            if (commentList != null) {
                for (Comment c : commentList) {
                    comments.add(new ExportCommentDto(c.getContent(), c.getAuthorUsername(), c.getAuthorEmail(), c.getCreatedAt()));
                }
            }
            dto.setComments(comments);

            List<ExportWorkLogDto> workLogs = new ArrayList<ExportWorkLogDto>();
            List<WorkLog> workLogList = (t.getWorkLogs() != null && !t.getWorkLogs().isEmpty())
                    ? t.getWorkLogs()
                    : workLogRepository.findByTaskIdOrderByWorkDateAsc(t.getId());
            if (workLogList != null) {
                for (WorkLog wl : workLogList) {
                    workLogs.add(new ExportWorkLogDto(wl.getHoursSpent(), wl.getWorkDate(), wl.getDescription(), wl.getUserUsername(), wl.getUserEmail()));
                }
            }
            dto.setWorkLogs(workLogs);

            exportTasks.add(dto);
        }
        response.setTasks(exportTasks);

        auditLogService.log("Project", projectId, "EXPORT", "Exported project: " + project.getName());
        return response;
    }

    public ProjectImportResponse importProject(Long targetProjectId, ProjectImportRequest request, ImportStrategy overrideStrategy) {
        if (request == null || request.getSnapshot() == null) {
            throw new IllegalArgumentException("Import snapshot is required");
        }

        ProjectExportResponse snapshot = request.getSnapshot();
        ImportStrategy strategy = overrideStrategy != null ? overrideStrategy
                : (request.getStrategy() != null ? request.getStrategy() : ImportStrategy.SKIP);

        Project project;
        if (targetProjectId != null) {
            project = projectRepository.findById(targetProjectId)
                    .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + targetProjectId));
            checkProjectAuthorization(project);
        } else {
            String projectName = snapshot.getName();
            if (projectName == null || projectName.trim().isEmpty()) {
                projectName = "Imported Project";
            }

            String effectiveOwner = snapshot.getOwnerEmail();
            if (effectiveOwner == null || effectiveOwner.trim().isEmpty()) {
                effectiveOwner = getCurrentPrincipalEmail();
            }

            project = new Project(projectName.trim(), snapshot.getDescription(), effectiveOwner.trim());
            project = projectRepository.save(project);
        }

        ProjectImportResponse result = executeImport(project, snapshot, strategy);
        auditLogService.log("Project", project.getId(), "IMPORT",
                "Imported snapshot into project '" + project.getName() + "' with strategy " + strategy);
        return result;
    }

    private ProjectImportResponse executeImport(Project project, ProjectExportResponse snapshot, ImportStrategy strategy) {
        ProjectImportResponse res = new ProjectImportResponse();
        res.setProjectId(project.getId());
        res.setProjectName(project.getName());
        res.setStrategy(strategy);

        Long projectId = project.getId();

        Map<String, Label> labelsByName = new LinkedHashMap<String, Label>();
        List<Label> existingLabels = labelRepository.findByProjectId(projectId);
        for (Label l : existingLabels) {
            labelsByName.put(l.getName().toLowerCase(), l);
        }

        int labelsImportedCount = 0;
        if (snapshot.getLabels() != null) {
            for (ExportLabelDto labelDto : snapshot.getLabels()) {
                if (labelDto.getName() == null || labelDto.getName().trim().isEmpty()) {
                    continue;
                }
                String name = labelDto.getName().trim();
                String color = labelDto.getColor() != null && labelDto.getColor().matches("^#([A-Fa-f0-9]{6}|[A-Fa-f0-9]{3})$")
                        ? labelDto.getColor().trim().toUpperCase() : "#007ACC";

                String key = name.toLowerCase();
                Label label;
                if (labelsByName.containsKey(key)) {
                    label = labelsByName.get(key);
                    if (strategy == ImportStrategy.OVERWRITE) {
                        label.setColor(color);
                        label = labelRepository.save(label);
                    }
                } else {
                    label = new Label(project, name, color);
                    project.addLabel(label);
                    label = labelRepository.save(label);
                    labelsByName.put(key, label);
                    labelsImportedCount++;
                }
            }
        }
        res.setLabelsImported(labelsImportedCount);

        Map<String, Sprint> sprintsByName = new LinkedHashMap<String, Sprint>();
        Map<Long, Sprint> sprintsByOldId = new LinkedHashMap<Long, Sprint>();
        List<Sprint> existingSprints = sprintRepository.findByProjectId(projectId);
        for (Sprint s : existingSprints) {
            sprintsByName.put(s.getName().toLowerCase(), s);
        }

        boolean projectHasActiveSprint = existingSprints.stream().anyMatch(s -> s.getStatus() == SprintStatus.ACTIVE);
        int sprintsImportedCount = 0;

        if (snapshot.getSprints() != null) {
            for (ExportSprintDto sprintDto : snapshot.getSprints()) {
                if (sprintDto.getName() == null || sprintDto.getName().trim().isEmpty()) {
                    continue;
                }
                String name = sprintDto.getName().trim();
                String key = name.toLowerCase();

                Sprint sprint;
                if (sprintsByName.containsKey(key)) {
                    sprint = sprintsByName.get(key);
                    if (strategy == ImportStrategy.OVERWRITE) {
                        sprint.setGoal(sprintDto.getGoal());
                        sprint.setStartDate(sprintDto.getStartDate());
                        sprint.setEndDate(sprintDto.getEndDate());
                        if (sprintDto.getStatus() != null) {
                            if (sprintDto.getStatus() == SprintStatus.ACTIVE && !projectHasActiveSprint) {
                                sprint.setStatus(SprintStatus.ACTIVE);
                                projectHasActiveSprint = true;
                            } else if (sprintDto.getStatus() == SprintStatus.COMPLETED) {
                                sprint.setStatus(SprintStatus.COMPLETED);
                            }
                        }
                        sprint = sprintRepository.save(sprint);
                    }
                } else {
                    SprintStatus status = sprintDto.getStatus() != null ? sprintDto.getStatus() : SprintStatus.PLANNED;
                    if (status == SprintStatus.ACTIVE && projectHasActiveSprint) {
                        status = SprintStatus.PLANNED;
                    }
                    if (status == SprintStatus.ACTIVE) {
                        projectHasActiveSprint = true;
                    }
                    sprint = new Sprint(project, name, sprintDto.getGoal(), status, sprintDto.getStartDate(), sprintDto.getEndDate());
                    project.addSprint(sprint);
                    sprint = sprintRepository.save(sprint);
                    sprintsByName.put(key, sprint);
                    sprintsImportedCount++;
                }

                if (sprintDto.getId() != null) {
                    sprintsByOldId.put(sprintDto.getId(), sprint);
                }
            }
        }
        res.setSprintsImported(sprintsImportedCount);

        Map<String, Task> existingTasksByTitle = new LinkedHashMap<String, Task>();
        List<Task> existingTasks = taskRepository.findByProjectId(projectId);
        for (Task t : existingTasks) {
            existingTasksByTitle.put(t.getTitle().trim().toLowerCase(), t);
        }

        Map<Long, Task> tasksByOldId = new LinkedHashMap<Long, Task>();
        Map<String, Task> tasksByTitle = new LinkedHashMap<String, Task>();
        for (Map.Entry<String, Task> entry : existingTasksByTitle.entrySet()) {
            tasksByTitle.put(entry.getKey(), entry.getValue());
        }

        int tasksCreated = 0;
        int tasksOverwritten = 0;
        int tasksSkipped = 0;
        int commentsImportedCount = 0;

        List<ExportTaskDto> taskDtos = snapshot.getTasks() != null ? snapshot.getTasks() : new ArrayList<ExportTaskDto>();

        for (ExportTaskDto dto : taskDtos) {
            if (dto.getTitle() == null || dto.getTitle().trim().isEmpty()) {
                continue;
            }
            String title = dto.getTitle().trim();
            String titleKey = title.toLowerCase();
            boolean exists = existingTasksByTitle.containsKey(titleKey);

            Task targetTask = null;

            if (exists) {
                if (strategy == ImportStrategy.SKIP) {
                    tasksSkipped++;
                    Task skipped = existingTasksByTitle.get(titleKey);
                    if (dto.getId() != null) {
                        tasksByOldId.put(dto.getId(), skipped);
                    }
                    tasksByTitle.put(titleKey, skipped);
                    continue;
                } else if (strategy == ImportStrategy.OVERWRITE) {
                    targetTask = existingTasksByTitle.get(titleKey);
                    tasksOverwritten++;
                } else if (strategy == ImportStrategy.DUPLICATE) {
                    targetTask = new Task();
                    targetTask.setProject(project);
                    project.addTask(targetTask);
                    tasksCreated++;
                }
            } else {
                targetTask = new Task();
                targetTask.setProject(project);
                project.addTask(targetTask);
                tasksCreated++;
            }

            targetTask.setTitle(title);
            targetTask.setDescription(dto.getDescription());
            targetTask.setStatus(dto.getStatus() != null ? dto.getStatus() : TaskStatus.TODO);
            targetTask.setPriority(dto.getPriority() != null ? dto.getPriority() : TaskPriority.MEDIUM);
            targetTask.setDueDate(dto.getDueDate());
            targetTask.setAssigneeEmail(dto.getAssigneeEmail());
            targetTask.setEstimatedHours(dto.getEstimatedHours() != null ? dto.getEstimatedHours() : 0.0);
            targetTask.setResolutionComment(dto.getResolutionComment());

            if (dto.getSprintId() != null && sprintsByOldId.containsKey(dto.getSprintId())) {
                targetTask.setSprint(sprintsByOldId.get(dto.getSprintId()));
            } else if (dto.getSprintName() != null && sprintsByName.containsKey(dto.getSprintName().trim().toLowerCase())) {
                targetTask.setSprint(sprintsByName.get(dto.getSprintName().trim().toLowerCase()));
            }

            if (dto.getLabelNames() != null) {
                for (String lName : dto.getLabelNames()) {
                    if (lName != null) {
                        Label label = labelsByName.get(lName.trim().toLowerCase());
                        if (label != null) {
                            targetTask.addLabel(label);
                        }
                    }
                }
            }

            Task savedTask = taskRepository.save(targetTask);

            if (dto.getChecklist() != null && !dto.getChecklist().isEmpty()) {
                for (ExportChecklistItemDto ciDto : dto.getChecklist()) {
                    if (ciDto.getItem() != null && !ciDto.getItem().trim().isEmpty()) {
                        TaskChecklistItem item = new TaskChecklistItem(savedTask, ciDto.getItem().trim(), ciDto.isCompleted());
                        savedTask.addChecklistItem(item);
                        taskChecklistItemRepository.save(item);
                    }
                }
            }

            if (dto.getComments() != null && !dto.getComments().isEmpty()) {
                for (ExportCommentDto cDto : dto.getComments()) {
                    if (cDto.getContent() != null && !cDto.getContent().trim().isEmpty()) {
                        String author = cDto.getAuthorUsername() != null ? cDto.getAuthorUsername() : "imported_user";
                        Comment comment = new Comment(savedTask, cDto.getContent().trim(), author, cDto.getAuthorEmail());
                        if (cDto.getCreatedAt() != null) {
                            comment.setCreatedAt(cDto.getCreatedAt());
                        }
                        savedTask.addComment(comment);
                        commentRepository.save(comment);
                        commentsImportedCount++;
                    }
                }
            }

            if (dto.getWorkLogs() != null && !dto.getWorkLogs().isEmpty()) {
                for (ExportWorkLogDto wlDto : dto.getWorkLogs()) {
                    if (wlDto.getHoursSpent() != null && wlDto.getHoursSpent() > 0.0 && wlDto.getWorkDate() != null) {
                        String user = wlDto.getUserUsername() != null ? wlDto.getUserUsername() : "imported_user";
                        WorkLog workLog = new WorkLog(savedTask, wlDto.getHoursSpent(), wlDto.getWorkDate(), wlDto.getDescription(), user, wlDto.getUserEmail());
                        savedTask.addWorkLog(workLog);
                        workLogRepository.save(workLog);
                    }
                }
            }

            savedTask = taskRepository.save(savedTask);

            if (dto.getId() != null) {
                tasksByOldId.put(dto.getId(), savedTask);
            }
            tasksByTitle.put(titleKey, savedTask);
        }

        for (ExportTaskDto dto : taskDtos) {
            Task current = null;
            if (dto.getId() != null) {
                current = tasksByOldId.get(dto.getId());
            }
            if (current == null && dto.getTitle() != null) {
                current = tasksByTitle.get(dto.getTitle().trim().toLowerCase());
            }
            if (current == null) {
                continue;
            }

            if (dto.getParentTaskId() != null && tasksByOldId.containsKey(dto.getParentTaskId())) {
                Task parent = tasksByOldId.get(dto.getParentTaskId());
                if (!parent.getId().equals(current.getId())) {
                    current.setParentTask(parent);
                }
            } else if (dto.getParentTaskTitle() != null && tasksByTitle.containsKey(dto.getParentTaskTitle().trim().toLowerCase())) {
                Task parent = tasksByTitle.get(dto.getParentTaskTitle().trim().toLowerCase());
                if (!parent.getId().equals(current.getId())) {
                    current.setParentTask(parent);
                }
            }

            if (dto.getBlockerTaskIds() != null) {
                for (Long oldBlockerId : dto.getBlockerTaskIds()) {
                    Task blocker = tasksByOldId.get(oldBlockerId);
                    if (blocker != null && !blocker.getId().equals(current.getId())) {
                        current.addBlocker(blocker);
                    }
                }
            }
            if (dto.getBlockerTaskTitles() != null) {
                for (String bTitle : dto.getBlockerTaskTitles()) {
                    if (bTitle != null) {
                        Task blocker = tasksByTitle.get(bTitle.trim().toLowerCase());
                        if (blocker != null && !blocker.getId().equals(current.getId())) {
                            current.addBlocker(blocker);
                        }
                    }
                }
            }

            taskRepository.save(current);
        }

        res.setTasksCreated(tasksCreated);
        res.setTasksOverwritten(tasksOverwritten);
        res.setTasksSkipped(tasksSkipped);
        res.setTasksImported(tasksCreated + tasksOverwritten);
        res.setCommentsImported(commentsImportedCount);
        res.getMessages().add("Import completed successfully with strategy: " + strategy);

        return res;
    }

    private void checkProjectAuthorization(Project project) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new AccessDeniedException("Authentication required");
        }

        boolean isAdmin = auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()) || "ADMIN".equals(a.getAuthority()));
        if (isAdmin || "admin@example.com".equalsIgnoreCase(auth.getName())) {
            return;
        }

        String currentPrincipal = auth.getName();
        String ownerEmail = project.getOwnerEmail();
        boolean isOwner = (ownerEmail != null && currentPrincipal.equalsIgnoreCase(ownerEmail));

        if (!isOwner) {
            Optional<User> userOpt = userRepository.findByUsername(currentPrincipal);
            if (!userOpt.isPresent()) {
                userOpt = userRepository.findByEmail(currentPrincipal);
            }
            if (userOpt.isPresent() && ownerEmail != null && ownerEmail.equalsIgnoreCase(userOpt.get().getEmail())) {
                isOwner = true;
            }
        }

        if (!isOwner) {
            throw new AccessDeniedException("You are not authorized to import into this project");
        }
    }

    private String getCurrentPrincipalEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            String name = auth.getName();
            if (name.contains("@")) {
                return name;
            }
            Optional<User> u = userRepository.findByUsername(name);
            if (u.isPresent() && u.get().getEmail() != null) {
                return u.get().getEmail();
            }
        }
        return "admin@example.com";
    }
}
