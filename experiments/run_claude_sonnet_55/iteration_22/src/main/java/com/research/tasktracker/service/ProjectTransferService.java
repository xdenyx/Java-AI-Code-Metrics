package com.research.tasktracker.service;

import com.research.tasktracker.dto.ImportResultResponse;
import com.research.tasktracker.dto.ImportStrategy;
import com.research.tasktracker.dto.ProjectSnapshot;
import com.research.tasktracker.model.Comment;
import com.research.tasktracker.model.Label;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskDependency;
import com.research.tasktracker.model.TaskLabel;
import com.research.tasktracker.model.TaskPriority;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.CommentRepository;
import com.research.tasktracker.repository.LabelRepository;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskDependencyRepository;
import com.research.tasktracker.repository.TaskLabelRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ProjectTransferService {

    public static final int SNAPSHOT_VERSION = 1;
    public static final int MAX_TASKS = 1000;

    private final ProjectService projectService;
    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final SprintRepository sprintRepository;
    private final LabelRepository labelRepository;
    private final TaskLabelRepository taskLabelRepository;
    private final TaskDependencyRepository dependencyRepository;
    private final CommentRepository commentRepository;
    private final LabelService labelService;
    private final MembershipService membershipService;
    private final AuditService auditService;

    public ProjectTransferService(ProjectService projectService, ProjectRepository projectRepository,
                                  TaskRepository taskRepository, SprintRepository sprintRepository,
                                  LabelRepository labelRepository, TaskLabelRepository taskLabelRepository,
                                  TaskDependencyRepository dependencyRepository,
                                  CommentRepository commentRepository, LabelService labelService,
                                  MembershipService membershipService, AuditService auditService) {
        this.projectService = projectService;
        this.projectRepository = projectRepository;
        this.taskRepository = taskRepository;
        this.sprintRepository = sprintRepository;
        this.labelRepository = labelRepository;
        this.taskLabelRepository = taskLabelRepository;
        this.dependencyRepository = dependencyRepository;
        this.commentRepository = commentRepository;
        this.labelService = labelService;
        this.membershipService = membershipService;
        this.auditService = auditService;
    }

    // ------------------------------------------------------------------ export

    @Transactional(readOnly = true)
    public ProjectSnapshot export(Long projectId) {
        Project project = projectService.getEntity(projectId);
        ProjectSnapshot snap = new ProjectSnapshot();
        snap.setVersion(SNAPSHOT_VERSION);
        snap.setName(project.getName());
        snap.setDescription(project.getDescription());
        snap.setExportedAt(LocalDateTime.now());
        snap.setExportedBy(auditService.currentPrincipal());

        Set<Long> sprintIds = new HashSet<>();
        for (Sprint s : sprintRepository.findByProjectIdOrderByIdAsc(projectId)) {
            ProjectSnapshot.SprintSnap ss = new ProjectSnapshot.SprintSnap();
            ss.setRef(String.valueOf(s.getId()));
            ss.setName(s.getName());
            ss.setStatus(s.getStatus());
            ss.setStartDate(s.getStartDate());
            ss.setEndDate(s.getEndDate());
            snap.getSprints().add(ss);
            sprintIds.add(s.getId());
        }
        Map<Long, String> labelNames = new HashMap<>();
        for (Label l : labelRepository.findByProjectIdOrderByIdAsc(projectId)) {
            ProjectSnapshot.LabelSnap ls = new ProjectSnapshot.LabelSnap();
            ls.setName(l.getName());
            ls.setColor(l.getColor());
            snap.getLabels().add(ls);
            labelNames.put(l.getId(), l.getName());
        }
        List<Task> all = new ArrayList<>();
        Set<Long> taskIds = new HashSet<>();
        for (Task t : taskRepository.findByProjectId(projectId)) {
            if (t.getDeletedAt() == null) {
                all.add(t);
                taskIds.add(t.getId());
            }
        }
        Collections.sort(all, (a, b) -> Long.compare(a.getId(), b.getId()));
        for (Task t : all) {
            ProjectSnapshot.TaskSnap ts = new ProjectSnapshot.TaskSnap();
            ts.setRef(String.valueOf(t.getId()));
            ts.setTitle(t.getTitle());
            ts.setDescription(t.getDescription());
            ts.setStatus(t.getStatus());
            ts.setPriority(t.getPriority());
            ts.setDueDate(t.getDueDate());
            ts.setAssigneeEmail(t.getAssigneeEmail());
            ts.setEstimatedHours(t.getEstimatedHours());
            if (t.getParentId() != null && taskIds.contains(t.getParentId())) {
                ts.setParentRef(String.valueOf(t.getParentId()));
            }
            if (t.getSprintId() != null && sprintIds.contains(t.getSprintId())) {
                ts.setSprintRef(String.valueOf(t.getSprintId()));
            }
            for (TaskLabel tl : taskLabelRepository.findByTaskIdOrderByIdAsc(t.getId())) {
                String n = labelNames.get(tl.getLabelId());
                if (n != null) {
                    ts.getLabels().add(n);
                }
            }
            for (TaskDependency d : dependencyRepository.findByTaskId(t.getId())) {
                if (taskIds.contains(d.getBlockerId())) {
                    ts.getBlockedByRefs().add(String.valueOf(d.getBlockerId()));
                }
            }
            for (Comment c : commentRepository.findByTaskIdOrderByCreatedAtAscIdAsc(t.getId())) {
                if (c.getDeletedAt() != null) {
                    continue;
                }
                ProjectSnapshot.CommentSnap cs = new ProjectSnapshot.CommentSnap();
                cs.setAuthor(c.getAuthor());
                cs.setText(c.getText());
                cs.setCreatedAt(c.getCreatedAt());
                ts.getComments().add(cs);
            }
            snap.getTasks().add(ts);
        }
        auditService.record("Project", projectId, "EXPORT", "tasks=" + all.size());
        return snap;
    }

    // ------------------------------------------------------------------ import

    @Transactional
    public ImportResultResponse importProject(ProjectSnapshot snap, ImportStrategy requested) {
        SecurityUtil.requireAdmin("Only admins can import projects");
        ImportStrategy strategy = requested == null ? ImportStrategy.SKIP : requested;
        if (snap == null) {
            throw new InvalidRequestException("snapshot is required");
        }
        validate(snap);
        String name = snap.getName().trim();
        Project existing = findExisting(name);

        ImportResultResponse result = new ImportResultResponse();
        result.setStrategy(strategy);

        if (existing != null && strategy == ImportStrategy.SKIP) {
            result.setOutcome("SKIPPED");
            result.setProjectId(existing.getId());
            result.setProjectName(existing.getName());
            auditService.record("Project", existing.getId(), "IMPORT_SKIP", "name=" + name);
            return result;
        }

        Project target;
        if (existing != null && strategy == ImportStrategy.OVERWRITE) {
            wipe(existing);
            existing.setName(name);
            existing.setDescription(snap.getDescription());
            target = projectRepository.save(existing);
            result.setOutcome("OVERWRITTEN");
        } else {
            String finalName = existing == null ? name : uniqueName(name);
            Project p = new Project();
            p.setName(finalName);
            p.setDescription(snap.getDescription());
            target = projectRepository.save(p);
            membershipService.addOwner(target.getId(), auditService.currentPrincipal());
            result.setOutcome("CREATED");
        }
        result.setProjectId(target.getId());
        result.setProjectName(target.getName());
        populate(target, snap, result);
        auditService.record("Project", target.getId(), "IMPORT",
                "strategy=" + strategy + ", outcome=" + result.getOutcome() + ", tasks=" + result.getTasks());
        return result;
    }

    private Project findExisting(String name) {
        List<Project> found = projectRepository.findByNameIgnoreCase(name);
        if (found == null) {
            return null;
        }
        for (Project p : found) {
            if (p.getDeletedAt() == null) {
                return p;
            }
        }
        return null;
    }

    private String uniqueName(String name) {
        String candidate = name + " (copy)";
        int n = 2;
        while (findExisting(candidate) != null) {
            candidate = name + " (copy " + n + ")";
            n++;
        }
        return candidate;
    }

    private void wipe(Project project) {
        Long pid = project.getId();
        List<Task> existing = taskRepository.findByProjectId(pid);
        for (Task t : existing) {
            dependencyRepository.deleteByTaskId(t.getId());
            dependencyRepository.deleteByBlockerId(t.getId());
            labelService.removeTaskLinks(t.getId());
        }
        taskRepository.deleteAll(existing);
        taskRepository.flush();
        sprintRepository.deleteByProjectId(pid);
        labelService.removeAllForProject(pid);
    }

    private void populate(Project target, ProjectSnapshot snap, ImportResultResponse result) {
        Long pid = target.getId();
        Map<String, Long> sprintIds = new HashMap<>();
        for (ProjectSnapshot.SprintSnap ss : nz(snap.getSprints())) {
            Sprint s = new Sprint();
            s.setProjectId(pid);
            s.setName(ss.getName().trim());
            s.setStatus(ss.getStatus() == null ? SprintStatus.PLANNED : ss.getStatus());
            s.setStartDate(ss.getStartDate());
            s.setEndDate(ss.getEndDate());
            s.setCreatedAt(LocalDateTime.now());
            sprintIds.put(ss.getRef().trim(), sprintRepository.save(s).getId());
            result.setSprints(result.getSprints() + 1);
        }
        Map<String, Long> labelIds = new HashMap<>();
        for (ProjectSnapshot.LabelSnap ls : nz(snap.getLabels())) {
            Label l = new Label();
            l.setProjectId(pid);
            l.setName(ls.getName().trim());
            l.setColor(ls.getColor().trim().toUpperCase());
            labelIds.put(l.getName().toLowerCase(), labelRepository.save(l).getId());
            result.setLabels(result.getLabels() + 1);
        }
        Map<String, Task> saved = new LinkedHashMap<>();
        for (ProjectSnapshot.TaskSnap ts : nz(snap.getTasks())) {
            Task t = new Task();
            t.setProject(target);
            t.setTitle(ts.getTitle().trim());
            t.setDescription(ts.getDescription());
            t.setStatus(ts.getStatus() == null ? TaskStatus.TODO : ts.getStatus());
            t.setPriority(ts.getPriority() == null ? TaskPriority.MEDIUM : ts.getPriority());
            t.setDueDate(ts.getDueDate());
            t.setAssigneeEmail(ts.getAssigneeEmail());
            t.setEstimatedHours(ts.getEstimatedHours());
            if (ts.getSprintRef() != null) {
                t.setSprintId(sprintIds.get(ts.getSprintRef().trim()));
            }
            saved.put(ts.getRef().trim(), taskRepository.save(t));
            result.setTasks(result.getTasks() + 1);
        }
        for (ProjectSnapshot.TaskSnap ts : nz(snap.getTasks())) {
            Task t = saved.get(ts.getRef().trim());
            if (ts.getParentRef() != null) {
                t.setParentId(saved.get(ts.getParentRef().trim()).getId());
                taskRepository.save(t);
            }
            Set<String> blockers = new LinkedHashSet<>();
            for (String b : nz(ts.getBlockedByRefs())) {
                blockers.add(b.trim());
            }
            for (String b : blockers) {
                dependencyRepository.save(new TaskDependency(t.getId(), saved.get(b).getId()));
            }
            Set<String> names = new LinkedHashSet<>();
            for (String n : nz(ts.getLabels())) {
                names.add(n.trim().toLowerCase());
            }
            for (String n : names) {
                taskLabelRepository.save(new TaskLabel(t.getId(), labelIds.get(n)));
            }
            for (ProjectSnapshot.CommentSnap cs : nz(ts.getComments())) {
                Comment c = new Comment();
                c.setTask(t);
                String author = cs.getAuthor() == null || cs.getAuthor().trim().isEmpty()
                        ? auditService.currentPrincipal() : cs.getAuthor().trim();
                c.setAuthor(author);
                c.setText(cs.getText().trim());
                c.setCreatedAt(cs.getCreatedAt() == null ? LocalDateTime.now() : cs.getCreatedAt());
                commentRepository.save(c);
                result.setComments(result.getComments() + 1);
            }
        }
    }

    // -------------------------------------------------------------- validation

    void validate(ProjectSnapshot s) {
        if (s.getVersion() == null || s.getVersion() != SNAPSHOT_VERSION) {
            throw new InvalidRequestException("Unsupported snapshot version; expected " + SNAPSHOT_VERSION);
        }
        String name = s.getName() == null ? "" : s.getName().trim();
        if (name.isEmpty() || name.length() > 255) {
            throw new InvalidRequestException("name must be 1-255 characters");
        }
        if (s.getDescription() != null && s.getDescription().length() > 1000) {
            throw new InvalidRequestException("description must be at most 1000 characters");
        }
        Set<String> sprintRefs = new HashSet<>();
        int active = 0;
        for (ProjectSnapshot.SprintSnap ss : nz(s.getSprints())) {
            String ref = blank(ss.getRef()) ? null : ss.getRef().trim();
            if (ref == null || !sprintRefs.add(ref)) {
                throw new InvalidRequestException("Sprint refs must be present and unique");
            }
            if (blank(ss.getName()) || ss.getName().trim().length() > 255) {
                throw new InvalidRequestException("Sprint name must be 1-255 characters");
            }
            if (ss.getStartDate() == null || ss.getEndDate() == null
                    || ss.getEndDate().isBefore(ss.getStartDate())) {
                throw new InvalidRequestException("Sprint dates are invalid for " + ref);
            }
            if (ss.getStatus() == SprintStatus.ACTIVE) {
                active++;
            }
        }
        if (active > 1) {
            throw new InvalidRequestException("Only one sprint can be ACTIVE");
        }
        Set<String> labelNames = new HashSet<>();
        for (ProjectSnapshot.LabelSnap ls : nz(s.getLabels())) {
            if (blank(ls.getName()) || ls.getName().trim().length() > 50) {
                throw new InvalidRequestException("Label name must be 1-50 characters");
            }
            if (ls.getColor() == null || !ls.getColor().trim().matches("^#[0-9A-Fa-f]{6}$")) {
                throw new InvalidRequestException("Label color must be a hex color like #RRGGBB");
            }
            if (!labelNames.add(ls.getName().trim().toLowerCase())) {
                throw new InvalidRequestException("Duplicate label: " + ls.getName());
            }
        }
        List<ProjectSnapshot.TaskSnap> tasks = nz(s.getTasks());
        if (tasks.size() > MAX_TASKS) {
            throw new InvalidRequestException("A snapshot can contain at most " + MAX_TASKS + " tasks");
        }
        Set<String> taskRefs = new HashSet<>();
        for (ProjectSnapshot.TaskSnap ts : tasks) {
            String ref = blank(ts.getRef()) ? null : ts.getRef().trim();
            if (ref == null || !taskRefs.add(ref)) {
                throw new InvalidRequestException("Task refs must be present and unique");
            }
        }
        Map<String, List<String>> parents = new HashMap<>();
        Map<String, List<String>> blockers = new HashMap<>();
        for (ProjectSnapshot.TaskSnap ts : tasks) {
            String ref = ts.getRef().trim();
            if (blank(ts.getTitle()) || ts.getTitle().trim().length() > 255) {
                throw new InvalidRequestException("Task title must be 1-255 characters (task " + ref + ")");
            }
            if (ts.getDescription() != null && ts.getDescription().length() > 1000) {
                throw new InvalidRequestException("Task description too long (task " + ref + ")");
            }
            if (ts.getEstimatedHours() != null && ts.getEstimatedHours() <= 0) {
                throw new InvalidRequestException("estimatedHours must be positive (task " + ref + ")");
            }
            if (ts.getSprintRef() != null && !sprintRefs.contains(ts.getSprintRef().trim())) {
                throw new InvalidRequestException("Unknown sprintRef " + ts.getSprintRef());
            }
            for (String ln : nz(ts.getLabels())) {
                if (ln == null || !labelNames.contains(ln.trim().toLowerCase())) {
                    throw new InvalidRequestException("Unknown label " + ln + " on task " + ref);
                }
            }
            List<String> p = new ArrayList<>();
            if (ts.getParentRef() != null) {
                String pr = ts.getParentRef().trim();
                if (!taskRefs.contains(pr)) {
                    throw new InvalidRequestException("Unknown parentRef " + pr);
                }
                if (pr.equals(ref)) {
                    throw new InvalidRequestException("A task cannot be its own parent");
                }
                p.add(pr);
            }
            parents.put(ref, p);
            List<String> b = new ArrayList<>();
            for (String br : nz(ts.getBlockedByRefs())) {
                String r = br == null ? "" : br.trim();
                if (!taskRefs.contains(r)) {
                    throw new InvalidRequestException("Unknown blockedByRef " + br);
                }
                if (r.equals(ref)) {
                    throw new InvalidRequestException("A task cannot block itself");
                }
                b.add(r);
            }
            blockers.put(ref, b);
            for (ProjectSnapshot.CommentSnap cs : nz(ts.getComments())) {
                if (blank(cs.getText()) || cs.getText().trim().length() > 2000) {
                    throw new InvalidRequestException("Comment text must be 1-2000 characters (task " + ref + ")");
                }
            }
        }
        if (hasCycle(parents)) {
            throw new InvalidRequestException("Circular parent relationship in snapshot");
        }
        if (hasCycle(blockers)) {
            throw new InvalidRequestException("Circular blocker dependency in snapshot");
        }
    }

    private boolean hasCycle(Map<String, List<String>> graph) {
        Map<String, Integer> state = new HashMap<>();
        for (String n : graph.keySet()) {
            if (visit(n, graph, state)) {
                return true;
            }
        }
        return false;
    }

    private boolean visit(String n, Map<String, List<String>> graph, Map<String, Integer> state) {
        Integer st = state.get(n);
        if (st != null) {
            return st == 1;
        }
        state.put(n, 1);
        List<String> next = graph.get(n);
        if (next != null) {
            for (String m : next) {
                if (visit(m, graph, state)) {
                    return true;
                }
            }
        }
        state.put(n, 2);
        return false;
    }

    private boolean blank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private <T> List<T> nz(List<T> list) {
        return list == null ? new ArrayList<T>() : list;
    }
}
