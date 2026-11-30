package com.research.tasktracker.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "projects")
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(length = 1000)
    private String description;

    @Column(name = "owner_email")
    private String ownerEmail;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Task> tasks = new ArrayList<Task>();

    @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Sprint> sprints = new ArrayList<Sprint>();

    @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Label> labels = new ArrayList<Label>();

    @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SlaPolicy> slaPolicies = new ArrayList<SlaPolicy>();

    @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<RecurringTaskTemplate> recurringTaskTemplates = new ArrayList<RecurringTaskTemplate>();

    @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<WebhookSubscription> webhooks = new ArrayList<WebhookSubscription>();

    public Project() {
    }

    public Project(String name, String description) {
        this.name = name;
        this.description = description;
    }

    public Project(String name, String description, String ownerEmail) {
        this.name = name;
        this.description = description;
        this.ownerEmail = ownerEmail;
    }

    @PrePersist
    public void onPrePersist() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getOwnerEmail() {
        return ownerEmail;
    }

    public void setOwnerEmail(String ownerEmail) {
        this.ownerEmail = ownerEmail;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public List<Task> getTasks() {
        return tasks;
    }

    public void setTasks(List<Task> tasks) {
        this.tasks = tasks;
    }

    public void addTask(Task task) {
        tasks.add(task);
        task.setProject(this);
    }

    public void removeTask(Task task) {
        tasks.remove(task);
        task.setProject(null);
    }

    public List<Sprint> getSprints() {
        return sprints;
    }

    public void setSprints(List<Sprint> sprints) {
        this.sprints = sprints;
    }

    public void addSprint(Sprint sprint) {
        sprints.add(sprint);
        sprint.setProject(this);
    }

    public void removeSprint(Sprint sprint) {
        sprints.remove(sprint);
        sprint.setProject(null);
    }

    public List<Label> getLabels() {
        return labels;
    }

    public void setLabels(List<Label> labels) {
        this.labels = labels;
    }

    public void addLabel(Label label) {
        labels.add(label);
        label.setProject(this);
    }

    public void removeLabel(Label label) {
        labels.remove(label);
        label.setProject(null);
    }

    public List<SlaPolicy> getSlaPolicies() {
        return slaPolicies;
    }

    public void setSlaPolicies(List<SlaPolicy> slaPolicies) {
        this.slaPolicies = slaPolicies;
    }

    public void addSlaPolicy(SlaPolicy slaPolicy) {
        slaPolicies.add(slaPolicy);
        slaPolicy.setProject(this);
    }

    public void removeSlaPolicy(SlaPolicy slaPolicy) {
        slaPolicies.remove(slaPolicy);
        slaPolicy.setProject(null);
    }

    public List<RecurringTaskTemplate> getRecurringTaskTemplates() {
        return recurringTaskTemplates;
    }

    public void setRecurringTaskTemplates(List<RecurringTaskTemplate> recurringTaskTemplates) {
        this.recurringTaskTemplates = recurringTaskTemplates;
    }

    public void addRecurringTaskTemplate(RecurringTaskTemplate template) {
        recurringTaskTemplates.add(template);
        template.setProject(this);
    }

    public void removeRecurringTaskTemplate(RecurringTaskTemplate template) {
        recurringTaskTemplates.remove(template);
        template.setProject(null);
    }

    public List<WebhookSubscription> getWebhooks() {
        return webhooks;
    }

    public void setWebhooks(List<WebhookSubscription> webhooks) {
        this.webhooks = webhooks;
    }

    public void addWebhook(WebhookSubscription webhook) {
        webhooks.add(webhook);
        webhook.setProject(this);
    }

    public void removeWebhook(WebhookSubscription webhook) {
        webhooks.remove(webhook);
        webhook.setProject(null);
    }
}
