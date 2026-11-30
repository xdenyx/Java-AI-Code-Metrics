package com.research.tasktracker.service;

import com.research.tasktracker.dto.LabelStatsDto;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class LabelService {

    private final LabelRepository labelRepository;
    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final ProjectService projectService;
    private final AuditService auditService;

    public LabelService(LabelRepository labelRepository, ProjectRepository projectRepository,
                        TaskRepository taskRepository, ProjectService projectService, AuditService auditService) {
        this.labelRepository = labelRepository;
        this.projectRepository = projectRepository;
        this.taskRepository = taskRepository;
        this.projectService = projectService;
        this.auditService = auditService;
    }

    public List<Label> getLabelsByProjectId(Long projectId) {
        if (!projectRepository.existsById(projectId)) {
            throw new RuntimeException("Project not found with id: " + projectId);
        }
        validateProjectMembership(projectId);
        return labelRepository.findByProjectId(projectId);
    }

    public Label createLabel(Long projectId, Label label) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new RuntimeException("Project not found with id: " + projectId));

        validateProjectMembership(projectId);
        if (!isCurrentUserAdmin() && !projectService.isUserMaintainerOrOwner(projectId, getCurrentUserEmail())) {
            throw new SecurityException("Unauthorized to create labels in this project");
        }

        if (labelRepository.findByProjectIdAndName(projectId, label.getName()).isPresent()) {
            throw new IllegalArgumentException("Label with name '" + label.getName() + "' already exists in this project");
        }

        label.setProject(project);
        Label saved = labelRepository.save(label);
        auditService.log("CREATE", "Label", saved.getId(), "Created label: " + saved.getName() + " in project " + projectId);
        return saved;
    }

    public Label updateLabel(Long labelId, Label labelDetails) {
        Label label = labelRepository.findById(labelId)
                .orElseThrow(() -> new RuntimeException("Label not found with id: " + labelId));

        Long projectId = label.getProject().getId();
        validateProjectMembership(projectId);
        if (!isCurrentUserAdmin() && !projectService.isUserMaintainerOrOwner(projectId, getCurrentUserEmail())) {
            throw new SecurityException("Unauthorized to update labels in this project");
        }

        Optional<Label> existingName = labelRepository.findByProjectIdAndName(projectId, labelDetails.getName());
        if (existingName.isPresent() && !existingName.get().getId().equals(labelId)) {
            throw new IllegalArgumentException("Label with name '" + labelDetails.getName() + "' already exists in this project");
        }

        label.setName(labelDetails.getName());
        label.setHexColor(labelDetails.getHexColor());
        Label updated = labelRepository.save(label);
        auditService.log("UPDATE", "Label", updated.getId(), "Updated label: " + updated.getName());
        return updated;
    }

    public void deleteLabel(Long labelId) {
        Label label = labelRepository.findById(labelId)
                .orElseThrow(() -> new RuntimeException("Label not found with id: " + labelId));

        Long projectId = label.getProject().getId();
        validateProjectMembership(projectId);
        if (!isCurrentUserAdmin() && !projectService.isUserMaintainerOrOwner(projectId, getCurrentUserEmail())) {
            throw new SecurityException("Unauthorized to delete labels in this project");
        }

        for (Task task : label.getTasks()) {
            task.getLabels().remove(label);
            taskRepository.save(task);
        }

        labelRepository.delete(label);
        auditService.log("DELETE", "Label", labelId, "Deleted label with id: " + labelId);
    }

    public Task addLabelToTask(Long taskId, Long labelId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("Task not found with id: " + taskId));
        Label label = labelRepository.findById(labelId)
                .orElseThrow(() -> new RuntimeException("Label not found with id: " + labelId));

        if (task.getProject() != null) {
            validateProjectMembership(task.getProject().getId());
        }
        if (label.getProject() != null && task.getProject() != null && !label.getProject().getId().equals(task.getProject().getId())) {
            throw new IllegalArgumentException("Task and label must belong to the same project");
        }

        task.getLabels().add(label);
        Task updated = taskRepository.save(task);
        auditService.log("UPDATE", "Task", updated.getId(), "Added label " + labelId + " to task " + taskId);
        return updated;
    }

    public Task removeLabelFromTask(Long taskId, Long labelId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("Task not found with id: " + taskId));
        Label label = labelRepository.findById(labelId)
                .orElseThrow(() -> new RuntimeException("Label not found with id: " + labelId));

        if (task.getProject() != null) {
            validateProjectMembership(task.getProject().getId());
        }

        task.getLabels().remove(label);
        Task updated = taskRepository.save(task);
        auditService.log("UPDATE", "Task", updated.getId(), "Removed label " + labelId + " from task " + taskId);
        return updated;
    }

    public List<LabelStatsDto> getLabelStats(Long projectId) {
        if (!projectRepository.existsById(projectId)) {
            throw new RuntimeException("Project not found with id: " + projectId);
        }
        validateProjectMembership(projectId);

        List<Label> labels = labelRepository.findByProjectId(projectId);
        return labels.stream().map(label -> {
            long count = label.getTasks().stream().filter(t -> t.getDeletedAt() == null).count();
            return new LabelStatsDto(label.getId(), label.getName(), label.getHexColor(), count);
        }).collect(Collectors.toList());
    }

    private void validateProjectMembership(Long projectId) {
        if (isCurrentUserAdmin()) {
            return;
        }
        String email = getCurrentUserEmail();
        if (!projectService.isUserMemberOfProject(projectId, email)) {
            throw new SecurityException("User is not an accepted member of this project");
        }
    }

    private boolean isCurrentUserAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getAuthorities() != null) {
            return auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ADMIN"));
        }
        return false;
    }

    private String getCurrentUserEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getName() != null && !auth.getName().equals("anonymousUser")) {
            return auth.getName();
        }
        return "system@research.com";
    }
}
