package com.research.tasktracker.service;

import com.research.tasktracker.dto.LabelRequest;
import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.dto.LabelUsageStatsResponse;
import com.research.tasktracker.dto.ProjectLabelStatsResponse;
import com.research.tasktracker.exception.DuplicateResourceException;
import com.research.tasktracker.exception.ResourceNotFoundException;
import com.research.tasktracker.model.AuditAction;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.RecurringTaskTemplate;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.RecurringTaskTemplateRepository;
import com.research.tasktracker.repository.TaskRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class LabelService {

    private static final Pattern HEX_COLOR_PATTERN = Pattern.compile("^#[0-9A-Fa-f]{6}$");

    private final LabelRepository labelRepository;
    private final ProjectService projectService;
    private final TaskRepository taskRepository;
    private final AuditLogService auditLogService;
    private final RecurringTaskTemplateRepository recurringTaskTemplateRepository;

    public LabelService(
            LabelRepository labelRepository,
            ProjectService projectService,
            TaskRepository taskRepository,
            AuditLogService auditLogService) {
        this(labelRepository, projectService, taskRepository, auditLogService, null);
    }

    @Autowired
    public LabelService(
            LabelRepository labelRepository,
            ProjectService projectService,
            TaskRepository taskRepository,
            AuditLogService auditLogService,
            RecurringTaskTemplateRepository recurringTaskTemplateRepository) {
        this.labelRepository = labelRepository;
        this.projectService = projectService;
        this.taskRepository = taskRepository;
        this.auditLogService = auditLogService;
        this.recurringTaskTemplateRepository = recurringTaskTemplateRepository;
    }

    public LabelResponse createLabel(Long projectId, LabelRequest request) {
        Project project = projectService.findProjectEntityById(projectId);
        validateLabelRequest(request);

        String normalizedName = request.getName().trim();
        String normalizedColor = request.getColor().trim().toUpperCase();

        if (labelRepository.existsByProjectIdAndNameIgnoreCase(projectId, normalizedName)) {
            throw new DuplicateResourceException(
                    "Label with name '" + normalizedName + "' already exists in project " + projectId
            );
        }

        Label label = new Label(project, normalizedName, normalizedColor);
        Label saved = labelRepository.save(label);
        if (project.getLabels() != null) {
            project.getLabels().add(saved);
        }

        if (auditLogService != null) {
            auditLogService.record(
                    "Label",
                    saved.getId(),
                    AuditAction.CREATE,
                    "Created label name='" + saved.getName() + "', color=" + saved.getColor() + " in projectId=" + projectId
            );
        }

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<LabelResponse> getLabelsByProjectId(Long projectId) {
        projectService.findProjectEntityById(projectId);
        List<Label> labels = labelRepository.findByProjectIdOrderByNameAscIdAsc(projectId);
        List<LabelResponse> responses = new ArrayList<>();
        for (Label label : labels) {
            responses.add(mapToResponse(label));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public LabelResponse getLabelById(Long labelId) {
        Label label = findLabelEntityById(labelId);
        return mapToResponse(label);
    }

    public LabelResponse updateLabel(Long labelId, LabelRequest request) {
        Label label = findLabelEntityById(labelId);
        validateLabelRequest(request);

        String normalizedName = request.getName().trim();
        String normalizedColor = request.getColor().trim().toUpperCase();
        Long projectId = label.getProject() != null ? label.getProject().getId() : null;

        if (projectId != null && labelRepository.existsByProjectIdAndNameIgnoreCaseAndIdNot(projectId, normalizedName, labelId)) {
            throw new DuplicateResourceException(
                    "Label with name '" + normalizedName + "' already exists in project " + projectId
            );
        }

        String oldName = label.getName();
        String oldColor = label.getColor();
        label.setName(normalizedName);
        label.setColor(normalizedColor);
        Label updated = labelRepository.save(label);

        if (auditLogService != null) {
            auditLogService.record(
                    "Label",
                    updated.getId(),
                    AuditAction.UPDATE,
                    "Updated label name from '" + oldName + "' to '" + updated.getName()
                            + "', color from " + oldColor + " to " + updated.getColor()
            );
        }

        return mapToResponse(updated);
    }

    public void deleteLabel(Long labelId) {
        Label label = findLabelEntityById(labelId);
        String labelName = label.getName();

        if (label.getTasks() != null) {
            for (Task task : new ArrayList<>(label.getTasks())) {
                if (task != null && task.getLabels() != null) {
                    task.getLabels().removeIf(l -> Objects.equals(l.getId(), labelId));
                    taskRepository.save(task);
                }
            }
            label.getTasks().clear();
        }

        if (recurringTaskTemplateRepository != null) {
            List<RecurringTaskTemplate> templates = recurringTaskTemplateRepository.findByLabelId(labelId);
            if (templates != null) {
                for (RecurringTaskTemplate template : templates) {
                    if (template != null && template.getLabels() != null) {
                        template.getLabels().removeIf(l -> Objects.equals(l.getId(), labelId));
                        recurringTaskTemplateRepository.save(template);
                    }
                }
            }
        }

        if (label.getProject() != null && label.getProject().getLabels() != null) {
            label.getProject().getLabels().removeIf(l -> Objects.equals(l.getId(), labelId));
        }

        labelRepository.delete(label);

        if (auditLogService != null) {
            auditLogService.record(
                    "Label",
                    labelId,
                    AuditAction.DELETE,
                    "Deleted label name='" + labelName + "'"
            );
        }
    }

    @Transactional(readOnly = true)
    public ProjectLabelStatsResponse getProjectLabelStats(Long projectId) {
        return getProjectLabelStats(projectId, LocalDate.now());
    }

    @Transactional(readOnly = true)
    public ProjectLabelStatsResponse getProjectLabelStats(Long projectId, LocalDate referenceDate) {
        Project project = projectService.findProjectEntityById(projectId);
        List<Label> labels = labelRepository.findByProjectIdOrderByNameAscIdAsc(projectId);
        List<Task> tasks = taskRepository.findByProjectId(projectId);

        LocalDate effectiveDate = referenceDate != null ? referenceDate : LocalDate.now();
        int totalTasks = tasks != null ? tasks.size() : 0;
        int labeledTaskCount = 0;
        if (tasks != null) {
            for (Task task : tasks) {
                if (task != null && task.getLabels() != null && !task.getLabels().isEmpty()) {
                    labeledTaskCount++;
                }
            }
        }
        int unlabeledTaskCount = totalTasks - labeledTaskCount;

        List<LabelUsageStatsResponse> statsList = new ArrayList<>();
        for (Label label : labels) {
            int taskCount = 0;
            int todoCount = 0;
            int inProgressCount = 0;
            int doneCount = 0;
            int overdueCount = 0;

            if (tasks != null) {
                for (Task task : tasks) {
                    if (task != null && taskHasLabel(task, label.getId())) {
                        taskCount++;
                        if (task.getStatus() == TaskStatus.TODO) {
                            todoCount++;
                        } else if (task.getStatus() == TaskStatus.IN_PROGRESS) {
                            inProgressCount++;
                        } else if (task.getStatus() == TaskStatus.DONE) {
                            doneCount++;
                        }
                        if (task.getDueDate() != null
                                && task.getStatus() != TaskStatus.DONE
                                && task.getDueDate().isBefore(effectiveDate)) {
                            overdueCount++;
                        }
                    }
                }
            }

            double usagePercentage = 0.0;
            if (totalTasks > 0) {
                usagePercentage = BigDecimal.valueOf((taskCount * 100.0) / totalTasks)
                        .setScale(2, RoundingMode.HALF_UP)
                        .doubleValue();
            }

            statsList.add(new LabelUsageStatsResponse(
                    label.getId(),
                    label.getName(),
                    label.getColor(),
                    taskCount,
                    todoCount,
                    inProgressCount,
                    doneCount,
                    overdueCount,
                    usagePercentage
            ));
        }

        statsList.sort(Comparator.comparingInt(LabelUsageStatsResponse::getTaskCount).reversed()
                .thenComparing(LabelUsageStatsResponse::getName, String.CASE_INSENSITIVE_ORDER));

        return new ProjectLabelStatsResponse(
                project.getId(),
                project.getName(),
                labels.size(),
                totalTasks,
                labeledTaskCount,
                unlabeledTaskCount,
                statsList
        );
    }

    @Transactional(readOnly = true)
    public Label findLabelEntityById(Long labelId) {
        return labelRepository.findById(labelId)
                .orElseThrow(() -> new ResourceNotFoundException("Label not found with id: " + labelId));
    }

    private boolean taskHasLabel(Task task, Long labelId) {
        if (task.getLabels() == null || labelId == null) {
            return false;
        }
        for (Label l : task.getLabels()) {
            if (l != null && Objects.equals(l.getId(), labelId)) {
                return true;
            }
        }
        return false;
    }

    private void validateLabelRequest(LabelRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Label request is required");
        }
        if (request.getName() == null || request.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Label name is required");
        }
        if (request.getName().trim().length() > 50) {
            throw new IllegalArgumentException("Label name must not exceed 50 characters");
        }
        if (request.getColor() == null || !HEX_COLOR_PATTERN.matcher(request.getColor().trim()).matches()) {
            throw new IllegalArgumentException("Color must be a valid 6-digit hex color code (e.g., #FF5733)");
        }
    }

    public LabelResponse mapToResponse(Label label) {
        Long projectId = label.getProject() != null ? label.getProject().getId() : null;
        int taskCount = label.getTasks() != null ? label.getTasks().size() : 0;
        return new LabelResponse(
                label.getId(),
                projectId,
                label.getName(),
                label.getColor(),
                label.getCreatedAt(),
                taskCount
        );
    }
}