package com.research.tasktracker.service;

import com.research.tasktracker.dto.PortfolioReport;
import com.research.tasktracker.model.Project;
import com.research.tasktracker.model.Sprint;
import com.research.tasktracker.model.SprintStatus;
import com.research.tasktracker.model.Task;
import com.research.tasktracker.model.TaskStatus;
import com.research.tasktracker.repository.ProjectRepository;
import com.research.tasktracker.repository.SprintRepository;
import com.research.tasktracker.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
public class PortfolioService {

    private final ProjectRepository projects;
    private final TaskRepository tasks;
    private final SprintRepository sprints;
    private final MembershipService membership;
    private final AuditService auditService;

    public PortfolioService(ProjectRepository projects, TaskRepository tasks, SprintRepository sprints,
                            MembershipService membership, AuditService auditService) {
        this.projects = projects;
        this.tasks = tasks;
        this.sprints = sprints;
        this.membership = membership;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PortfolioReport report() {
        return report(LocalDate.now());
    }

    @Transactional(readOnly = true)
    public PortfolioReport report(LocalDate today) {
        boolean admin = membership.isAdmin();
        String user = auditService.currentPrincipal();
        PortfolioReport report = new PortfolioReport();
        List<Project> visible = new ArrayList<>();
        for (Project p : projects.findAll()) {
            if (p.getDeletedAt() != null) {
                continue;
            }
            if (!membership.canAccess(p.getId(), user, admin)) {
                continue;
            }
            visible.add(p);
        }
        Collections.sort(visible, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        for (Project p : visible) {
            PortfolioReport.ProjectEntry e = new PortfolioReport.ProjectEntry();
            e.setProjectId(p.getId());
            e.setName(p.getName());
            for (Task t : tasks.findByProjectId(p.getId())) {
                if (t.getDeletedAt() != null || t.getStatus() == TaskStatus.ARCHIVED) {
                    continue;
                }
                e.setTotalTasks(e.getTotalTasks() + 1);
                if (t.getStatus() == TaskStatus.DONE) {
                    e.setDoneTasks(e.getDoneTasks() + 1);
                } else {
                    e.setOpenTasks(e.getOpenTasks() + 1);
                    if (t.getDueDate() != null && t.getDueDate().isBefore(today)) {
                        e.setOverdueTasks(e.getOverdueTasks() + 1);
                    }
                }
            }
            e.setCompletionRate(rate(e.getDoneTasks(), e.getTotalTasks()));
            List<Sprint> list = sprints.findByProjectIdOrderByIdAsc(p.getId());
            if (list != null) {
                for (Sprint s : list) {
                    if (s.getStatus() == SprintStatus.ACTIVE) {
                        e.setActiveSprint(s.getName());
                    }
                }
            }
            report.getProjects().add(e);
            report.setTotalTasks(report.getTotalTasks() + e.getTotalTasks());
            report.setOpenTasks(report.getOpenTasks() + e.getOpenTasks());
            report.setDoneTasks(report.getDoneTasks() + e.getDoneTasks());
            report.setOverdueTasks(report.getOverdueTasks() + e.getOverdueTasks());
        }
        report.setProjectCount(visible.size());
        report.setCompletionRate(rate(report.getDoneTasks(), report.getTotalTasks()));
        return report;
    }

    private double rate(int done, int total) {
        if (total == 0) {
            return 0.0;
        }
        return Math.round(((double) done / total) * 100.0) / 100.0;
    }
}
