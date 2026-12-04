package com.mosaic.backend.customfield;

import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.common.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CustomFieldService {

    private final CustomFieldRepository repository;

    public List<FieldResponse> list(EntityType entityType) {
        Long companyId = TenantContext.get();
        List<CustomFieldDefinition> defs = (entityType == null)
                ? repository.findByCompanyIdOrderByIdAsc(companyId)
                : repository.findByCompanyIdAndEntityTypeOrderByIdAsc(companyId, entityType);
        return defs.stream().map(FieldResponse::from).toList();
    }

    @Transactional
    public FieldResponse create(FieldRequest req) {
        Long companyId = TenantContext.get();
        if (repository.existsByCompanyIdAndEntityTypeAndFieldKey(companyId, req.entityType(), req.key())) {
            throw new IllegalArgumentException("A field with this key already exists");
        }
        CustomFieldDefinition d = new CustomFieldDefinition();
        d.setCompanyId(companyId);              // from the token, never from the request
        d.setEntityType(req.entityType());
        d.setFieldKey(req.key());
        d.setLabel(req.label().trim());
        d.setType(req.type());
        d.setRequired(req.required());
        d.setOptions(cleanOptions(req.type(), req.options()));
        return FieldResponse.from(repository.save(d));
    }

    @Transactional
    public FieldResponse update(Long id, UpdateFieldRequest req) {
        CustomFieldDefinition d = find(id);
        d.setLabel(req.label().trim());
        d.setRequired(req.required());
        d.setOptions(cleanOptions(d.getType(), req.options()));
        return FieldResponse.from(repository.save(d));
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(find(id));
    }

    private CustomFieldDefinition find(Long id) {
        return repository.findByIdAndCompanyId(id, TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Field not found"));
    }

    private List<String> cleanOptions(FieldType type, List<String> options) {
        if (type != FieldType.DROPDOWN) {
            return null;
        }
        List<String> cleaned = options == null ? List.of()
                : options.stream().map(String::trim).filter(s -> !s.isEmpty()).distinct().toList();
        if (cleaned.isEmpty()) {
            throw new IllegalArgumentException("A dropdown needs at least one option");
        }
        return cleaned;
    }
}