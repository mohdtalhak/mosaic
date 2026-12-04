package com.mosaic.backend.customfield;

import java.util.List;

public record FieldResponse(Long id, EntityType entityType, String key, String label,
                            FieldType type, boolean required, List<String> options) {

    public static FieldResponse from(CustomFieldDefinition d) {
        return new FieldResponse(d.getId(), d.getEntityType(), d.getFieldKey(), d.getLabel(),
                d.getType(), d.isRequired(), d.getOptions());
    }
}