package com.research.tasktracker.service;

import com.research.tasktracker.dto.LabelRequest;
import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.dto.LabelUsageResponse;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.mapper.DtoMapper;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Service
@Transactional
public class LabelService {

    private static final Pattern COLOR_PATTERN = Pattern.compile("^#([A-Fa-f0-9]{6})$");

    private final LabelRepository labelRepository;
    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final MembershipService membershipService;

    public LabelService(LabelRepository labelRepository,
                        ProjectRepository projectRepository,
                        TaskRepository taskRepository,
                        MembershipService membershipService) {
        this.labelRepository = labelRepository;
        this.projectRepository = projectRepository;
        this.taskRepository = taskRepository;
        this.membershipService = membershipService;
    }

    public LabelResponse create(Long projectId, LabelRequest request) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
        membershipService.requireAccess(projectId);
        validate(request);
        String name = request.getName().trim();
        if (labelRepository.existsByProjectIdAndNameIgnoreCase(projectId, name)) {
            throw new IllegalArgumentException("A label with name '" + name + "' already exists in this project");
        }
        Label label = new Label();
        label.setProject(project);
        label.setName(name);
        label.setColor(normalizeColor(request.getColor()));
        label.setCreatedAt(LocalDateTime.now());
        Label saved = labelRepository.save(label);
        return DtoMapper.toLabelResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<LabelResponse> findByProject(Long projectId) {
        projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
        membershipService.requireAccess(projectId);
        List<Label> labels = labelRepository.findByProjectIdOrderByNameAsc(projectId);
        List<LabelResponse> responses = new ArrayList<>();
        for (Label label : labels) {
            responses.add(DtoMapper.toLabelResponse(label));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public LabelResponse findById(Long id) {
        Label label = getLabelOrThrow(id);
        requireLabelAccess(label);
        return DtoMapper.toLabelResponse(label);
    }

    public LabelResponse update(Long id, LabelRequest request) {
        Label label = getLabelOrThrow(id);
        requireLabelAccess(label);
        validate(request);
        String name = request.getName().trim();
        Long projectId = label.getProject() == null ? null : label.getProject().getId();
        if (projectId == null) {
            throw new IllegalArgumentException("Label is not associated with a project");
        }
        if (label.getName() == null || !label.getName().equalsIgnoreCase(name)) {
            if (labelRepository.existsByProjectIdAndNameIgnoreCase(projectId, name)) {
                throw new IllegalArgumentException("A label with name '" + name + "' already exists in this project");
            }
        }
        label.setName(name);
        label.setColor(normalizeColor(request.getColor()));
        Label saved = labelRepository.save(label);
        return DtoMapper.toLabelResponse(saved);
    }

    public void delete(Long id) {
        Label label = getLabelOrThrow(id);
        requireLabelAccess(label);
        List<Task> tasks = taskRepository.findByLabelsId(id);
        if (tasks != null) {
            for (Task task : tasks) {
                if (task.getLabels().remove(label)) {
                    taskRepository.save(task);
                }
            }
        }
        taskRepository.flush();
        labelRepository.delete(label);
    }

    public TaskResponse addLabelToTask(Long taskId, Long labelId) {
        Task task = getTaskOrThrow(taskId);
        requireTaskAccess(task);
        Label label = getLabelOrThrow(labelId);
        if (label.getProject() == null || !task.getProject().getId().equals(label.getProject().getId())) {
            throw new IllegalArgumentException("Label does not belong to the same project as the task");
        }
        if (!task.getLabels().contains(label)) {
            task.getLabels().add(label);
            taskRepository.save(task);
        }
        return DtoMapper.toTaskResponse(task);
    }

    public void removeLabelFromTask(Long taskId, Long labelId) {
        Task task = getTaskOrThrow(taskId);
        requireTaskAccess(task);
        Label label = getLabelOrThrow(labelId);
        if (!task.getLabels().remove(label)) {
            throw new ResourceNotFoundException(
                    "Label " + labelId + " is not assigned to task " + taskId);
        }
        taskRepository.save(task);
    }

    @Transactional(readOnly = true)
    public List<LabelResponse> findLabelsForTask(Long taskId) {
        Task task = getTaskOrThrow(taskId);
        requireTaskAccess(task);
        return DtoMapper.toLabelResponses(task.getLabels());
    }

    @Transactional(readOnly = true)
    public List<LabelUsageResponse> usageForProject(Long projectId) {
        projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
        membershipService.requireAccess(projectId);
        List<Label> labels = labelRepository.findByProjectIdOrderByNameAsc(projectId);
        List<LabelUsageResponse> responses = new ArrayList<>();
        for (Label label : labels) {
            responses.add(buildUsage(label));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public LabelUsageResponse usageForLabel(Long labelId) {
        Label label = getLabelOrThrow(labelId);
        requireLabelAccess(label);
        return buildUsage(label);
    }

    private LabelUsageResponse buildUsage(Label label) {
        LabelUsageResponse response = new LabelUsageResponse();
        response.setLabelId(label.getId());
        if (label.getProject() != null) {
            response.setProjectId(label.getProject().getId());
        }
        response.setName(label.getName());
        response.setColor(label.getColor());
        response.setTaskCount(taskRepository.countByLabelsId(label.getId()));
        return response;
    }

    private void requireLabelAccess(Label label) {
        if (label.getProject() != null && label.getProject().getId() != null) {
            membershipService.requireAccess(label.getProject().getId());
        }
    }

    private void requireTaskAccess(Task task) {
        if (task.getProject() == null || task.getProject().getId() == null) {
            throw new IllegalArgumentException("Task is not associated with a project");
        }
        membershipService.requireAccess(task.getProject().getId());
    }

    private void validate(LabelRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Label request must not be null");
        }
        if (request.getName() == null || request.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Label name must not be blank");
        }
        if (request.getColor() == null || !COLOR_PATTERN.matcher(request.getColor().trim()).matches()) {
            throw new IllegalArgumentException("Color must be a hex value like #FFAA00");
        }
    }

    private String normalizeColor(String color) {
        return color.trim().toUpperCase();
    }

    private Label getLabelOrThrow(Long id) {
        return labelRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Label not found with id: " + id));
    }

    private Task getTaskOrThrow(Long id) {
        return taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + id));
    }
}
