package com.mosaic.backend.activity;

public enum ActivityType {
    NOTE, CALL, MEETING, CREATED, STAGE_CHANGED, CONVERTED, TASK_CREATED;

    public boolean isManual() {
        return this == NOTE || this == CALL || this == MEETING;
    }
}