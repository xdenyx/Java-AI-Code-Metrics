package com.research.tasktracker.service;

import com.research.tasktracker.dto.LabelRequest;
import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.dto.LabelStatsResponse;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskLabel;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.TaskLabelRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class LabelService {

    private static final Pattern COLOR = Pattern.compile("^#[0-9A-Fa-f]{6}$");

    private final LabelRepository labels;
    private final TaskLabelRepository taskLabels;
    private final ProjectRepository projects;
    private final TaskRepository tasks;
    private final AuditService auditService;

    public LabelService(LabelRepository labels, TaskLabelRepository taskLabels,
                        ProjectRepository projects, TaskRepository tasks,
                        AuditService auditService) {
        this.labels = labels;
        this.taskLabels = taskLabels;
        this.projects = projects;
        this.tasks = tasks;
        this.auditService = auditService;
    }

    @Transactional
    public LabelResponse create(Long projectId, LabelRequest request) {
        requireProject(projectId);
        String name = cleanName(request.getName());
        String color = cleanColor(request.getColor());
        if (labels.findByProjectIdAndNameIgnoreCase(projectId, name).isPresent()) {
            throw new DuplicateResourceException("Label already exists: " + name);
        }
        Label label = new Label();
        label.setProjectId(projectId);
        label.setName(name);
        label.setColor(color);
        Label saved = labels.save(label);
        auditService.record("Label", saved.getId(), "CREATE", "projectId=" + projectId + ", name=" + name);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<LabelResponse> list(Long projectId) {
        requireProject(projectId);
        List<LabelResponse> result = new ArrayList<>();
        for (Label l : labels.findByProjectIdOrderByIdAsc(projectId)) {
            result.add(toResponse(l));
        }
        return result;
    }

    @Transactional
    public LabelResponse update(Long projectId, Long labelId, LabelRequest request) {
        Label label = getLabel(projectId, labelId);
        String name = cleanName(request.getName());
        String color = cleanColor(request.getColor());
        Label clash = labels.findByProjectIdAndNameIgnoreCase(projectId, name).orElse(null);
        if (clash != null && !clash.getId().equals(labelId)) {
            throw new DuplicateResourceException("Label already exists: " + name);
        }
        label.setName(name);
        label.setColor(color);
        Label saved = labels.save(label);
        auditService.record("Label", saved.getId(), "UPDATE", "name=" + name);
        return toResponse(saved);
    }

    @Transactional
    public void delete(Long projectId, Long labelId) {
        Label label = getLabel(projectId, labelId);
        taskLabels.deleteByLabelId(labelId);
        labels.delete(label);
        auditService.record("Label", labelId, "DELETE", "name=" + label.getName());
    }

    @Transactional
    public List<LabelResponse> attach(Long taskId, Long labelId) {
        Task task = getTask(taskId);
        if (labelId == null) {
            throw new InvalidRequestException("labelId is required");
        }
        Label label = labels.findById(labelId)
                .orElseThrow(() -> new ResourceNotFoundException("Label not found with id " + labelId));
        if (!label.getProjectId().equals(task.getProject().getId())) {
            throw new InvalidRequestException("Label must belong to the same project as the task");
        }
        if (taskLabels.existsByTaskIdAndLabelId(taskId, labelId)) {
            throw new DuplicateResourceException("Task already has label " + labelId);
        }
        taskLabels.save(new TaskLabel(taskId, labelId));
        auditService.record("Task", taskId, "ADD_LABEL", "labelId=" + labelId);
        return taskLabelResponses(taskId);
    }

    @Transactional
    public void detach(Long taskId, Long labelId) {
        getTask(taskId);
        TaskLabel link = taskLabels.findByTaskIdAndLabelId(taskId, labelId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Task " + taskId + " does not have label " + labelId));
        taskLabels.delete(link);
        auditService.record("Task", taskId, "REMOVE_LABEL", "labelId=" + labelId);
    }

    @Transactional(readOnly = true)
    public List<LabelResponse> taskLabelResponses(Long taskId) {
        getTask(taskId);
        List<LabelResponse> result = new ArrayList<>();
        for (TaskLabel tl : taskLabels.findByTaskIdOrderByIdAsc(taskId)) {
            Label l = labels.findById(tl.getLabelId()).orElse(null);
            if (l != null) {
                result.add(toResponse(l));
            }
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<Long> labelIdsOfTask(Long taskId) {
        List<Long> ids = new ArrayList<>();
        List<TaskLabel> found = taskLabels.findByTaskIdOrderByIdAsc(taskId);
        if (found != null) {
            for (TaskLabel tl : found) {
                ids.add(tl.getLabelId());
            }
        }
        return ids;
    }

    /**
     * Returns ids of tasks having any (all == false) or all (all == true) of the given labels.
     */
    @Transactional(readOnly = true)
    public Set<Long> taskIdsMatching(Long projectId, List<Long> labelIds, boolean all) {
        Set<Long> distinct = new LinkedHashSet<>(labelIds);
        distinct.remove(null);
        if (distinct.isEmpty()) {
            return Collections.emptySet();
        }
        for (Long id : distinct) {
            getLabel(projectId, id);
        }
        List<Long> found = all
                ? taskLabels.findTaskIdsWithAllLabels(distinct, distinct.size())
                : taskLabels.findTaskIdsWithAnyLabel(distinct);
        return new LinkedHashSet<>(found);
    }

    @Transactional(readOnly = true)
    public List<LabelStatsResponse> stats(Long projectId) {
        requireProject(projectId);
        List<Label> all = labels.findByProjectIdOrderByIdAsc(projectId);
        List<LabelStatsResponse> result = new ArrayList<>();
        if (all.isEmpty()) {
            return result;
        }
        List<Long> ids = new ArrayList<>();
        for (Label l : all) {
            ids.add(l.getId());
        }
        Map<Long, Long> total = toMap(taskLabels.countByLabel(ids));
        Map<Long, Long> open = toMap(taskLabels.countOpenByLabel(ids, TaskStatus.DONE));
        for (Label l : all) {
            LabelStatsResponse r = new LabelStatsResponse();
            r.setLabelId(l.getId());
            r.setName(l.getName());
            r.setColor(l.getColor());
            r.setTaskCount(total.containsKey(l.getId()) ? total.get(l.getId()) : 0L);
            r.setOpenTaskCount(open.containsKey(l.getId()) ? open.get(l.getId()) : 0L);
            result.add(r);
        }
        Collections.sort(result, (a, b) -> {
            int c = Long.compare(b.getTaskCount(), a.getTaskCount());
            return c != 0 ? c : a.getName().compareToIgnoreCase(b.getName());
        });
        return result;
    }

    @Transactional
    public void removeTaskLinks(Long taskId) {
        taskLabels.deleteByTaskId(taskId);
    }

    @Transactional
    public void removeAllForProject(Long projectId) {
        for (Label l : labels.findByProjectIdOrderByIdAsc(projectId)) {
            taskLabels.deleteByLabelId(l.getId());
        }
        labels.deleteByProjectId(projectId);
    }

    private Map<Long, Long> toMap(List<Object[]> rows) {
        Map<Long, Long> map = new HashMap<>();
        if (rows != null) {
            for (Object[] row : rows) {
                map.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
            }
        }
        return map;
    }

    private String cleanName(String name) {
        String n = name == null ? "" : name.trim();
        if (n.isEmpty()) {
            throw new InvalidRequestException("name is required");
        }
        if (n.length() > 50) {
            throw new InvalidRequestException("name must be at most 50 characters");
        }
        return n;
    }

    private String cleanColor(String color) {
        String c = color == null ? "" : color.trim();
        if (!COLOR.matcher(c).matches()) {
            throw new InvalidRequestException("color must be a hex color like #RRGGBB");
        }
        return c.toUpperCase();
    }

    private void requireProject(Long projectId) {
        if (!projects.existsById(projectId)) {
            throw new ResourceNotFoundException("Project not found with id " + projectId);
        }
    }

    private Label getLabel(Long projectId, Long labelId) {
        requireProject(projectId);
        Label label = labels.findById(labelId)
                .orElseThrow(() -> new ResourceNotFoundException("Label not found with id " + labelId));
        if (!projectId.equals(label.getProjectId())) {
            throw new ResourceNotFoundException("Label not found with id " + labelId);
        }
        return label;
    }

    private Task getTask(Long taskId) {
        return tasks.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id " + taskId));
    }

    private LabelResponse toResponse(Label l) {
        LabelResponse r = new LabelResponse();
        r.setId(l.getId());
        r.setProjectId(l.getProjectId());
        r.setName(l.getName());
        r.setColor(l.getColor());
        return r;
    }
}
