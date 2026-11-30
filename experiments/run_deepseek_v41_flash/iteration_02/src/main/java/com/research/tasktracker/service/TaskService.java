package com.research.tasktracker.service;

import com.research.tasktracker.dto.AssigneeRequest;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.mapper.DtoMapper;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class TaskService {

    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;

    public TaskService(TaskRepository taskRepository, ProjectRepository projectRepository) {
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> findAll() {
        return DtoMapper.toTaskResponses(taskRepository.findAll());
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> findByProjectId(Long projectId) {
        return DtoMapper.toTaskResponses(taskRepository.findByProjectId(projectId));
    }

    @Transactional(readOnly = true)
    public TaskResponse findById(Long id) {
        Task task = getTaskOrThrow(id);
        return DtoMapper.toTaskResponse(task);
    }

    public TaskResponse create(Long projectId, TaskRequest request) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
        Task task = new Task();
        task.setProject(project);
        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        task.setStatus(request.getStatus() == null ? TaskStatus.TODO : request.getStatus());
        task.setDueDate(request.getDueDate());
        Task saved = taskRepository.save(task);
        return DtoMapper.toTaskResponse(saved);
    }

    public TaskResponse update(Long id, TaskRequest request) {
        Task task = getTaskOrThrow(id);
        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        if (request.getStatus() != null) {
            task.setStatus(request.getStatus());
        }
        task.setDueDate(request.getDueDate());
        Task saved = taskRepository.save(task);
        return DtoMapper.toTaskResponse(saved);
    }

    public void delete(Long id) {
        Task task = getTaskOrThrow(id);
        taskRepository.delete(task);
    }

    public TaskResponse assignTask(Long id, AssigneeRequest request) {
        Task task = getTaskOrThrow(id);
        task.setAssigneeEmail(request.getEmail());
        Task saved = taskRepository.save(task);
        return DtoMapper.toTaskResponse(saved);
    }

    public TaskResponse assignTask(Long id, String email) {
        AssigneeRequest request = new AssigneeRequest(email);
        return assignTask(id, request);
    }

    private Task getTaskOrThrow(Long id) {
        return taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + id));
    }
}
