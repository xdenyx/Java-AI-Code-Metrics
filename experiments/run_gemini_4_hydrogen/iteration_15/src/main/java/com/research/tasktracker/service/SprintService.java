package com.research.tasktracker.service;

import com.research.tasktracker.dto.SprintRequest;
import com.research.tasktracker.dto.SprintResponse;
import com.research.tasktracker.exception.InvalidSprintStateException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class SprintService {

    private final SprintRepository sprintRepository;
    private final ProjectService projectService;
    private final TaskRepository taskRepository;
    private final AuditLogService auditLogService;

    @Autowired
    public SprintService(
            SprintRepository sprintRepository,
            ProjectService projectService,
            TaskRepository taskRepository,
            AuditLogService auditLogService) {
        this.sprintRepository = sprintRepository;
        this.projectService = projectService;
        this.taskRepository = taskRepository;
        this.auditLogService = auditLogService;
    }

    public SprintResponse createSprint(Long projectId, SprintRequest request) {
        Project project = projectService.findProjectEntityById(projectId);
        validateSprintRequest(request);

        Sprint sprint = new Sprint(
                project,
                request.getName().trim(),
                request.getGoal() != null ? request.getGoal().trim() : null,
                SprintStatus.PLANNED,
                request.getStartDate(),
                request.getEndDate()
        );
        Sprint saved = sprintRepository.save(sprint);
        if (project.getSprints() != null) {
            project.getSprints().add(saved);
        }

        if (auditLogService != null) {
            auditLogService.record(
                    "Sprint",
                    saved.getId(),
                    AuditAction.CREATE,
                    "Created sprint name='" + saved.getName() + "' in projectId=" + projectId
                            + " (" + saved.getStartDate() + " to " + saved.getEndDate() + ")"
            );
        }

        return mapToResponse(saved, Collections.emptyList(), Collections.emptyList());
    }

    @Transactional(readOnly = true)
    public List<SprintResponse> getSprintsByProjectId(Long projectId, SprintStatus status) {
        projectService.findProjectEntityById(projectId);
        List<Sprint> sprints;
        if (status != null) {
            sprints = sprintRepository.findByProjectIdAndStatusOrderByStartDateAscIdAsc(projectId, status);
        } else {
            sprints = sprintRepository.findByProjectIdOrderByStartDateAscIdAsc(projectId);
        }
        List<SprintResponse> responses = new ArrayList<>();
        for (Sprint sprint : sprints) {
            responses.add(mapToResponse(sprint, null, Collections.emptyList()));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public SprintResponse getSprintById(Long sprintId) {
        Sprint sprint = findSprintEntityById(sprintId);
        return mapToResponse(sprint, null, Collections.emptyList());
    }

    public SprintResponse updateSprint(Long sprintId, SprintRequest request) {
        Sprint sprint = findSprintEntityById(sprintId);
        if (sprint.getStatus() == SprintStatus.COMPLETED) {
            throw new InvalidSprintStateException("Cannot update a completed sprint");
        }
        validateSprintRequest(request);

        String oldName = sprint.getName();
        LocalDate oldStart = sprint.getStartDate();
        LocalDate oldEnd = sprint.getEndDate();

        sprint.setName(request.getName().trim());
        sprint.setGoal(request.getGoal() != null ? request.getGoal().trim() : null);
        sprint.setStartDate(request.getStartDate());
        sprint.setEndDate(request.getEndDate());
        Sprint updated = sprintRepository.save(sprint);

        if (auditLogService != null) {
            auditLogService.record(
                    "Sprint",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Updated sprint name from '" + oldName + "' to '" + updated.getName()
                            + "', dates from " + oldStart + ".." + oldEnd
                            + " to " + updated.getStartDate() + ".." + updated.getEndDate()
            );
        }

        return mapToResponse(updated, null, Collections.emptyList());
    }

    public SprintResponse startSprint(Long sprintId) {
        Sprint sprint = findSprintEntityById(sprintId);
        if (sprint.getStatus() == SprintStatus.ACTIVE) {
            throw new InvalidSprintStateException("Sprint is already active");
        }
        if (sprint.getStatus() == SprintStatus.COMPLETED) {
            throw new InvalidSprintStateException("Cannot start a completed sprint");
        }

        Long projectId = sprint.getProject().getId();
        if (sprintRepository.existsByProjectIdAndStatusAndIdNot(projectId, SprintStatus.ACTIVE, sprintId)) {
            throw new InvalidSprintStateException("Project " + projectId + " already has an active sprint");
        }

        sprint.setStatus(SprintStatus.ACTIVE);
        Sprint updated = sprintRepository.save(sprint);

        if (auditLogService != null) {
            auditLogService.record(
                    "Sprint",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Started sprint name='" + updated.getName() + "' in projectId=" + projectId
            );
        }

        return mapToResponse(updated, null, Collections.emptyList());
    }

    public SprintResponse completeSprint(Long sprintId) {
        Sprint sprint = findSprintEntityById(sprintId);
        if (sprint.getStatus() != SprintStatus.ACTIVE) {
            throw new InvalidSprintStateException("Only an ACTIVE sprint can be completed");
        }

        List<Task> sprintTasks = taskRepository.findBySprintIdOrderByIdAsc(sprintId);
        List<Task> remainingDoneTasks = new ArrayList<>();
        List<Long> movedToBacklogTaskIds = new ArrayList<>();

        if (sprintTasks != null) {
            for (Task task : sprintTasks) {
                if (task.getStatus() != TaskStatus.DONE) {
                    task.setSprint(null);
                    taskRepository.save(task);
                    movedToBacklogTaskIds.add(task.getId());
                    if (sprint.getTasks() != null) {
                        sprint.getTasks().removeIf(t -> Objects.equals(t.getId(), task.getId()));
                    }
                    if (auditLogService != null) {
                        auditLogService.record(
                                "Task",
                                task.getId(),
                                AuditAction.UPDATE,
                                "Moved unfinished task to backlog on completion of sprintId=" + sprintId
                        );
                    }
                } else {
                    remainingDoneTasks.add(task);
                }
            }
        }

        sprint.setStatus(SprintStatus.COMPLETED);
        sprint.setCompletedAt(LocalDateTime.now());
        Sprint saved = sprintRepository.save(sprint);

        if (auditLogService != null) {
            auditLogService.record(
                    "Sprint",
                    saved.getId(),
                    AuditAction.UPDATE,
                    "Completed sprint name='" + saved.getName() + "', moved "
                            + movedToBacklogTaskIds.size() + " unfinished task(s) to backlog"
            );
        }

        return mapToResponse(saved, remainingDoneTasks, movedToBacklogTaskIds);
    }

    public void deleteSprint(Long sprintId) {
        Sprint sprint = findSprintEntityById(sprintId);
        List<Task> sprintTasks = taskRepository.findBySprintIdOrderByIdAsc(sprintId);
        if (sprintTasks != null) {
            for (Task task : sprintTasks) {
                task.setSprint(null);
                taskRepository.save(task);
            }
        }
        if (sprint.getTasks() != null) {
            for (Task task : new ArrayList<>(sprint.getTasks())) {
                task.setSprint(null);
            }
            sprint.getTasks().clear();
        }
        if (sprint.getProject() != null && sprint.getProject().getSprints() != null) {
            sprint.getProject().getSprints().removeIf(s -> Objects.equals(s.getId(), sprintId));
        }

        String sprintName = sprint.getName();
        sprintRepository.delete(sprint);

        if (auditLogService != null) {
            auditLogService.record(
                    "Sprint",
                    sprintId,
                    AuditAction.DELETE,
                    "Deleted sprint name='" + sprintName + "'"
            );
        }
    }

    @Transactional(readOnly = true)
    public Sprint findSprintEntityById(Long sprintId) {
        return sprintRepository.findById(sprintId)
                .orElseThrow(() -> new ResourceNotFoundException("Sprint not found with id: " + sprintId));
    }

    private void validateSprintRequest(SprintRequest request) {
        if (request == null) {
            throw new InvalidSprintStateException("Sprint request is required");
        }
        if (request.getName() == null || request.getName().trim().isEmpty()) {
            throw new InvalidSprintStateException("Sprint name is required");
        }
        if (request.getStartDate() == null || request.getEndDate() == null) {
            throw new InvalidSprintStateException("Sprint startDate and endDate are required");
        }
        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new InvalidSprintStateException("Sprint endDate must not be before startDate");
        }
    }

    private SprintResponse mapToResponse(Sprint sprint, List<Task> explicitTasks, List<Long> movedToBacklogTaskIds) {
        List<Task> tasks = explicitTasks != null ? explicitTasks : sprint.getTasks();
        List<Long> taskIds = new ArrayList<>();
        int totalTasks = 0;
        int completedTasks = 0;
        if (tasks != null) {
            for (Task task : tasks) {
                if (task != null) {
                    totalTasks++;
                    if (task.getStatus() == TaskStatus.DONE) {
                        completedTasks++;
                    }
                    if (task.getId() != null && !taskIds.contains(task.getId())) {
                        taskIds.add(task.getId());
                    }
                }
            }
        }
        Collections.sort(taskIds);
        Long projectId = sprint.getProject() != null ? sprint.getProject().getId() : null;
        return new SprintResponse(
                sprint.getId(),
                projectId,
                sprint.getName(),
                sprint.getGoal(),
                sprint.getStatus(),
                sprint.getStartDate(),
                sprint.getEndDate(),
                sprint.getCreatedAt(),
                sprint.getCompletedAt(),
                totalTasks,
                completedTasks,
                taskIds,
                movedToBacklogTaskIds
        );
    }
}