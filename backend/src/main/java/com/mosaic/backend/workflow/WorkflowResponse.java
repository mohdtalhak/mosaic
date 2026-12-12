package com.mosaic.backend.workflow;

public record WorkflowResponse(
        Long id, String name, WorkflowTrigger trigger, Long triggerStageId, String triggerStageName,
        WorkflowAction action, String taskTitle, String taskDescription, int dueInDays,
        AssignTarget assignTo, Long assignUserId, boolean active
) {
    public static WorkflowResponse from(WorkflowRule r, String stageName) {
        return new WorkflowResponse(r.getId(), r.getName(), r.getTriggerType(), r.getTriggerStageId(),
                stageName, r.getActionType(), r.getTaskTitle(), r.getTaskDescription(),
                r.getDueInDays(), r.getAssignTo(), r.getAssignUserId(), r.isActive());
    }
}