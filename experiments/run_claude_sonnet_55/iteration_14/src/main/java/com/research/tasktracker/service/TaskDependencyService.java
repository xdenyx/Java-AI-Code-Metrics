package com.research.tasktracker.service;

import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskDependency;
import com.research.tasktracker.repository.TaskDependencyRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class TaskDependencyService {

    private final TaskRepository taskRepository;
    private final TaskDependencyRepository dependencyRepository;
    private final TaskService taskService;
    private final AuditService auditService;

    public TaskDependencyService(TaskRepository taskRepository,
                                 TaskDependencyRepository dependencyRepository,
                                 TaskService taskService, AuditService auditService) {
        this.taskRepository = taskRepository;
        this.dependencyRepository = dependencyRepository;
        this.taskService = taskService;
        this.auditService = auditService;
    }

    @Transactional
    public TaskResponse addBlocker(Long taskId, Long blockerId) {
        Task task = getEntity(taskId);
        if (blockerId == null) {
            throw new InvalidRequestException("blockerId is required");
        }
        if (taskId.equals(blockerId)) {
            throw new InvalidRequestException("A task cannot block itself");
        }
        Task blocker = getEntity(blockerId);
        if (!task.getProject().getId().equals(blocker.getProject().getId())) {
            throw new InvalidRequestException("Blocker must belong to the same project");
        }
        if (dependencyRepository.findByTaskIdAndBlockerId(taskId, blockerId).isPresent()) {
            throw new DuplicateResourceException("Task " + taskId + " is already blocked by " + blockerId);
        }
        if (wouldCreateCycle(taskId, blockerId)) {
            throw new InvalidRequestException("Circular blocker dependency detected");
        }
        dependencyRepository.save(new TaskDependency(taskId, blockerId));
        auditService.record("Task", taskId, "ADD_BLOCKER", "blockerId=" + blockerId);
        return taskService.findById(taskId);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> listBlockers(Long taskId) {
        getEntity(taskId);
        List<TaskResponse> result = new ArrayList<>();
        for (TaskDependency d : dependencyRepository.findByTaskId(taskId)) {
            result.add(taskService.findById(d.getBlockerId()));
        }
        return result;
    }

    @Transactional
    public void removeBlocker(Long taskId, Long blockerId) {
        getEntity(taskId);
        TaskDependency dep = dependencyRepository.findByTaskIdAndBlockerId(taskId, blockerId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Task " + taskId + " is not blocked by " + blockerId));
        dependencyRepository.delete(dep);
        auditService.record("Task", taskId, "REMOVE_BLOCKER", "blockerId=" + blockerId);
    }

    /**
     * Adding "taskId is blocked by blockerId" creates a cycle when taskId is already
     * reachable by following the blocker chain starting at blockerId.
     */
    boolean wouldCreateCycle(Long taskId, Long blockerId) {
        Deque<Long> stack = new ArrayDeque<>();
        Set<Long> visited = new HashSet<>();
        stack.push(blockerId);
        while (!stack.isEmpty()) {
            Long current = stack.pop();
            if (current.equals(taskId)) {
                return true;
            }
            if (!visited.add(current)) {
                continue;
            }
            for (TaskDependency d : dependencyRepository.findByTaskId(current)) {
                stack.push(d.getBlockerId());
            }
        }
        return false;
    }

    private Task getEntity(Long id) {
        return taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id " + id));
    }
}
