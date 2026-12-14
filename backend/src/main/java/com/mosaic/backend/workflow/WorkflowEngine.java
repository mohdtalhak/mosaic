package com.mosaic.backend.workflow;

import com.mosaic.backend.lead.Lead;
import com.mosaic.backend.task.Task;
import com.mosaic.backend.task.TaskRepository;
import com.mosaic.backend.user.AppUser;
import com.mosaic.backend.user.AppUserRepository;
import com.mosaic.backend.user.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import com.mosaic.backend.activity.ActivityService;

@Service
@RequiredArgsConstructor
public class WorkflowEngine {

    private final WorkflowRuleRepository ruleRepository;
    private final TaskRepository taskRepository;
    private final AppUserRepository userRepository;
    private final ActivityService activityService;

    public void leadCreated(Lead lead) {
        run(lead, WorkflowTrigger.LEAD_CREATED, null);
    }

    public void leadMovedTo(Lead lead, Long newStageId) {
        run(lead, WorkflowTrigger.LEAD_STAGE_CHANGED, newStageId);
    }

    private void run(Lead lead, WorkflowTrigger trigger, Long stageId) {
        List<WorkflowRule> rules = ruleRepository
                .findByCompanyIdAndTriggerTypeAndActiveTrue(lead.getCompanyId(), trigger);
        if (rules.isEmpty()) {
            return;
        }
        Long ownerId = userRepository
                .findFirstByCompanyIdAndRoleOrderByIdAsc(lead.getCompanyId(), Role.OWNER)
                .map(AppUser::getId).orElse(null);

        for (WorkflowRule rule : rules) {
            if (trigger == WorkflowTrigger.LEAD_STAGE_CHANGED
                    && !Objects.equals(rule.getTriggerStageId(), stageId)) {
                continue;
            }
            Task t = new Task();
            t.setCompanyId(lead.getCompanyId());
            t.setTitle(cut(fill(rule.getTaskTitle(), lead), 200));
            t.setDescription(rule.getTaskDescription() == null ? null : fill(rule.getTaskDescription(), lead));
            t.setDueDate(LocalDate.now().plusDays(rule.getDueInDays()));
            t.setLeadId(lead.getId());
            t.setAssignedUserId(assignee(rule, lead, ownerId));
            taskRepository.save(t);
            activityService.logAutomation(lead, "Automation created a task: " + t.getTitle());
        }
    }

    private Long assignee(WorkflowRule rule, Lead lead, Long ownerId) {
        return switch (rule.getAssignTo()) {
            case LEAD_ASSIGNEE -> lead.getAssignedUserId() != null ? lead.getAssignedUserId() : ownerId;
            case SPECIFIC_USER -> rule.getAssignUserId() != null ? rule.getAssignUserId() : ownerId;
            case OWNER -> ownerId;
        };
    }

    private String fill(String text, Lead lead) {
        return text.replace("{lead}", lead.getFullName());
    }

    private String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}