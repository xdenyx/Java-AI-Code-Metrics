package com.research.tasktracker.service;

import com.research.tasktracker.dto.SprintRequest;
import com.research.tasktracker.dto.SprintResponse;
import com.research.tasktracker.exception.ForbiddenOperationException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class SprintService {

    private final SprintRepository sprintRepository;
    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;
    private final MembershipService membershipService;

    public SprintService(SprintRepository sprintRepository,
                         TaskRepository taskRepository,
                         ProjectRepository projectRepository,
                         MembershipService membershipService) {
        this.sprintRepository = sprintRepository;
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
        this.membershipService = membershipService;
    }

    public SprintResponse create(Long projectId, SprintRequest request) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
        requireProjectAccess(projectId);
        validateDates(request.getStartDate(), request.getEndDate());

        Sprint sprint = new Sprint();
        sprint.setProject(project);
        sprint.setName(request.getName());
        sprint.setGoal(request.getGoal());
        sprint.setStartDate(request.getStartDate());
        sprint.setEndDate(request.getEndDate());
        sprint.setStatus(SprintStatus.PLANNED);
        Sprint saved = sprintRepository.save(sprint);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<SprintResponse> findByProject(Long projectId) {
        projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
        requireProjectAccess(projectId);
        List<Sprint> sprints = sprintRepository.findByProjectIdOrderByIdAsc(projectId);
        List<SprintResponse> responses = new ArrayList<>();
        for (Sprint sprint : sprints) {
            responses.add(toResponse(sprint));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public SprintResponse findById(Long id) {
        return toResponse(getOrThrow(id));
    }

    public SprintResponse update(Long id, SprintRequest request) {
        Sprint sprint = getOrThrow(id);
        requireProjectAccess(sprint.getProject().getId());
        validateDates(request.getStartDate(), request.getEndDate());

        sprint.setName(request.getName());
        sprint.setGoal(request.getGoal());
        sprint.setStartDate(request.getStartDate());
        sprint.setEndDate(request.getEndDate());
        Sprint saved = sprintRepository.save(sprint);
        return toResponse(saved);
    }

    public void delete(Long id) {
        Sprint sprint = getOrThrow(id);
        requireProjectAccess(sprint.getProject().getId());
        List<Task> tasks = taskRepository.findBySprintId(id);
        for (Task task : tasks) {
            task.setSprint(null);
            taskRepository.save(task);
        }
        sprintRepository.delete(sprint);
    }

    public SprintResponse activate(Long id) {
        Sprint sprint = getOrThrow(id);
        Long projectId = sprint.getProject().getId();
        requireProjectAccess(projectId);
        if (sprint.getStatus() != SprintStatus.PLANNED) {
            throw new IllegalArgumentException(
                    "Only PLANNED sprints can be activated, current status: " + sprint.getStatus());
        }
        if (sprintRepository.existsByProjectIdAndStatus(projectId, SprintStatus.ACTIVE)) {
            throw new IllegalArgumentException("Project already has an active sprint");
        }
        sprint.setStatus(SprintStatus.ACTIVE);
        Sprint saved = sprintRepository.save(sprint);
        return toResponse(saved);
    }

    public SprintResponse complete(Long id) {
        Sprint sprint = getOrThrow(id);
        Long projectId = sprint.getProject().getId();
        requireProjectAccess(projectId);
        if (sprint.getStatus() != SprintStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "Only ACTIVE sprints can be completed, current status: " + sprint.getStatus());
        }
        List<Task> tasks = taskRepository.findBySprintId(id);
        for (Task task : tasks) {
            if (task.getStatus() != TaskStatus.DONE) {
                task.setSprint(null);
                taskRepository.save(task);
            }
        }
        sprint.setStatus(SprintStatus.COMPLETED);
        Sprint saved = sprintRepository.save(sprint);
        return toResponse(saved);
    }

    public SprintResponse assignTask(Long sprintId, Long taskId) {
        Sprint sprint = getOrThrow(sprintId);
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));
        Long sprintProjectId = sprint.getProject().getId();
        requireProjectAccess(sprintProjectId);

        if (task.getProject() == null || !sprintProjectId.equals(task.getProject().getId())) {
            throw new IllegalArgumentException(
                    "Task must belong to the same project as the sprint");
        }
        if (sprint.getStatus() == SprintStatus.COMPLETED) {
            throw new IllegalArgumentException("Cannot assign tasks to a completed sprint");
        }
        task.setSprint(sprint);
        taskRepository.save(task);
        return toResponse(sprint);
    }

    public SprintResponse removeTask(Long sprintId, Long taskId) {
        Sprint sprint = getOrThrow(sprintId);
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));
        requireProjectAccess(sprint.getProject().getId());

        if (task.getSprint() == null || !task.getSprint().getId().equals(sprintId)) {
            throw new ResourceNotFoundException(
                    "Task " + taskId + " is not assigned to sprint " + sprintId);
        }
        task.setSprint(null);
        taskRepository.save(task);
        return toResponse(sprint);
    }

    private void validateDates(LocalDate start, LocalDate end) {
        if (start != null && end != null && start.isAfter(end)) {
            throw new IllegalArgumentException("Sprint start date must not be after end date");
        }
    }

    private void requireProjectAccess(Long projectId) {
        if (membershipService != null && projectId != null) {
            membershipService.requireAccess(projectId);
        }
    }

    private Sprint getOrThrow(Long id) {
        return sprintRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sprint not found with id: " + id));
    }

    private SprintResponse toResponse(Sprint sprint) {
        SprintResponse response = new SprintResponse();
        response.setId(sprint.getId());
        if (sprint.getProject() != null) {
            response.setProjectId(sprint.getProject().getId());
        }
        response.setName(sprint.getName());
        response.setGoal(sprint.getGoal());
        response.setStartDate(sprint.getStartDate());
        response.setEndDate(sprint.getEndDate());
        response.setStatus(sprint.getStatus());
        response.setCreatedAt(sprint.getCreatedAt());

        List<Long> taskIds = new ArrayList<>();
        if (sprint.getId() != null) {
            List<Task> tasks = taskRepository.findBySprintId(sprint.getId());
            for (Task task : tasks) {
                if (task.getId() != null) {
                    taskIds.add(task.getId());
                }
            }
        }
        response.setTaskIds(taskIds);
        return response;
    }
}
