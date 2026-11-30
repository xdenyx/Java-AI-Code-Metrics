package com.research.tasktracker.service;

import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final ProjectService projectService;

    public TaskService(TaskRepository taskRepository, ProjectService projectService) {
        this.taskRepository = taskRepository;
        this.projectService = projectService;
    }

    @Transactional
    public TaskResponse create(Long projectId, TaskRequest request) {
        Project project = projectService.getEntity(projectId);
        Task task = new Task();
        task.setProject(project);
        applyRequest(task, request);
        return toResponse(taskRepository.save(task));
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> findByProject(Long projectId) {
        projectService.getEntity(projectId);
        List<TaskResponse> result = new ArrayList<>();
        for (Task task : taskRepository.findByProjectId(projectId)) {
            result.add(toResponse(task));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public TaskResponse findById(Long id) {
        return toResponse(getEntity(id));
    }

    @Transactional
    public TaskResponse update(Long id, TaskRequest request) {
        Task task = getEntity(id);
        applyRequest(task, request);
        return toResponse(taskRepository.save(task));
    }

    @Transactional
    public TaskResponse assign(Long id, String email) {
        Task task = getEntity(id);
        task.setAssigneeEmail(email);
        return toResponse(taskRepository.save(task));
    }

    @Transactional
    public void delete(Long id) {
        Task task = getEntity(id);
        taskRepository.delete(task);
    }

    private Task getEntity(Long id) {
        return taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id " + id));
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
    }

    private TaskResponse toResponse(Task task) {
        TaskResponse response = new TaskResponse();
        response.setId(task.getId());
        response.setProjectId(task.getProject().getId());
        response.setTitle(task.getTitle());
        response.setDescription(task.getDescription());
        response.setStatus(task.getStatus());
        response.setDueDate(task.getDueDate());
        response.setAssigneeEmail(task.getAssigneeEmail());
        return response;
    }
}
