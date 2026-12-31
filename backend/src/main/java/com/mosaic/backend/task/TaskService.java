package com.mosaic.backend.task;

import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.customer.CustomerRepository;
import com.mosaic.backend.lead.LeadRepository;
import com.mosaic.backend.notification.NotificationService;
import com.mosaic.backend.user.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TaskService {

    private final TaskRepository taskRepository;
    private final AppUserRepository userRepository;
    private final LeadRepository leadRepository;
    private final CustomerRepository customerRepository;
    private final NotificationService notifications;

    public List<TaskResponse> list(TaskStatus status, Long assignedUserId, Long leadId,
                                   Long customerId, boolean mine, Long currentUserId, boolean salesperson) {
        // salespeople (and staff) always see only their own tasks, whatever filter they send
        Long assignee = (salesperson || mine) ? currentUserId : assignedUserId;
        return taskRepository.findByCompanyIdOrderByDueDateAscCreatedAtDesc(TenantContext.get())
                .stream()
                .filter(t -> status == null || t.getStatus() == status)
                .filter(t -> assignee == null || assignee.equals(t.getAssignedUserId()))
                .filter(t -> leadId == null || leadId.equals(t.getLeadId()))
                .filter(t -> customerId == null || customerId.equals(t.getCustomerId()))
                .map(TaskResponse::from)
                .toList();
    }

    public TaskResponse get(Long id, Long currentUserId, boolean salesperson) {
        return TaskResponse.from(find(id, currentUserId, salesperson));
    }

    @Transactional
    public TaskResponse create(TaskRequest req, Long currentUserId, boolean salesperson) {
        Long companyId = TenantContext.get();
        checkReferences(companyId, req);

        Task t = new Task();
        t.setCompanyId(companyId);              // from the token, never from the request
        t.setCreatedBy(currentUserId);
        apply(t, req, currentUserId, salesperson);
        Task saved = taskRepository.save(t);
        notifyAssignee(saved, null, currentUserId);
        return TaskResponse.from(saved);
    }

    @Transactional
    public TaskResponse update(Long id, TaskRequest req, Long currentUserId, boolean salesperson) {
        Task t = find(id, currentUserId, salesperson);
        checkReferences(t.getCompanyId(), req);
        Long before = t.getAssignedUserId();
        apply(t, req, currentUserId, salesperson);
        Task saved = taskRepository.save(t);
        notifyAssignee(saved, before, currentUserId);
        return TaskResponse.from(saved);
    }

    @Transactional
    public TaskResponse setStatus(Long id, TaskStatus status, Long currentUserId, boolean salesperson) {
        Task t = find(id, currentUserId, salesperson);
        t.setStatus(status);
        t.setUpdatedAt(Instant.now());
        return TaskResponse.from(taskRepository.save(t));
    }

    @Transactional
    public void delete(Long id, Long currentUserId, boolean salesperson) {
        taskRepository.delete(find(id, currentUserId, salesperson));
    }

    private Task find(Long id, Long currentUserId, boolean salesperson) {
        Task t = taskRepository.findByIdAndCompanyId(id, TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
        // a salesperson cannot even see that other people's tasks exist
        if (salesperson && !currentUserId.equals(t.getAssignedUserId())) {
            throw new ResourceNotFoundException("Task not found");
        }
        return t;
    }

    // Tell the new assignee, unless they gave the task to themselves or already had it
    private void notifyAssignee(Task t, Long previousAssignee, Long actorId) {
        Long to = t.getAssignedUserId();
        if (to == null || to.equals(actorId) || to.equals(previousAssignee)) {
            return;
        }
        notifications.toUser(t.getCompanyId(), to, "TASK_ASSIGNED", "New task: " + t.getTitle(),
                t.getDueDate() == null ? null : "Due " + t.getDueDate(), "TASK", t.getId(), null);
    }

    // Every id that comes from the request must belong to the caller's own company
    private void checkReferences(Long companyId, TaskRequest req) {
        if (req.assignedUserId() != null
                && !userRepository.existsByIdAndCompanyId(req.assignedUserId(), companyId)) {
            throw new IllegalArgumentException("Invalid assignedUserId");
        }
        if (req.leadId() != null
                && leadRepository.findByIdAndCompanyId(req.leadId(), companyId).isEmpty()) {
            throw new IllegalArgumentException("Invalid leadId");
        }
        if (req.customerId() != null
                && !customerRepository.existsByIdAndCompanyId(req.customerId(), companyId)) {
            throw new IllegalArgumentException("Invalid customerId");
        }
    }

    private void apply(Task t, TaskRequest req, Long currentUserId, boolean salesperson) {
        Long assignee = req.assignedUserId() != null ? req.assignedUserId() : currentUserId;
        if (salesperson && !assignee.equals(currentUserId)) {
            throw new IllegalArgumentException("Salespeople can only assign tasks to themselves");
        }
        t.setTitle(req.title().trim());
        t.setDescription(req.description());
        t.setDueDate(req.dueDate());
        t.setAssignedUserId(assignee);
        t.setLeadId(req.leadId());
        t.setCustomerId(req.customerId());
        t.setUpdatedAt(Instant.now());
    }
}