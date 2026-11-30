package com.research.tasktracker.service;

import com.research.tasktracker.dto.AssignTaskRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.TaskRepository;
import com.research.tasktracker.specification.TaskSpecification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class TaskService {

    private final TaskRepository taskRepository;
    private final ProjectService projectService;

    public TaskService(TaskRepository taskRepository, ProjectService projectService) {
        this.taskRepository = taskRepository;
        this.projectService = projectService;
    }

    public TaskResponse createTask(Long projectId, TaskRequest request) {
        Project project = projectService.findProjectEntity(projectId);
        Task task = new Task();
        task.setProject(project);
        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        task.setStatus(request.getStatus() != null ? request.getStatus() : TaskStatus.TODO);
        task.setDueDate(request.getDueDate());
        task.setAssigneeEmail(request.getAssigneeEmail());
        Task saved = taskRepository.save(task);
        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getTasksByProjectId(Long projectId) {
        projectService.findProjectEntity(projectId);
        List<Task> tasks = taskRepository.findByProjectId(projectId);
        List<TaskResponse> responses = new ArrayList<TaskResponse>();
        for (Task task : tasks) {
            responses.add(mapToResponse(task));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getTasksByProjectId(Long projectId, TaskStatus status, LocalDate dueDateFrom, LocalDate dueDateTo, String keyword) {
        if (dueDateFrom != null && dueDateTo != null && dueDateFrom.isAfter(dueDateTo)) {
            throw new IllegalArgumentException("Due date from cannot be after due date to");
        }
        projectService.findProjectEntity(projectId);
        Specification<Task> spec = TaskSpecification.filterTasks(projectId, status, dueDateFrom, dueDateTo, keyword, null);
        List<Task> tasks = taskRepository.findAll(spec);
        List<TaskResponse> responses = new ArrayList<TaskResponse>();
        for (Task task : tasks) {
            responses.add(mapToResponse(task));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public Page<TaskResponse> searchTasks(Long projectId, TaskStatus status, LocalDate dueDateFrom, LocalDate dueDateTo, String keyword, String assigneeEmail, Pageable pageable) {
        if (dueDateFrom != null && dueDateTo != null && dueDateFrom.isAfter(dueDateTo)) {
            throw new IllegalArgumentException("Due date from cannot be after due date to");
        }
        if (projectId != null) {
            projectService.findProjectEntity(projectId);
        }
        Specification<Task> spec = TaskSpecification.filterTasks(projectId, status, dueDateFrom, dueDateTo, keyword, assigneeEmail);
        Page<Task> taskPage = taskRepository.findAll(spec, pageable);
        return taskPage.map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public TaskResponse getTaskById(Long taskId) {
        Task task = findTaskEntity(taskId);
        return mapToResponse(task);
    }

    public TaskResponse updateTask(Long taskId, TaskRequest request) {
        Task task = findTaskEntity(taskId);
        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        if (request.getStatus() != null) {
            task.setStatus(request.getStatus());
        }
        task.setDueDate(request.getDueDate());
        if (request.getAssigneeEmail() != null) {
            task.setAssigneeEmail(request.getAssigneeEmail());
        }
        Task updated = taskRepository.save(task);
        return mapToResponse(updated);
    }

    public void deleteTask(Long taskId) {
        Task task = findTaskEntity(taskId);
        taskRepository.delete(task);
    }

    public TaskResponse assignTask(Long taskId, AssignTaskRequest request) {
        Task task = findTaskEntity(taskId);
        task.setAssigneeEmail(request.getEmail());
        Task updated = taskRepository.save(task);
        return mapToResponse(updated);
    }

    public Task findTaskEntity(Long taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));
    }

    public TaskResponse mapToResponse(Task task) {
        Long projectId = task.getProject() != null ? task.getProject().getId() : null;
        return new TaskResponse(
                task.getId(),
                projectId,
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getDueDate(),
                task.getAssigneeEmail()
        );
    }
}
