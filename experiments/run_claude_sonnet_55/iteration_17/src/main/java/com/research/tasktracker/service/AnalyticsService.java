package com.research.tasktracker.service;

import com.research.tasktracker.dto.BurndownResponse;
import com.research.tasktracker.dto.LeadTimeResponse;
import com.research.tasktracker.dto.VelocityResponse;
import com.research.tasktracker.dto.WorkloadEntry;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AnalyticsService {

    public static final int MAX_BURNDOWN_DAYS = 366;

    private final TaskRepository tasks;
    private final SprintRepository sprints;
    private final ProjectRepository projects;

    public AnalyticsService(TaskRepository tasks, SprintRepository sprints, ProjectRepository projects) {
        this.tasks = tasks;
        this.sprints = sprints;
        this.projects = projects;
    }

    @Transactional(readOnly = true)
    public VelocityResponse velocity(Long projectId) {
        requireProject(projectId);
        VelocityResponse response = new VelocityResponse();
        response.setProjectId(projectId);
        int sum = 0;
        int count = 0;
        for (Sprint s : sprints.findByProjectIdOrderByIdAsc(projectId)) {
            if (s.getStatus() != SprintStatus.COMPLETED) {
                continue;
            }
            List<Task> inSprint = tasks.findBySprintId(s.getId());
            int done = 0;
            for (Task t : inSprint) {
                if (t.getStatus() == TaskStatus.DONE) {
                    done++;
                }
            }
            VelocityResponse.SprintEntry e = new VelocityResponse.SprintEntry();
            e.setSprintId(s.getId());
            e.setName(s.getName());
            e.setStartDate(s.getStartDate());
            e.setEndDate(s.getEndDate());
            e.setCompletedTasks(done);
            e.setTotalTasks(inSprint.size());
            response.getSprints().add(e);
            sum += done;
            count++;
        }
        response.setCompletedSprintCount(count);
        response.setAverageVelocity(count == 0 ? 0.0 : round((double) sum / count));
        return response;
    }

    @Transactional(readOnly = true)
    public BurndownResponse burndown(Long projectId, Long sprintId) {
        return burndown(projectId, sprintId, LocalDate.now());
    }

    @Transactional(readOnly = true)
    public BurndownResponse burndown(Long projectId, Long sprintId, LocalDate today) {
        requireProject(projectId);
        Sprint sprint = sprints.findById(sprintId)
                .orElseThrow(() -> new ResourceNotFoundException("Sprint not found with id " + sprintId));
        if (!projectId.equals(sprint.getProjectId())) {
            throw new ResourceNotFoundException("Sprint not found with id " + sprintId);
        }
        List<Task> inSprint = tasks.findBySprintId(sprintId);
        LocalDate start = sprint.getStartDate();
        LocalDate end = sprint.getEndDate();
        BurndownResponse r = new BurndownResponse();
        r.setProjectId(projectId);
        r.setSprintId(sprintId);
        r.setSprintName(sprint.getName());
        r.setStartDate(start);
        r.setEndDate(end);
        int total = inSprint.size();
        r.setTotalTasks(total);

        List<LocalDate> completionDates = new ArrayList<>();
        for (Task t : inSprint) {
            if (t.getStatus() == TaskStatus.DONE) {
                completionDates.add(t.getCompletedAt() == null ? start : t.getCompletedAt().toLocalDate());
            }
        }
        long sprintDays = Duration.between(start.atStartOfDay(), end.atStartOfDay()).toDays() + 1;
        LocalDate last = end;
        if (today.isBefore(end)) {
            last = today;
        }
        LocalDate d = start;
        int index = 0;
        while (!d.isAfter(last) && index < MAX_BURNDOWN_DAYS) {
            int doneByDay = 0;
            for (LocalDate c : completionDates) {
                if (!c.isAfter(d)) {
                    doneByDay++;
                }
            }
            BurndownResponse.Point p = new BurndownResponse.Point();
            p.setDate(d);
            p.setRemaining(total - doneByDay);
            double ideal = sprintDays <= 1 ? 0.0 : total * (1.0 - (double) index / (sprintDays - 1));
            p.setIdeal(round(ideal));
            r.getPoints().add(p);
            d = d.plusDays(1);
            index++;
        }
        return r;
    }

    @Transactional(readOnly = true)
    public LeadTimeResponse leadTime(Long projectId) {
        requireProject(projectId);
        List<Double> hours = new ArrayList<>();
        for (Task t : tasks.findByProjectId(projectId)) {
            if (t.getStatus() != TaskStatus.DONE || t.getCreatedAt() == null || t.getCompletedAt() == null) {
                continue;
            }
            if (t.getCompletedAt().isBefore(t.getCreatedAt())) {
                continue;
            }
            hours.add(Duration.between(t.getCreatedAt(), t.getCompletedAt()).toMinutes() / 60.0);
        }
        LeadTimeResponse r = new LeadTimeResponse();
        r.setProjectId(projectId);
        r.setSampleSize(hours.size());
        if (!hours.isEmpty()) {
            double sum = 0;
            double min = Double.MAX_VALUE;
            double max = 0;
            for (double h : hours) {
                sum += h;
                min = Math.min(min, h);
                max = Math.max(max, h);
            }
            r.setAverageHours(round(sum / hours.size()));
            r.setMinHours(round(min));
            r.setMaxHours(round(max));
        }
        return r;
    }

    @Transactional(readOnly = true)
    public List<WorkloadEntry> workload(Long projectId) {
        requireProject(projectId);
        Map<String, WorkloadEntry> map = new LinkedHashMap<>();
        for (Task t : tasks.findByProjectId(projectId)) {
            if (t.getStatus() == TaskStatus.ARCHIVED) {
                continue;
            }
            String a = t.getAssigneeEmail();
            if (a != null && a.trim().isEmpty()) {
                a = null;
            }
            String key = a == null ? "" : a;
            WorkloadEntry e = map.get(key);
            if (e == null) {
                e = new WorkloadEntry();
                e.setAssignee(a);
                map.put(key, e);
            }
            e.setTotalTasks(e.getTotalTasks() + 1);
            if (t.getStatus() == TaskStatus.DONE) {
                e.setDoneTasks(e.getDoneTasks() + 1);
            } else {
                e.setOpenTasks(e.getOpenTasks() + 1);
                if (t.getEstimatedHours() != null) {
                    e.setRemainingEstimatedHours(e.getRemainingEstimatedHours() + t.getEstimatedHours());
                }
            }
        }
        List<WorkloadEntry> result = new ArrayList<>(map.values());
        for (WorkloadEntry e : result) {
            e.setRemainingEstimatedHours(round(e.getRemainingEstimatedHours()));
        }
        Collections.sort(result, (x, y) -> {
            int c = Integer.compare(y.getOpenTasks(), x.getOpenTasks());
            if (c != 0) {
                return c;
            }
            if (x.getAssignee() == null && y.getAssignee() == null) {
                return 0;
            }
            if (x.getAssignee() == null) {
                return 1;
            }
            if (y.getAssignee() == null) {
                return -1;
            }
            return x.getAssignee().compareToIgnoreCase(y.getAssignee());
        });
        return result;
    }

    private void requireProject(Long projectId) {
        if (!projects.existsById(projectId)) {
            throw new ResourceNotFoundException("Project not found with id " + projectId);
        }
    }

    private double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
