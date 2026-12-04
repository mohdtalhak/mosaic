package com.mosaic.backend.customfield;

import com.mosaic.backend.common.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class CustomFieldValidator {

    private final CustomFieldRepository repository;

    public void validate(EntityType entityType, Map<String, Object> data) {
        var defs = repository.findByCompanyIdAndEntityTypeOrderByIdAsc(TenantContext.get(), entityType);
        Map<String, CustomFieldDefinition> byKey = defs.stream()
                .collect(Collectors.toMap(CustomFieldDefinition::getFieldKey, Function.identity()));
        Map<String, Object> values = data == null ? Map.of() : data;

        for (String key : values.keySet()) {
            if (!byKey.containsKey(key)) {
                throw new IllegalArgumentException("Unknown custom field: " + key);
            }
        }
        for (CustomFieldDefinition d : defs) {
            Object v = values.get(d.getFieldKey());
            boolean empty = v == null || (v instanceof String s && s.isBlank());
            if (empty) {
                if (d.isRequired()) {
                    throw new IllegalArgumentException(d.getLabel() + " is required");
                }
                continue;
            }
            checkType(d, v);
        }
    }

    private void checkType(CustomFieldDefinition d, Object v) {
        boolean ok = switch (d.getType()) {
            case TEXT -> v instanceof String;
            case NUMBER -> v instanceof Number;
            case BOOLEAN -> v instanceof Boolean;
            case DATE -> v instanceof String s && isDate(s);
            case DROPDOWN -> v instanceof String s && d.getOptions() != null && d.getOptions().contains(s);
        };
        if (!ok) {
            throw new IllegalArgumentException(d.getLabel() + " has an invalid value");
        }
    }

    private boolean isDate(String s) {
        try {
            LocalDate.parse(s);
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }
}