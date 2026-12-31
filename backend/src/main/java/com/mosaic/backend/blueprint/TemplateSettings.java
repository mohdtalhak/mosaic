package com.mosaic.backend.blueprint;

import com.mosaic.backend.company.Company;
import com.mosaic.backend.company.CompanyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class TemplateSettings {

    private final CompanyRepository companyRepository;
    private final BlueprintRepository blueprintRepository;

    public List<String> strings(Long companyId, String key) {
        Object value = definition(companyId).get(key);
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        return list.stream().filter(o -> o instanceof String).map(String::valueOf).toList();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> maps(Long companyId, String key) {
        Object value = definition(companyId).get(key);
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        return list.stream().filter(o -> o instanceof Map).map(o -> (Map<String, Object>) o).toList();
    }

    private Map<String, Object> definition(Long companyId) {
        return companyRepository.findById(companyId)
                .map(Company::getBlueprintCode)
                .flatMap(blueprintRepository::findByCode)
                .map(Blueprint::getDefinition)
                .orElse(Map.of());
    }
}