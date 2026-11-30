package com.research.tasktracker.service;

import com.research.tasktracker.dto.SprintRequest;
import com.research.tasktracker.dto.SprintResponse;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class SprintService {

    private final SprintRepository sprintRepository;
    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;
    private final TaskService taskService;
    private final AuditService auditService;

    public SprintService(SprintRepository sprintRepository, TaskRepository taskRepository,
                         ProjectRepository projectRepository, TaskService taskService,
                         AuditService auditService) {
        this.sprintRepository = sprintRepository;
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
        this.taskService = taskService;
        this.auditService = auditService;
    }

    @Transactional
    public SprintResponse create(Long projectId, SprintRequest request) {
        requireProject(projectId);
        validate(request);
        Sprint sprint = new Sprint();
        sprint.setProjectId(projectId);
        sprint.setStatus(SprintStatus.PLANNED);
        sprint.setCreatedAt(LocalDateTime.now());
        apply(sprint, request);
        Sprint saved = sprintRepository.save(sprint);
        auditService.record("Sprint", saved.getId(), "CREATE",
                "projectId=" + projectId + ", name=" + saved.getName());
        return toResponse(saved, null);
    }

    @Transactional(readOnly = true)
    public List<SprintResponse> list(Long projectId) {
        requireProject(projectId);
        List<SprintResponse> result = new ArrayList<>();
        for (Sprint s : sprintRepository.findByProjectIdOrderByIdAsc(projectId)) {
            result.add(toResponse(s, null));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public SprintResponse get(Long projectId, Long sprintId) {
        return toResponse(getSprint(projectId, sprintId), null);
    }

    @Transactional
    public SprintResponse update(Long projectId, Long sprintId, SprintRequest request) {
        Sprint sprint = getSprint(projectId, sprintId);
        if (sprint.getStatus() == SprintStatus.COMPLETED) {
            throw new InvalidRequestException("A completed sprint cannot be modified");
        }
        validate(request);
        apply(sprint, request);
        Sprint saved = sprintRepository.save(sprint);
        auditService.record("Sprint", saved.getId(), "UPDATE", "name=" + saved.getName());
        return toResponse(saved, null);
    }

    @Transactional
    public void delete(Long projectId, Long sprintId) {
        Sprint sprint = getSprint(projectId, sprintId);
        if (sprint.getStatus() == SprintStatus.ACTIVE) {
            throw new InvalidRequestException("An active sprint cannot be deleted; complete it first");
        }
        for (Task t : taskRepository.findBySprintId(sprintId)) {
            t.setSprintId(null);
            taskRepository.save(t);
        }
        sprintRepository.delete(sprint);
        auditService.record("Sprint", sprintId, "DELETE", "name=" + sprint.getName());
    }

    @Transactional
    public SprintResponse start(Long projectId, Long sprintId) {
        Sprint sprint = getSprint(projectId, sprintId);
        if (sprint.getStatus() != SprintStatus.PLANNED) {
            throw new InvalidRequestException("Only a planned sprint can be started");
        }
        if (sprintRepository.existsByProjectIdAndStatus(projectId, SprintStatus.ACTIVE)) {
            throw new DuplicateResourceException("Project already has an active sprint");
        }
        sprint.setStatus(SprintStatus.ACTIVE);
        Sprint saved = sprintRepository.save(sprint);
        auditService.record("Sprint", saved.getId(), "START", "projectId=" + projectId);
        return toResponse(saved, null);
    }

    @Transactional
    public SprintResponse complete(Long projectId, Long sprintId) {
        Sprint sprint = getSprint(projectId, sprintId);
        if (sprint.getStatus() != SprintStatus.ACTIVE) {
            throw new InvalidRequestException("Only an active sprint can be completed");
        }
        int moved = 0;
        for (Task t : taskRepository.findBySprintId(sprintId)) {
            if (t.getStatus() != TaskStatus.DONE) {
                t.setSprintId(null);
                taskRepository.save(t);
                moved++;
            }
        }
        sprint.setStatus(SprintStatus.COMPLETED);
        Sprint saved = sprintRepository.save(sprint);
        auditService.record("Sprint", saved.getId(), "COMPLETE", "movedToBacklog=" + moved);
        return toResponse(saved, moved);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> sprintTasks(Long projectId, Long sprintId) {
        getSprint(projectId, sprintId);
        List<TaskResponse> result = new ArrayList<>();
        for (Task t : taskRepository.findBySprintId(sprintId)) {
            result.add(taskService.findById(t.getId()));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> backlog(Long projectId) {
        requireProject(projectId);
        List<TaskResponse> result = new ArrayList<>();
        for (Task t : taskRepository.findByProjectIdAndSprintIdIsNull(projectId)) {
            result.add(taskService.findById(t.getId()));
        }
        return result;
    }

    @Transactional
    public TaskResponse assignTask(Long taskId, Long sprintId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id " + taskId));
        if (sprintId != null) {
            Sprint sprint = sprintRepository.findById(sprintId)
                    .orElseThrow(() -> new ResourceNotFoundException("Sprint not found with id " + sprintId));
            if (!sprint.getProjectId().equals(task.getProject().getId())) {
                throw new InvalidRequestException("Sprint must belong to the same project as the task");
            }
            if (sprint.getStatus() == SprintStatus.COMPLETED) {
                throw new InvalidRequestException("Cannot assign tasks to a completed sprint");
            }
        }
        task.setSprintId(sprintId);
        taskRepository.save(task);
        auditService.record("Task", taskId, "SET_SPRINT", "sprintId=" + sprintId);
        return taskService.findById(taskId);
    }

    private void validate(SprintRequest request) {
        if (request.getName() == null || request.getName().trim().isEmpty()) {
            throw new InvalidRequestException("name is required");
        }
        if (request.getStartDate() == null || request.getEndDate() == null) {
            throw new InvalidRequestException("startDate and endDate are required");
        }
        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new InvalidRequestException("endDate must not be before startDate");
        }
    }

    private void apply(Sprint sprint, SprintRequest request) {
        sprint.setName(request.getName().trim());
        sprint.setStartDate(request.getStartDate());
        sprint.setEndDate(request.getEndDate());
    }

    private void requireProject(Long projectId) {
        if (!projectRepository.existsById(projectId)) {
            throw new ResourceNotFoundException("Project not found with id " + projectId);
        }
    }

    private Sprint getSprint(Long projectId, Long sprintId) {
        requireProject(projectId);
        Sprint sprint = sprintRepository.findById(sprintId)
                .orElseThrow(() -> new ResourceNotFoundException("Sprint not found with id " + sprintId));
        if (!projectId.equals(sprint.getProjectId())) {
            throw new ResourceNotFoundException("Sprint not found with id " + sprintId);
        }
        return sprint;
    }

    private SprintResponse toResponse(Sprint s, Integer moved) {
        SprintResponse r = new SprintResponse();
        r.setId(s.getId());
        r.setProjectId(s.getProjectId());
        r.setName(s.getName());
        r.setStatus(s.getStatus());
        r.setStartDate(s.getStartDate());
        r.setEndDate(s.getEndDate());
        r.setCreatedAt(s.getCreatedAt());
        r.setMovedToBacklog(moved);
        return r;
    }
}
