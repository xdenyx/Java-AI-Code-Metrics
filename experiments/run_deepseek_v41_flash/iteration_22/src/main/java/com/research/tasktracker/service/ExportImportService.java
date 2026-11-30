package com.research.tasktracker.service;

import com.research.tasktracker.dto.CommentData;
import com.research.tasktracker.dto.ImportProjectRequest;
import com.research.tasktracker.dto.ImportResult;
import com.research.tasktracker.dto.LabelData;
import com.research.tasktracker.dto.ProjectData;
import com.research.tasktracker.dto.ProjectSnapshot;
import com.research.tasktracker.dto.SprintData;
import com.research.tasktracker.dto.TaskData;
import com.research.tasktracker.exception.ForbiddenOperationException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.ConflictStrategy;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskComment;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskCommentRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@Transactional
public class ExportImportService {

    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final SprintRepository sprintRepository;
    private final LabelRepository labelRepository;
    private final TaskCommentRepository commentRepository;
    private final MembershipService membershipService;

    public ExportImportService(ProjectRepository projectRepository,
                               TaskRepository taskRepository,
                               SprintRepository sprintRepository,
                               LabelRepository labelRepository,
                               TaskCommentRepository commentRepository,
                               MembershipService membershipService) {
        this.projectRepository = projectRepository;
        this.taskRepository = taskRepository;
        this.sprintRepository = sprintRepository;
        this.labelRepository = labelRepository;
        this.commentRepository = commentRepository;
        this.membershipService = membershipService;
    }

    @Transactional(readOnly = true)
    public ProjectSnapshot exportProject(Long projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
        if (!isAdmin()) {
            membershipService.requireAccess(projectId);
        }

        ProjectSnapshot snapshot = new ProjectSnapshot();
        ProjectData projectData = new ProjectData();
        projectData.setId(project.getId());
        projectData.setName(project.getName());
        projectData.setDescription(project.getDescription());
        projectData.setCreatedAt(project.getCreatedAt());
        snapshot.setProject(projectData);

        List<LabelData> labelDataList = new ArrayList<>();
        for (Label label : labelRepository.findByProjectIdOrderByNameAsc(projectId)) {
            LabelData ld = new LabelData();
            ld.setId(label.getId());
            ld.setName(label.getName());
            ld.setColor(label.getColor());
            labelDataList.add(ld);
        }
        snapshot.setLabels(labelDataList);

        List<SprintData> sprintDataList = new ArrayList<>();
        for (Sprint sprint : sprintRepository.findByProjectIdOrderByIdAsc(projectId)) {
            SprintData sd = new SprintData();
            sd.setId(sprint.getId());
            sd.setName(sprint.getName());
            sd.setGoal(sprint.getGoal());
            sd.setStartDate(sprint.getStartDate());
            sd.setEndDate(sprint.getEndDate());
            sd.setStatus(sprint.getStatus());
            sprintDataList.add(sd);
        }
        snapshot.setSprints(sprintDataList);

        List<TaskData> taskDataList = new ArrayList<>();
        List<CommentData> commentDataList = new ArrayList<>();
        List<Task> tasks = taskRepository.findByProjectId(projectId);
        if (tasks != null) {
            for (Task task : tasks) {
                TaskData td = new TaskData();
                td.setId(task.getId());
                td.setTitle(task.getTitle());
                td.setDescription(task.getDescription());
                td.setStatus(task.getStatus());
                td.setPriority(task.getPriority());
                td.setDueDate(task.getDueDate());
                td.setAssigneeEmail(task.getAssigneeEmail());
                td.setEstimatedHours(task.getEstimatedHours());
                td.setResolutionComment(task.getResolutionComment());
                td.setCreatedAt(task.getCreatedAt());
                td.setCompletedAt(task.getCompletedAt());
                if (task.getSprint() != null) {
                    td.setSprintId(task.getSprint().getId());
                }
                if (task.getParentTask() != null) {
                    td.setParentId(task.getParentTask().getId());
                }
                List<Long> labelIds = new ArrayList<>();
                for (Label label : task.getLabels()) {
                    labelIds.add(label.getId());
                }
                td.setLabelIds(labelIds);
                List<Long> blockerIds = new ArrayList<>();
                for (Task blocker : task.getBlockers()) {
                    if (blocker.getId() != null) {
                        blockerIds.add(blocker.getId());
                    }
                }
                td.setBlockerIds(blockerIds);
                taskDataList.add(td);

                for (TaskComment comment : commentRepository.findByTaskIdOrderByCreatedAtAsc(task.getId())) {
                    CommentData cd = new CommentData();
                    cd.setId(comment.getId());
                    cd.setTaskId(task.getId());
                    cd.setAuthorEmail(comment.getAuthorEmail());
                    cd.setContent(comment.getContent());
                    cd.setCreatedAt(comment.getCreatedAt());
                    commentDataList.add(cd);
                }
            }
        }
        snapshot.setTasks(taskDataList);
        snapshot.setComments(commentDataList);
        return snapshot;
    }

    public ImportResult importProject(ImportProjectRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Import request must not be null");
        }
        if (request.getSnapshot() == null) {
            throw new IllegalArgumentException("Import snapshot must not be null");
        }
        ProjectSnapshot snapshot = request.getSnapshot();
        if (snapshot.getProject() == null) {
            throw new IllegalArgumentException("Snapshot must contain a project entry");
        }
        String requestedName = snapshot.getProject().getName();
        if (requestedName == null || requestedName.trim().isEmpty()) {
            throw new IllegalArgumentException("Project name must not be blank");
        }
        requestedName = requestedName.trim();

        ConflictStrategy strategy = request.getConflictStrategy() == null
                ? ConflictStrategy.SKIP
                : request.getConflictStrategy();

        ImportResult result = new ImportResult();
        result.setStrategy(strategy);

        Optional<Project> existingOpt = projectRepository.findFirstByNameIgnoreCase(requestedName);

        Project project;
        if (existingOpt.isPresent() && strategy == ConflictStrategy.SKIP) {
            Project existing = existingOpt.get();
            result.setProjectId(existing.getId());
            result.setProjectName(existing.getName());
            result.setProjectCreated(false);
            return result;
        } else if (existingOpt.isPresent() && strategy == ConflictStrategy.OVERWRITE) {
            Project existing = existingOpt.get();
            existing.setName(requestedName);
            existing.setDescription(snapshot.getProject().getDescription());
            project = projectRepository.save(existing);
            result.setProjectCreated(false);
        } else {
            String name = requestedName;
            if (existingOpt.isPresent()) {
                name = uniqueProjectName(requestedName);
            }
            Project p = new Project();
            p.setName(name);
            p.setDescription(snapshot.getProject().getDescription());
            project = projectRepository.save(p);
            result.setProjectCreated(true);
        }
        result.setProjectId(project.getId());
        result.setProjectName(project.getName());

        Map<Long, Long> labelIdMap = new HashMap<>();
        for (LabelData ld : snapshot.getLabels()) {
            Label label = importLabel(project, ld, strategy, result);
            if (label != null && ld.getId() != null) {
                labelIdMap.put(ld.getId(), label.getId());
            }
        }

        Map<Long, Long> sprintIdMap = new HashMap<>();
        for (SprintData sd : snapshot.getSprints()) {
            Sprint sprint = importSprint(project, sd, strategy, result);
            if (sprint != null && sd.getId() != null) {
                sprintIdMap.put(sd.getId(), sprint.getId());
            }
        }

        Map<Long, Long> taskIdMap = new HashMap<>();
        Map<Long, Task> createdTasks = new HashMap<>();
        for (TaskData td : snapshot.getTasks()) {
            Task task = importTaskFirstPass(project, td, strategy, result);
            if (task != null && td.getId() != null) {
                taskIdMap.put(td.getId(), task.getId());
                createdTasks.put(td.getId(), task);
            }
        }

        for (TaskData td : snapshot.getTasks()) {
            if (td.getId() == null) {
                continue;
            }
            Task task = createdTasks.get(td.getId());
            if (task == null) {
                continue;
            }
            boolean changed = false;
            if (td.getSprintId() != null) {
                Long newSprintId = sprintIdMap.get(td.getSprintId());
                if (newSprintId != null) {
                    Sprint sprint = sprintRepository.findById(newSprintId).orElse(null);
                    if (sprint != null) {
                        task.setSprint(sprint);
                        changed = true;
                    }
                }
            }
            if (td.getParentId() != null) {
                Long newParentId = taskIdMap.get(td.getParentId());
                if (newParentId != null) {
                    Task parent = taskRepository.findById(newParentId).orElse(null);
                    if (parent != null) {
                        task.setParentTask(parent);
                        changed = true;
                    }
                }
            }
            if (td.getLabelIds() != null) {
                for (Long oldLabelId : td.getLabelIds()) {
                    Long newLabelId = labelIdMap.get(oldLabelId);
                    if (newLabelId != null) {
                        Label label = labelRepository.findById(newLabelId).orElse(null);
                        if (label != null) {
                            task.addLabel(label);
                            changed = true;
                        }
                    }
                }
            }
            if (td.getBlockerIds() != null) {
                for (Long oldBlockerId : td.getBlockerIds()) {
                    Long newBlockerId = taskIdMap.get(oldBlockerId);
                    if (newBlockerId != null) {
                        Task blocker = taskRepository.findById(newBlockerId).orElse(null);
                        if (blocker != null) {
                            task.addBlocker(blocker);
                            result.setBlockersLinked(result.getBlockersLinked() + 1);
                            changed = true;
                        }
                    }
                }
            }
            if (changed) {
                taskRepository.save(task);
            }
        }

        for (CommentData cd : snapshot.getComments()) {
            importComment(taskIdMap, cd, strategy, result);
        }

        return result;
    }

    private Label importLabel(Project project, LabelData data, ConflictStrategy strategy, ImportResult result) {
        if (data == null || data.getName() == null) {
            return null;
        }
        Optional<Label> existing = labelRepository.findByProjectIdAndNameIgnoreCase(project.getId(), data.getName());
        if (existing.isPresent()) {
            if (strategy == ConflictStrategy.SKIP) {
                result.setLabelsSkipped(result.getLabelsSkipped() + 1);
                return existing.get();
            } else if (strategy == ConflictStrategy.OVERWRITE) {
                Label label = existing.get();
                if (data.getColor() != null) {
                    label.setColor(data.getColor());
                }
                result.setLabelsUpdated(result.getLabelsUpdated() + 1);
                return labelRepository.save(label);
            } else {
                Label label = new Label();
                label.setProject(project);
                label.setName(uniqueLabelName(project.getId(), data.getName()));
                label.setColor(data.getColor() == null ? "#FFFFFF" : data.getColor());
                result.setLabelsCreated(result.getLabelsCreated() + 1);
                return labelRepository.save(label);
            }
        }
        Label label = new Label();
        label.setProject(project);
        label.setName(data.getName());
        label.setColor(data.getColor() == null ? "#FFFFFF" : data.getColor());
        result.setLabelsCreated(result.getLabelsCreated() + 1);
        return labelRepository.save(label);
    }

    private Sprint importSprint(Project project, SprintData data, ConflictStrategy strategy, ImportResult result) {
        if (data == null || data.getName() == null) {
            return null;
        }
        Optional<Sprint> existing = sprintRepository.findByProjectIdAndNameIgnoreCase(project.getId(), data.getName());
        if (existing.isPresent()) {
            if (strategy == ConflictStrategy.SKIP) {
                result.setSprintsSkipped(result.getSprintsSkipped() + 1);
                return existing.get();
            } else if (strategy == ConflictStrategy.OVERWRITE) {
                Sprint sprint = existing.get();
                sprint.setGoal(data.getGoal());
                sprint.setStartDate(data.getStartDate());
                sprint.setEndDate(data.getEndDate());
                if (data.getStatus() != null) {
                    sprint.setStatus(data.getStatus());
                }
                result.setSprintsUpdated(result.getSprintsUpdated() + 1);
                return sprintRepository.save(sprint);
            } else {
                Sprint sprint = new Sprint();
                sprint.setProject(project);
                sprint.setName(uniqueSprintName(project.getId(), data.getName()));
                sprint.setGoal(data.getGoal());
                sprint.setStartDate(data.getStartDate());
                sprint.setEndDate(data.getEndDate());
                sprint.setStatus(data.getStatus() == null ? SprintStatus.PLANNED : data.getStatus());
                result.setSprintsCreated(result.getSprintsCreated() + 1);
                return sprintRepository.save(sprint);
            }
        }
        Sprint sprint = new Sprint();
        sprint.setProject(project);
        sprint.setName(data.getName());
        sprint.setGoal(data.getGoal());
        sprint.setStartDate(data.getStartDate());
        sprint.setEndDate(data.getEndDate());
        sprint.setStatus(data.getStatus() == null ? SprintStatus.PLANNED : data.getStatus());
        result.setSprintsCreated(result.getSprintsCreated() + 1);
        return sprintRepository.save(sprint);
    }

    private Task importTaskFirstPass(Project project, TaskData data, ConflictStrategy strategy, ImportResult result) {
        if (data == null || data.getTitle() == null) {
            return null;
        }
        Task existing = null;
        List<Task> existingTasks = taskRepository.findByProjectId(project.getId());
        if (existingTasks != null) {
            for (Task t : existingTasks) {
                if (t.getTitle() != null && t.getTitle().equalsIgnoreCase(data.getTitle())) {
                    existing = t;
                    break;
                }
            }
        }
        if (existing != null) {
            if (strategy == ConflictStrategy.SKIP) {
                result.setTasksSkipped(result.getTasksSkipped() + 1);
                return existing;
            } else if (strategy == ConflictStrategy.OVERWRITE) {
                applyTaskFields(existing, data);
                result.setTasksUpdated(result.getTasksUpdated() + 1);
                return taskRepository.save(existing);
            } else {
                Task task = new Task();
                task.setProject(project);
                applyTaskFields(task, data);
                result.setTasksCreated(result.getTasksCreated() + 1);
                return taskRepository.save(task);
            }
        }
        Task task = new Task();
        task.setProject(project);
        applyTaskFields(task, data);
        result.setTasksCreated(result.getTasksCreated() + 1);
        return taskRepository.save(task);
    }

    private void applyTaskFields(Task task, TaskData data) {
        task.setTitle(data.getTitle());
        task.setDescription(data.getDescription());
        if (data.getStatus() != null) {
            task.setStatus(data.getStatus());
        }
        if (data.getPriority() != null) {
            task.setPriority(data.getPriority());
        }
        task.setDueDate(data.getDueDate());
        task.setAssigneeEmail(data.getAssigneeEmail());
        task.setEstimatedHours(data.getEstimatedHours());
        task.setResolutionComment(data.getResolutionComment());
        if (data.getCompletedAt() != null) {
            task.setCompletedAt(data.getCompletedAt());
        }
    }

    private void importComment(Map<Long, Long> taskIdMap, CommentData data, ConflictStrategy strategy, ImportResult result) {
        if (data == null || data.getTaskId() == null) {
            return;
        }
        Long newTaskId = taskIdMap.get(data.getTaskId());
        if (newTaskId == null) {
            return;
        }
        Task task = taskRepository.findById(newTaskId).orElse(null);
        if (task == null) {
            return;
        }
        List<TaskComment> existing = commentRepository.findByTaskIdOrderByCreatedAtAsc(newTaskId);
        TaskComment match = null;
        if (existing != null) {
            for (TaskComment c : existing) {
                if (c.getAuthorEmail() != null && c.getAuthorEmail().equals(data.getAuthorEmail())
                        && c.getContent() != null && c.getContent().equals(data.getContent())) {
                    match = c;
                    break;
                }
            }
        }
        if (match != null) {
            if (strategy == ConflictStrategy.SKIP) {
                result.setCommentsSkipped(result.getCommentsSkipped() + 1);
                return;
            } else if (strategy == ConflictStrategy.OVERWRITE) {
                match.setContent(data.getContent());
                match.setUpdatedAt(LocalDateTime.now());
                commentRepository.save(match);
                result.setCommentsUpdated(result.getCommentsUpdated() + 1);
                return;
            }
        }
        TaskComment comment = new TaskComment();
        comment.setTask(task);
        comment.setAuthorEmail(data.getAuthorEmail());
        comment.setContent(data.getContent());
        comment.setCreatedAt(data.getCreatedAt() == null ? LocalDateTime.now() : data.getCreatedAt());
        commentRepository.save(comment);
        result.setCommentsCreated(result.getCommentsCreated() + 1);
    }

    private String uniqueProjectName(String base) {
        String candidate = base + " (imported)";
        int i = 2;
        while (projectRepository.findFirstByNameIgnoreCase(candidate).isPresent()) {
            candidate = base + " (imported " + i + ")";
            i++;
        }
        return candidate;
    }

    private String uniqueLabelName(Long projectId, String base) {
        String candidate = base + " (copy)";
        int i = 2;
        while (labelRepository.findByProjectIdAndNameIgnoreCase(projectId, candidate).isPresent()) {
            candidate = base + " (copy " + i + ")";
            i++;
        }
        return candidate;
    }

    private String uniqueSprintName(Long projectId, String base) {
        String candidate = base + " (copy)";
        int i = 2;
        while (sprintRepository.findByProjectIdAndNameIgnoreCase(projectId, candidate).isPresent()) {
            candidate = base + " (copy " + i + ")";
            i++;
        }
        return candidate;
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
}
