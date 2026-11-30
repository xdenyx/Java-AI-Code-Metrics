package com.research.tasktracker.service;

import com.research.tasktracker.dto.SprintRequest;
import com.research.tasktracker.dto.SprintResponse;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
@Transactional
public class SprintService {

    private final SprintRepository sprintRepository;
    private final ProjectService projectService;
    private final TaskRepository taskRepository;
    private final AuditLogService auditLogService;
    private final TaskService taskService;

    public SprintService(SprintRepository sprintRepository,
                         ProjectService projectService,
                         TaskRepository taskRepository,
                         AuditLogService auditLogService,
                         TaskService taskService) {
        this.sprintRepository = sprintRepository;
        this.projectService = projectService;
        this.taskRepository = taskRepository;
        this.auditLogService = auditLogService;
        this.taskService = taskService;
    }

    public SprintResponse createSprint(Long projectId, SprintRequest request) {
        Project project = projectService.findProjectEntity(projectId);
        validateSprintDates(request.getStartDate(), request.getEndDate());

        SprintStatus status = request.getStatus() != null ? request.getStatus() : SprintStatus.PLANNED;
        if (status == SprintStatus.ACTIVE) {
            if (hasActiveSprint(projectId, null)) {
                throw new IllegalArgumentException("Project already has an active sprint");
            }
        }

        Sprint sprint = new Sprint(project, request.getName().trim(), request.getGoal(), status, request.getStartDate(), request.getEndDate());
        project.addSprint(sprint);
        Sprint saved = sprintRepository.save(sprint);

        auditLogService.log("Sprint", saved.getId(), "CREATE", "Created sprint: " + saved.getName() + " in project id: " + projectId);
        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<SprintResponse> getSprintsByProjectId(Long projectId, SprintStatus status) {
        projectService.findProjectEntity(projectId);
        List<Sprint> sprints;
        if (status != null) {
            sprints = sprintRepository.findByProjectIdAndStatus(projectId, status);
        } else {
            sprints = sprintRepository.findByProjectIdOrderByCreatedAtDesc(projectId);
        }
        List<SprintResponse> responses = new ArrayList<SprintResponse>();
        for (Sprint s : sprints) {
            responses.add(mapToResponse(s));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public SprintResponse getSprintById(Long sprintId) {
        Sprint sprint = findSprintEntity(sprintId);
        return mapToResponse(sprint);
    }

    public SprintResponse updateSprint(Long sprintId, SprintRequest request) {
        Sprint sprint = findSprintEntity(sprintId);
        validateSprintDates(request.getStartDate(), request.getEndDate());

        SprintStatus oldStatus = sprint.getStatus();
        SprintStatus newStatus = request.getStatus() != null ? request.getStatus() : sprint.getStatus();

        if (newStatus == SprintStatus.ACTIVE && oldStatus != SprintStatus.ACTIVE) {
            if (hasActiveSprint(sprint.getProject().getId(), sprint.getId())) {
                throw new IllegalArgumentException("Project already has an active sprint");
            }
        }

        if (newStatus == SprintStatus.COMPLETED && oldStatus != SprintStatus.COMPLETED) {
            moveUnfinishedTasksToBacklog(sprint);
        }

        sprint.setName(request.getName().trim());
        sprint.setGoal(request.getGoal());
        sprint.setStatus(newStatus);
        sprint.setStartDate(request.getStartDate());
        sprint.setEndDate(request.getEndDate());

        Sprint updated = sprintRepository.save(sprint);
        auditLogService.log("Sprint", updated.getId(), "UPDATE", "Updated sprint: " + updated.getName());
        return mapToResponse(updated);
    }

    public SprintResponse startSprint(Long sprintId) {
        Sprint sprint = findSprintEntity(sprintId);
        if (sprint.getStatus() == SprintStatus.COMPLETED) {
            throw new IllegalArgumentException("Cannot start a completed sprint");
        }
        if (sprint.getStatus() == SprintStatus.ACTIVE) {
            return mapToResponse(sprint);
        }
        if (hasActiveSprint(sprint.getProject().getId(), sprint.getId())) {
            throw new IllegalArgumentException("Project already has an active sprint");
        }

        sprint.setStatus(SprintStatus.ACTIVE);
        if (sprint.getStartDate() == null) {
            sprint.setStartDate(LocalDate.now());
        }
        Sprint saved = sprintRepository.save(sprint);
        auditLogService.log("Sprint", saved.getId(), "START", "Started sprint: " + saved.getName());
        return mapToResponse(saved);
    }

    public SprintResponse completeSprint(Long sprintId) {
        Sprint sprint = findSprintEntity(sprintId);
        if (sprint.getStatus() == SprintStatus.COMPLETED) {
            throw new IllegalArgumentException("Sprint is already completed");
        }

        sprint.setStatus(SprintStatus.COMPLETED);
        if (sprint.getEndDate() == null) {
            sprint.setEndDate(LocalDate.now());
        }

        moveUnfinishedTasksToBacklog(sprint);

        Sprint saved = sprintRepository.save(sprint);
        auditLogService.log("Sprint", saved.getId(), "COMPLETE", "Completed sprint: " + saved.getName());
        return mapToResponse(saved);
    }

    public TaskResponse assignTaskToSprint(Long sprintId, Long taskId) {
        Sprint sprint = findSprintEntity(sprintId);
        Task task = taskService.findTaskEntity(taskId);

        if (!task.getProject().getId().equals(sprint.getProject().getId())) {
            throw new IllegalArgumentException("Task and Sprint belong to different projects");
        }
        if (sprint.getStatus() == SprintStatus.COMPLETED) {
            throw new IllegalArgumentException("Cannot assign tasks to a completed sprint");
        }

        task.setSprint(sprint);
        Task updated = taskRepository.save(task);
        auditLogService.log("Sprint", sprint.getId(), "ASSIGN_TASK",
                "Assigned task id: " + taskId + " to sprint: " + sprint.getName());

        return taskService.mapToResponse(updated);
    }

    public TaskResponse removeTaskFromSprint(Long sprintId, Long taskId) {
        Sprint sprint = findSprintEntity(sprintId);
        Task task = taskService.findTaskEntity(taskId);

        if (task.getSprint() == null || !task.getSprint().getId().equals(sprintId)) {
            throw new IllegalArgumentException("Task is not assigned to this sprint");
        }

        task.setSprint(null);
        Task updated = taskRepository.save(task);
        auditLogService.log("Sprint", sprint.getId(), "REMOVE_TASK",
                "Removed task id: " + taskId + " from sprint: " + sprint.getName());

        return taskService.mapToResponse(updated);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getTasksInSprint(Long sprintId) {
        findSprintEntity(sprintId);
        List<Task> tasks = taskRepository.findBySprintId(sprintId);
        List<TaskResponse> responses = new ArrayList<TaskResponse>();
        for (Task task : tasks) {
            responses.add(taskService.mapToResponse(task));
        }
        return responses;
    }

    public void deleteSprint(Long sprintId) {
        Sprint sprint = findSprintEntity(sprintId);
        Long id = sprint.getId();
        String name = sprint.getName();
        Long projectId = sprint.getProject().getId();

        List<Task> currentTasks = taskRepository.findBySprintId(sprintId);
        for (Task task : currentTasks) {
            task.setSprint(null);
            taskRepository.save(task);
        }
        if (sprint.getTasks() != null) {
            sprint.getTasks().clear();
        }

        sprintRepository.delete(sprint);
        auditLogService.log("Sprint", id, "DELETE", "Deleted sprint: " + name + " from project id: " + projectId);
    }

    public boolean hasActiveSprint(Long projectId, Long excludeSprintId) {
        List<Sprint> activeSprints = sprintRepository.findByProjectIdAndStatus(projectId, SprintStatus.ACTIVE);
        for (Sprint s : activeSprints) {
            if (excludeSprintId == null || !s.getId().equals(excludeSprintId)) {
                return true;
            }
        }
        return false;
    }

    public Sprint findSprintEntity(Long sprintId) {
        return sprintRepository.findById(sprintId)
                .orElseThrow(() -> new ResourceNotFoundException("Sprint not found with id: " + sprintId));
    }

    private void validateSprintDates(LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("Sprint start date cannot be after end date");
        }
    }

    private void moveUnfinishedTasksToBacklog(Sprint sprint) {
        List<Task> currentTasks = taskRepository.findBySprintId(sprint.getId());
        for (Task task : currentTasks) {
            if (task.getStatus() != TaskStatus.DONE) {
                task.setSprint(null);
                taskRepository.save(task);
            }
        }
    }

    public SprintResponse mapToResponse(Sprint sprint) {
        int totalTasks = 0;
        int completedTasks = 0;
        List<Long> taskIds = new ArrayList<Long>();

        List<Task> tasks;
        if (sprint.getId() != null) {
            tasks = taskRepository.findBySprintId(sprint.getId());
        } else if (sprint.getTasks() != null) {
            tasks = sprint.getTasks();
        } else {
            tasks = Collections.emptyList();
        }

        for (Task task : tasks) {
            totalTasks++;
            taskIds.add(task.getId());
            if (task.getStatus() == TaskStatus.DONE) {
                completedTasks++;
            }
        }

        return new SprintResponse(
                sprint.getId(),
                sprint.getProject() != null ? sprint.getProject().getId() : null,
                sprint.getName(),
                sprint.getGoal(),
                sprint.getStatus(),
                sprint.getStartDate(),
                sprint.getEndDate(),
                sprint.getCreatedAt(),
                totalTasks,
                completedTasks,
                taskIds
        );
    }
}
