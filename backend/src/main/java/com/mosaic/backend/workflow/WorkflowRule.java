package com.mosaic.backend.workflow;

import com.mosaic.backend.common.TenantEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "workflow_rule")
@Getter @Setter
public class WorkflowRule extends TenantEntity {

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false)
    private WorkflowTrigger triggerType;

    @Column(name = "trigger_stage_id")
    private Long triggerStageId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false)
    private WorkflowAction actionType = WorkflowAction.CREATE_TASK;

    @Column(name = "task_title", nullable = false)
    private String taskTitle;

    @Column(name = "task_description")
    private String taskDescription;

    @Column(name = "due_in_days", nullable = false)
    private int dueInDays = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "assign_to", nullable = false)
    private AssignTarget assignTo = AssignTarget.LEAD_ASSIGNEE;

    @Column(name = "assign_user_id")
    private Long assignUserId;

    @Column(nullable = false)
    private boolean active = true;
}