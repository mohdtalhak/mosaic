package com.mosaic.backend.pipeline;

public record StageResponse(Long id, String name, int sortOrder) {

    public static StageResponse from(PipelineStage s) {
        return new StageResponse(s.getId(), s.getName(), s.getSortOrder());
    }
}