package com.mosaic.backend.workflow;

import jakarta.validation.constraints.*;

public record WorkflowRequest(
        @NotBlank @Size(max = 150) String name,
        @NotNull WorkflowTrigger trigger,
        Long triggerStageId,
        @NotBlank @Size(max = 200) String taskTitle,
        String taskDescription,
        @NotNull @Min(0) @Max(365) Integer dueInDays,
        @NotNull AssignTarget assignTo,
        Long assignUserId,
        Boolean active
) {}