package com.research.tasktracker.service;

import com.research.tasktracker.dto.PortfolioReportDto;
import com.research.tasktracker.dto.ProjectSnapshotDto;
import com.research.tasktracker.model.*;
import com.research.tasktracker.repository.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class PortfolioService {

    private final ProjectRepository projectRepository;
    private final ProjectService projectService;
    private final LabelRepository labelRepository;
    private final SprintRepository sprintRepository;
    private final TaskRepository taskRepository;
    private final TaskCommentRepository commentRepository;
    private final AuditService auditService;

    public PortfolioService(ProjectRepository projectRepository, ProjectService projectService,
                            LabelRepository labelRepository, SprintRepository sprintRepository,
                            TaskRepository taskRepository, TaskCommentRepository commentRepository,
                            AuditService auditService) {
        this.projectRepository = projectRepository;
        this.projectService = projectService;
        this.labelRepository = labelRepository;
        this.sprintRepository = sprintRepository;
        this.taskRepository = taskRepository;
        this.commentRepository = commentRepository;
        this.auditService = auditService;
    }

    public PortfolioReportDto getPortfolioReport() {
        List<Project> allProjects = projectService.getAllProjects();

        int totalProjects = allProjects.size();
        int activeProjects = (int) allProjects.stream().filter(p -> p.getDeletedAt() == null).count();

        long totalTasks = 0;
        long completedTasks = 0;
        double totalEstimatedHours = 0;
        double totalLoggedHours = 0;

        List<PortfolioReportDto.ProjectSummaryDto> summaries = new ArrayList<>();

        for (Project p : allProjects) {
            List<Task> tasks = p.getTasks() != null ? p.getTasks().stream().filter(t -> t.getDeletedAt() == null).collect(Collectors.toList()) : new ArrayList<>();
            long pTaskCount = tasks.size();
            long pCompletedCount = tasks.stream().filter(t -> t.getStatus() == TaskStatus.DONE).count();
            double pEst = p.getTotalEstimatedHours();
            double pLog = p.getTotalLoggedHours();

            totalTasks += pTaskCount;
            completedTasks += pCompletedCount;
            totalEstimatedHours += pEst;
            totalLoggedHours += pLog;

            summaries.add(new PortfolioReportDto.ProjectSummaryDto(
                    p.getId(),
                    p.getName(),
                    p.getDescription(),
                    pTaskCount,
                    pCompletedCount,
                    pEst,
                    pLog
            ));
        }

        return new PortfolioReportDto(
                totalProjects,
                activeProjects,
                totalTasks,
                completedTasks,
                totalEstimatedHours,
                totalLoggedHours,
                summaries
        );
    }

    public ProjectSnapshotDto exportProject(Long projectId) {
        Project project = projectRepository.findActiveById(projectId)
                .orElseThrow(() -> new RuntimeException("Project not found with id: " + projectId));

        if (!isCurrentUserAdmin() && !projectService.isUserMemberOfProject(projectId, getCurrentUserEmail())) {
            throw new SecurityException("Unauthorized to access this project");
        }

        return ProjectSnapshotDto.fromEntity(project);
    }

    @Transactional
    public ProjectSnapshotDto importProject(ProjectSnapshotDto snapshot, String conflictStrategy) {
        if (snapshot.getName() == null || snapshot.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Project name is required in snapshot");
        }

        Optional<Project> existingOpt = projectRepository.findAllActive().stream()
                .filter(p -> p.getName().equalsIgnoreCase(snapshot.getName()))
                .findFirst();

        Project project;

        if (existingOpt.isPresent()) {
            String strategy = conflictStrategy != null ? conflictStrategy.toUpperCase() : "SKIP";
            if ("SKIP".equals(strategy)) {
                return ProjectSnapshotDto.fromEntity(existingOpt.get());
            } else if ("OVERWRITE".equals(strategy)) {
                project = existingOpt.get();
                project.setDescription(snapshot.getDescription());
                // Clear existing components or update
                project.getTasks().clear();
                projectRepository.save(project);
            } else if ("DUPLICATE".equals(strategy)) {
                project = new Project(snapshot.getName() + " (Imported)", snapshot.getDescription());
                project = projectRepository.save(project);
                setupProjectMembership(project);
            } else {
                throw new IllegalArgumentException("Invalid conflict resolution strategy: " + conflictStrategy);
            }
        } else {
            project = new Project(snapshot.getName(), snapshot.getDescription());
            project = projectRepository.save(project);
            setupProjectMembership(project);
        }

        // Import Labels
        if (snapshot.getLabels() != null) {
            for (ProjectSnapshotDto.LabelSnapshotDto lDto : snapshot.getLabels()) {
                if (labelRepository.findByProjectIdAndName(project.getId(), lDto.getName()).isEmpty()) {
                    Label label = new Label(project, lDto.getName(), lDto.getHexColor() != null ? lDto.getHexColor() : "#333333");
                    labelRepository.save(label);
                }
            }
        }

        // Import Sprints
        if (snapshot.getSprints() != null) {
            for (ProjectSnapshotDto.SprintSnapshotDto sDto : snapshot.getSprints()) {
                Sprint sprint = new Sprint(project, sDto.getName(), sDto.getDescription(), sDto.getStatus(), sDto.getStartDate(), sDto.getEndDate());
                sprintRepository.save(sprint);
            }
        }

        // Import Tasks
        if (snapshot.getTasks() != null) {
            for (ProjectSnapshotDto.TaskSnapshotDto tDto : snapshot.getTasks()) {
                importTaskRecursive(project, null, tDto);
            }
        }

        auditService.log("IMPORT", "Project", project.getId(), "Imported project snapshot: " + project.getName());
        return ProjectSnapshotDto.fromEntity(projectRepository.findById(project.getId()).get());
    }

    private void importTaskRecursive(Project project, Task parentTask, ProjectSnapshotDto.TaskSnapshotDto tDto) {
        Task task = new Task();
        task.setProject(project);
        task.setParentTask(parentTask);
        task.setTitle(tDto.getTitle());
        task.setDescription(tDto.getDescription());
        task.setStatus(tDto.getStatus() != null ? tDto.getStatus() : TaskStatus.BACKLOG);
        task.setPriority(tDto.getPriority() != null ? tDto.getPriority() : TaskPriority.MEDIUM);
        task.setDueDate(tDto.getDueDate());
        task.setAssigneeEmail(tDto.getAssigneeEmail());
        task.setEstimatedHours(tDto.getEstimatedHours());

        Task savedTask = taskRepository.save(task);

        if (tDto.getComments() != null) {
            for (ProjectSnapshotDto.TaskCommentSnapshotDto cDto : tDto.getComments()) {
                TaskComment comment = new TaskComment(savedTask, cDto.getAuthorEmail() != null ? cDto.getAuthorEmail() : getCurrentUserEmail(), cDto.getContent());
                commentRepository.save(comment);
            }
        }

        if (tDto.getSubtasks() != null) {
            for (ProjectSnapshotDto.TaskSnapshotDto subDto : tDto.getSubtasks()) {
                importTaskRecursive(project, savedTask, subDto);
            }
        }
    }

    private void setupProjectMembership(Project project) {
        String email = getCurrentUserEmail();
        if (email != null && !email.equals("anonymousUser")) {
            ProjectMember member = new ProjectMember(project, email, ProjectRole.OWNER, InvitationStatus.ACCEPTED);
            projectService.inviteMember(project.getId(), email, ProjectRole.OWNER);
            // Direct repository save if projectService helper requires specific checks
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
