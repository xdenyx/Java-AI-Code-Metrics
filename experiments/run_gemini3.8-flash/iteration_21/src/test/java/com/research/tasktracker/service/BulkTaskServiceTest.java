package com.research.tasktracker.service;

import com.research.tasktracker.dto.BulkItemResult;
import com.research.tasktracker.dto.BulkLabelRequest;
import com.research.tasktracker.dto.BulkOperationMode;
import com.research.tasktracker.dto.BulkOperationResponse;
import com.research.tasktracker.dto.BulkReassignRequest;
import com.research.tasktracker.dto.BulkStatusUpdateRequest;
import com.research.tasktracker.dto.LabelRequest;
import com.research.tasktracker.dto.LabelResponse;
import com.research.tasktracker.dto.ProjectRequest;
import com.research.tasktracker.dto.ProjectResponse;
import com.research.tasktracker.dto.TaskRequest;
import com.research.tasktracker.dto.TaskResponse;
import com.research.tasktracker.model.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
@WithMockUser(username = "admin@example.com", roles = {"ADMIN"})
public class BulkTaskServiceTest {

    @Autowired
    private BulkTaskService bulkTaskService;

    @Autowired
    private TaskService taskService;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private LabelService labelService;

    private Long projectId;
    private Long otherProjectId;
    private Long task1Id;
    private Long task2Id;
    private Long task3Id;

    @BeforeEach
    public void setup() {
        ProjectResponse p1 = projectService.createProject(new ProjectRequest("Bulk Service Project", "Testing bulk service"));
        this.projectId = p1.getId();

        ProjectResponse p2 = projectService.createProject(new ProjectRequest("Other Bulk Project", "Other"));
        this.otherProjectId = p2.getId();

        TaskResponse t1 = taskService.createTask(projectId, new TaskRequest("Task 1", "Desc 1", TaskStatus.TODO, null, "worker1@example.com"));
        TaskResponse t2 = taskService.createTask(projectId, new TaskRequest("Task 2", "Desc 2", TaskStatus.TODO, null, "worker2@example.com"));
        TaskResponse t3 = taskService.createTask(projectId, new TaskRequest("Task 3", "Desc 3", TaskStatus.TODO, null, "worker3@example.com"));

        this.task1Id = t1.getId();
        this.task2Id = t2.getId();
        this.task3Id = t3.getId();
    }

    @Test
    public void testBulkStatusUpdateBestEffortWithPartialFailure() {
        // task1 is valid TODO -> IN_PROGRESS
        // task2 is non-existent 999999L -> fails with 404
        // task3 is valid TODO -> IN_PROGRESS
        List<Long> taskIds = Arrays.asList(task1Id, 999999L, task3Id);
        BulkStatusUpdateRequest request = new BulkStatusUpdateRequest(taskIds, TaskStatus.IN_PROGRESS, null, BulkOperationMode.BEST_EFFORT);

        BulkOperationResponse response = bulkTaskService.bulkUpdateStatus(projectId, request, null);

        assertNotNull(response);
        assertEquals(3, response.getTotalItems());
        assertEquals(2, response.getSuccessCount());
        assertEquals(1, response.getFailureCount());
        assertEquals(BulkOperationMode.BEST_EFFORT, response.getMode());

        List<BulkItemResult> results = response.getResults();
        assertEquals(3, results.size());

        assertTrue(results.get(0).isSuccess());
        assertEquals(task1Id, results.get(0).getTaskId());
        assertEquals("SUCCESS", results.get(0).getStatus());

        assertFalse(results.get(1).isSuccess());
        assertEquals(999999L, results.get(1).getTaskId());
        assertEquals("FAILED", results.get(1).getStatus());
        assertEquals(404, results.get(1).getStatusCode());
        assertTrue(results.get(1).getMessage().contains("Task not found"));

        assertTrue(results.get(2).isSuccess());
        assertEquals(task3Id, results.get(2).getTaskId());

        // Verify DB updates
        assertEquals(TaskStatus.IN_PROGRESS, taskService.getTaskById(task1Id).getStatus());
        assertEquals(TaskStatus.IN_PROGRESS, taskService.getTaskById(task3Id).getStatus());
        assertEquals(TaskStatus.TODO, taskService.getTaskById(task2Id).getStatus());
    }

    @Test
    public void testBulkStatusUpdateTransactionalRollsBackOnAnyFailure() {
        // Add an unfinished blocker to task2
        TaskResponse blocker = taskService.createTask(projectId, new TaskRequest("Blocker Task", "Must finish first", TaskStatus.TODO, null, null));
        taskService.addBlocker(task2Id, blocker.getId());

        // Try to move task1 and task2 to DONE in TRANSACTIONAL mode (task2 fails because blocker is not done)
        List<Long> taskIds = Arrays.asList(task1Id, task2Id);
        BulkStatusUpdateRequest request = new BulkStatusUpdateRequest(taskIds, TaskStatus.DONE, "All verified", BulkOperationMode.TRANSACTIONAL);

        BulkOperationResponse response = bulkTaskService.bulkUpdateStatus(projectId, request, null);

        assertNotNull(response);
        assertEquals(2, response.getTotalItems());
        assertEquals(0, response.getSuccessCount());
        assertEquals(2, response.getFailureCount());
        assertEquals(BulkOperationMode.TRANSACTIONAL, response.getMode());

        // In transactional mode, failed task reports FAILED, other task reports ROLLED_BACK
        BulkItemResult item1 = response.getResults().get(0);
        BulkItemResult item2 = response.getResults().get(1);

        assertEquals(task1Id, item1.getTaskId());
        assertFalse(item1.isSuccess());
        assertEquals("ROLLED_BACK", item1.getStatus());

        assertEquals(task2Id, item2.getTaskId());
        assertFalse(item2.isSuccess());
        assertEquals("FAILED", item2.getStatus());
        assertTrue(item2.getMessage().contains("Cannot complete task because blocker task"));

        // In the database, NEITHER task was moved to DONE!
        assertEquals(TaskStatus.TODO, taskService.getTaskById(task1Id).getStatus());
        assertEquals(TaskStatus.TODO, taskService.getTaskById(task2Id).getStatus());
    }

    @Test
    public void testBulkStatusUpdateTransactionalAllSucceed() {
        List<Long> taskIds = Arrays.asList(task1Id, task2Id);
        BulkStatusUpdateRequest request = new BulkStatusUpdateRequest(taskIds, TaskStatus.IN_PROGRESS, null, BulkOperationMode.TRANSACTIONAL);

        BulkOperationResponse response = bulkTaskService.bulkUpdateStatus(projectId, request, null);

        assertEquals(2, response.getTotalItems());
        assertEquals(2, response.getSuccessCount());
        assertEquals(0, response.getFailureCount());
        assertTrue(response.getResults().get(0).isSuccess());
        assertTrue(response.getResults().get(1).isSuccess());

        assertEquals(TaskStatus.IN_PROGRESS, taskService.getTaskById(task1Id).getStatus());
        assertEquals(TaskStatus.IN_PROGRESS, taskService.getTaskById(task2Id).getStatus());
    }

    @Test
    public void testBulkReassignBestEffortPartialFailure() {
        List<Long> taskIds = Arrays.asList(task1Id, 999999L, task3Id);
        BulkReassignRequest request = new BulkReassignRequest(taskIds, "lead_dev@test.com", BulkOperationMode.BEST_EFFORT);

        BulkOperationResponse response = bulkTaskService.bulkReassign(projectId, request, null);

        assertEquals(3, response.getTotalItems());
        assertEquals(2, response.getSuccessCount());
        assertEquals(1, response.getFailureCount());

        assertEquals("lead_dev@test.com", taskService.getTaskById(task1Id).getAssigneeEmail());
        assertEquals("lead_dev@test.com", taskService.getTaskById(task3Id).getAssigneeEmail());
        assertEquals("worker2@example.com", taskService.getTaskById(task2Id).getAssigneeEmail());
    }

    @Test
    public void testBulkReassignTransactionalRollsBackOnInvalidEmail() {
        List<Long> taskIds = Arrays.asList(task1Id, task2Id);
        BulkReassignRequest request = new BulkReassignRequest(taskIds, "invalid_email_format", BulkOperationMode.TRANSACTIONAL);

        BulkOperationResponse response = bulkTaskService.bulkReassign(projectId, request, null);

        assertEquals(2, response.getTotalItems());
        assertEquals(0, response.getSuccessCount());
        assertEquals(2, response.getFailureCount());

        // Original assignees remain intact
        assertEquals("worker1@example.com", taskService.getTaskById(task1Id).getAssigneeEmail());
        assertEquals("worker2@example.com", taskService.getTaskById(task2Id).getAssigneeEmail());
    }

    @Test
    public void testBulkReassignUnassignWithNullOrEmpty() {
        List<Long> taskIds = Arrays.asList(task1Id, task2Id);
        BulkReassignRequest request = new BulkReassignRequest(taskIds, null, BulkOperationMode.BEST_EFFORT);

        BulkOperationResponse response = bulkTaskService.bulkReassign(projectId, request, null);

        assertEquals(2, response.getSuccessCount());
        assertNull(taskService.getTaskById(task1Id).getAssigneeEmail());
        assertNull(taskService.getTaskById(task2Id).getAssigneeEmail());
    }

    @Test
    public void testBulkLabelsAddBestEffort() {
        LabelResponse label1 = labelService.createLabel(projectId, new LabelRequest("Backend", "#007ACC"));
        LabelResponse label2 = labelService.createLabel(projectId, new LabelRequest("Urgent", "#FF0000"));

        List<Long> taskIds = Arrays.asList(task1Id, task2Id, 999999L);
        BulkLabelRequest request = new BulkLabelRequest(taskIds, Arrays.asList(label1.getId(), label2.getId()), "ADD", BulkOperationMode.BEST_EFFORT);

        BulkOperationResponse response = bulkTaskService.bulkLabels(projectId, request, null);

        assertEquals(3, response.getTotalItems());
        assertEquals(2, response.getSuccessCount());
        assertEquals(1, response.getFailureCount());

        TaskResponse reloaded1 = taskService.getTaskById(task1Id);
        assertEquals(2, reloaded1.getLabelIds().size());
        assertTrue(reloaded1.getLabelIds().contains(label1.getId()));
        assertTrue(reloaded1.getLabelIds().contains(label2.getId()));
    }

    @Test
    public void testBulkLabelsCrossProjectFailsInTransactional() {
        LabelResponse otherProjectLabel = labelService.createLabel(otherProjectId, new LabelRequest("OtherLabel", "#112233"));

        List<Long> taskIds = Arrays.asList(task1Id, task2Id);
        BulkLabelRequest request = new BulkLabelRequest(taskIds, Arrays.asList(otherProjectLabel.getId()), "ADD", BulkOperationMode.TRANSACTIONAL);

        BulkOperationResponse response = bulkTaskService.bulkLabels(projectId, request, null);

        assertEquals(2, response.getTotalItems());
        assertEquals(0, response.getSuccessCount());
        assertEquals(2, response.getFailureCount());
        assertTrue(response.getResults().get(0).getMessage().contains("belongs to a different project"));

        // Tasks in project 1 have no labels
        assertTrue(taskService.getTaskById(task1Id).getLabelIds().isEmpty());
    }

    @Test
    public void testBulkLabelsRemoveAndReplaceActions() {
        LabelResponse l1 = labelService.createLabel(projectId, new LabelRequest("L1", "#111"));
        LabelResponse l2 = labelService.createLabel(projectId, new LabelRequest("L2", "#222"));
        LabelResponse l3 = labelService.createLabel(projectId, new LabelRequest("L3", "#333"));

        // Setup task1 with L1 and L2
        labelService.addLabelToTask(task1Id, l1.getId(), null);
        labelService.addLabelToTask(task1Id, l2.getId(), null);
        assertEquals(2, taskService.getTaskById(task1Id).getLabelIds().size());

        // Bulk REMOVE L1
        BulkLabelRequest removeReq = new BulkLabelRequest(List.of(task1Id), List.of(l1.getId()), "REMOVE", BulkOperationMode.BEST_EFFORT);
        bulkTaskService.bulkLabels(projectId, removeReq, null);
        TaskResponse afterRemove = taskService.getTaskById(task1Id);
        assertEquals(1, afterRemove.getLabelIds().size());
        assertTrue(afterRemove.getLabelIds().contains(l2.getId()));

        // Bulk REPLACE with L3
        BulkLabelRequest replaceReq = new BulkLabelRequest(List.of(task1Id), List.of(l3.getId()), "REPLACE", BulkOperationMode.BEST_EFFORT);
        bulkTaskService.bulkLabels(projectId, replaceReq, null);
        TaskResponse afterReplace = taskService.getTaskById(task1Id);
        assertEquals(1, afterReplace.getLabelIds().size());
        assertTrue(afterReplace.getLabelIds().contains(l3.getId()));
    }

    @Test
    public void testEmptyTaskIdsThrowsBadRequest() {
        BulkStatusUpdateRequest req = new BulkStatusUpdateRequest(List.of(), TaskStatus.DONE);
        assertThrows(IllegalArgumentException.class, () -> bulkTaskService.bulkUpdateStatus(projectId, req, null));
    }
}
