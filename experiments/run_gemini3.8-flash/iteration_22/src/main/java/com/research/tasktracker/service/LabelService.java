package com.research.tasktracker.service;

import com.research.tasktracker.dto.LabelRequest;
import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.dto.LabelStatsResponse;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class LabelService {

    private final LabelRepository labelRepository;
    private final ProjectService projectService;
    private final TaskRepository taskRepository;
    private final AuditLogService auditLogService;
    private final TaskService taskService;

    public LabelService(LabelRepository labelRepository,
                        ProjectService projectService,
                        TaskRepository taskRepository,
                        AuditLogService auditLogService,
                        TaskService taskService) {
        this.labelRepository = labelRepository;
        this.projectService = projectService;
        this.taskRepository = taskRepository;
        this.auditLogService = auditLogService;
        this.taskService = taskService;
    }

    public LabelResponse createLabel(Long projectId, LabelRequest request) {
        Project project = projectService.findProjectEntity(projectId);
        validateName(request.getName());
        validateColor(request.getColor());

        String trimmedName = request.getName().trim();
        if (labelRepository.existsByProjectIdAndNameIgnoreCase(projectId, trimmedName)) {
            throw new IllegalArgumentException("Label with name '" + trimmedName + "' already exists in project");
        }

        Label label = new Label(project, trimmedName, request.getColor().trim().toUpperCase());
        project.addLabel(label);
        Label saved = labelRepository.save(label);

        auditLogService.log("Label", saved.getId(), "CREATE", "Created label: " + saved.getName() + " in project id: " + projectId);
        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<LabelResponse> getLabelsByProjectId(Long projectId) {
        projectService.findProjectEntity(projectId);
        List<Label> labels = labelRepository.findByProjectIdOrderByNameAsc(projectId);
        List<LabelResponse> responses = new ArrayList<LabelResponse>();
        for (Label label : labels) {
            responses.add(mapToResponse(label));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public LabelResponse getLabelById(Long labelId) {
        Label label = findLabelEntity(labelId);
        return mapToResponse(label);
    }

    @Transactional(readOnly = true)
    public LabelResponse getLabelById(Long projectId, Long labelId) {
        if (projectId != null) {
            projectService.findProjectEntity(projectId);
        }
        Label label = findLabelEntity(labelId);
        if (projectId != null && !label.getProject().getId().equals(projectId)) {
            throw new ResourceNotFoundException("Label with id " + labelId + " does not belong to project " + projectId);
        }
        return mapToResponse(label);
    }

    public LabelResponse updateLabel(Long labelId, LabelRequest request) {
        Label label = findLabelEntity(labelId);
        validateName(request.getName());
        validateColor(request.getColor());

        String trimmedName = request.getName().trim();
        if (labelRepository.existsByProjectIdAndNameIgnoreCaseAndIdNot(label.getProject().getId(), trimmedName, labelId)) {
            throw new IllegalArgumentException("Label with name '" + trimmedName + "' already exists in project");
        }

        label.setName(trimmedName);
        label.setColor(request.getColor().trim().toUpperCase());
        Label updated = labelRepository.save(label);

        auditLogService.log("Label", updated.getId(), "UPDATE", "Updated label: " + updated.getName());
        return mapToResponse(updated);
    }

    public void deleteLabel(Long labelId) {
        Label label = findLabelEntity(labelId);
        Long id = label.getId();
        String name = label.getName();

        for (Task task : new ArrayList<Task>(label.getTasks())) {
            task.removeLabel(label);
            taskRepository.save(task);
        }
        if (label.getProject() != null && label.getProject().getLabels() != null) {
            label.getProject().getLabels().remove(label);
        }

        labelRepository.delete(label);
        auditLogService.log("Label", id, "DELETE", "Deleted label: " + name);
    }

    @Transactional(readOnly = true)
    public List<LabelStatsResponse> getLabelUsageStats(Long projectId) {
        projectService.findProjectEntity(projectId);
        List<Label> labels = labelRepository.findByProjectIdOrderByNameAsc(projectId);
        List<LabelStatsResponse> stats = new ArrayList<LabelStatsResponse>();
        for (Label label : labels) {
            int total = label.getTasks() != null ? label.getTasks().size() : 0;
            int completed = 0;
            if (label.getTasks() != null) {
                for (Task t : label.getTasks()) {
                    if (t.getStatus() == TaskStatus.DONE) {
                        completed++;
                    }
                }
            }
            stats.add(new LabelStatsResponse(
                    label.getId(),
                    label.getName(),
                    label.getColor(),
                    total,
                    completed,
                    total - completed
            ));
        }
        return stats;
    }

    public TaskResponse addLabelToTask(Long taskId, Long labelId, String labelName) {
        Task task = taskService.findTaskEntity(taskId);
        Label label;
        if (labelId != null) {
            label = findLabelEntity(labelId);
        } else if (labelName != null && !labelName.trim().isEmpty()) {
            label = labelRepository.findByProjectIdAndNameIgnoreCase(task.getProject().getId(), labelName.trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Label not found with name: " + labelName));
        } else {
            throw new IllegalArgumentException("Label ID or Name must be provided");
        }

        if (!label.getProject().getId().equals(task.getProject().getId())) {
            throw new IllegalArgumentException("Label belongs to a different project");
        }

        task.addLabel(label);
        Task updated = taskRepository.save(task);
        auditLogService.log("Task", task.getId(), "ADD_LABEL", "Added label: " + label.getName() + " to task: " + task.getTitle());
        return taskService.mapToResponse(updated);
    }

    public TaskResponse removeLabelFromTask(Long taskId, Long labelId) {
        Task task = taskService.findTaskEntity(taskId);
        Label label = findLabelEntity(labelId);

        task.removeLabel(label);
        Task updated = taskRepository.save(task);
        auditLogService.log("Task", task.getId(), "REMOVE_LABEL", "Removed label: " + label.getName() + " from task: " + task.getTitle());
        return taskService.mapToResponse(updated);
    }

    @Transactional(readOnly = true)
    public List<LabelResponse> getTaskLabels(Long taskId) {
        Task task = taskService.findTaskEntity(taskId);
        List<LabelResponse> responses = new ArrayList<LabelResponse>();
        if (task.getLabels() != null) {
            for (Label l : task.getLabels()) {
                responses.add(mapToResponse(l));
            }
        }
        return responses;
    }

    public Label findLabelEntity(Long labelId) {
        return labelRepository.findById(labelId)
                .orElseThrow(() -> new ResourceNotFoundException("Label not found with id: " + labelId));
    }

    private void validateName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Label name cannot be empty");
        }
    }

    private void validateColor(String color) {
        if (color == null || !color.matches("^#([A-Fa-f0-9]{6}|[A-Fa-f0-9]{3})$")) {
            throw new IllegalArgumentException("Invalid color format. Hex color must be like #RGB or #RRGGBB");
        }
    }

    public LabelResponse mapToResponse(Label label) {
        int taskCount = label.getTasks() != null ? label.getTasks().size() : 0;
        return new LabelResponse(
                label.getId(),
                label.getProject() != null ? label.getProject().getId() : null,
                label.getName(),
                label.getColor(),
                label.getCreatedAt(),
                taskCount
        );
    }
}
