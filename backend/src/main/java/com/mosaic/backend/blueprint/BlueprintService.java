package com.mosaic.backend.blueprint;

import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.company.Company;
import com.mosaic.backend.company.CompanyRepository;
import com.mosaic.backend.customfield.*;
import com.mosaic.backend.job.JobKind;
import com.mosaic.backend.job.JobStatus;
import com.mosaic.backend.job.JobStatusRepository;
import com.mosaic.backend.lead.LeadRepository;
import com.mosaic.backend.pipeline.PipelineStage;
import com.mosaic.backend.pipeline.PipelineStageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import com.mosaic.backend.workflow.AssignTarget;
import com.mosaic.backend.workflow.WorkflowRule;
import com.mosaic.backend.workflow.WorkflowRuleRepository;
import com.mosaic.backend.workflow.WorkflowTrigger;
import com.mosaic.backend.workspace.WorkspaceService;

@Service
@RequiredArgsConstructor
public class BlueprintService {

    private final BlueprintRepository blueprintRepository;
    private final PipelineStageRepository stageRepository;
    private final CustomFieldRepository fieldRepository;
    private final LeadRepository leadRepository;
    private final CompanyRepository companyRepository;
    private final WorkflowRuleRepository ruleRepository;
    private final JobStatusRepository jobStatusRepository;
    private final SampleDataService sampleDataService;

    public List<BlueprintResponse> list() {
        return blueprintRepository.findAllByOrderByNameAsc().stream()
                .map(BlueprintResponse::from).toList();
    }

    public BlueprintResponse get(String code) {
        return BlueprintResponse.from(find(code));
    }

    public boolean exists(String code) {
        return blueprintRepository.findByCode(code).isPresent();
    }

    // Logged-in owner picks a template (without personalization)
    public ApplyResult apply(String code, boolean sampleData) {
        return apply(code, sampleData, null);
    }

    // Logged-in owner picks a template, optionally personalized. Allowed only once per workspace.
    @Transactional
    public ApplyResult apply(String code, boolean sampleData, Personalization personalization) {
        Long companyId = TenantContext.get();
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));
        if (company.getBlueprintCode() != null) {
            throw new IllegalArgumentException(
                    "This workspace already uses a template. Send a change request to our team instead.");
        }
        return applyToCompany(companyId, code, sampleData, personalization);
    }

    // Used at registration. The company id is passed in because there is no login (no TenantContext) yet
    @Transactional
    public ApplyResult applyToCompany(Long companyId, String code, boolean sampleData) {
        return applyToCompany(companyId, code, sampleData, null);
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public ApplyResult applyToCompany(Long companyId, String code, boolean sampleData,
                                      Personalization personalization) {
        Blueprint bp = find(code);
        Map<String, Object> def = bp.getDefinition();
        if (personalization != null) {
            def = personalize(def, personalization);
        }
        List<String> stageNames = (List<String>) def.getOrDefault("stages", List.of());
        List<Map<String, Object>> fields = (List<Map<String, Object>>) def.getOrDefault("fields", List.of());

        // 1) Stages: replace them if the company has no leads yet, otherwise only add missing ones
        boolean replaced = false;
        int stagesAdded = 0;
        List<PipelineStage> existing = stageRepository.findByCompanyIdOrderBySortOrderAsc(companyId);
        if (!leadRepository.existsByCompanyId(companyId)) {
            stageRepository.deleteAll(existing);
            stageRepository.flush();   // run the deletes now, so new stages with the same names don't clash
            existing = List.of();
            replaced = true;
        }
        Set<String> have = existing.stream()
                .map(s -> s.getName().toLowerCase()).collect(Collectors.toSet());
        int order = existing.stream().mapToInt(PipelineStage::getSortOrder).max().orElse(0);
        for (String name : stageNames) {
            if (have.add(name.toLowerCase())) {
                PipelineStage s = new PipelineStage();
                s.setCompanyId(companyId);
                s.setName(name);
                s.setSortOrder(++order);
                stageRepository.save(s);
                stagesAdded++;
            }
        }

        // 2) Custom fields: add the ones the company doesn't have, never overwrite
        int fieldsAdded = 0;
        for (Map<String, Object> f : fields) {
            EntityType entityType = EntityType.valueOf((String) f.get("entityType"));
            String key = (String) f.get("key");
            if (fieldRepository.existsByCompanyIdAndEntityTypeAndFieldKey(companyId, entityType, key)) {
                continue;
            }
            CustomFieldDefinition d = new CustomFieldDefinition();
            d.setCompanyId(companyId);
            d.setEntityType(entityType);
            d.setFieldKey(key);
            d.setLabel((String) f.get("label"));
            d.setType(FieldType.valueOf((String) f.get("type")));
            d.setRequired(Boolean.TRUE.equals(f.get("required")));
            d.setOptions((List<String>) f.get("options"));
            fieldRepository.save(d);
            fieldsAdded++;
        }

        // 2b) Workflow rules: add the ones this company doesn't have yet
        List<Map<String, Object>> workflows =
                (List<Map<String, Object>>) def.getOrDefault("workflows", List.of());
        Map<String, Long> stageIds = stageRepository.findByCompanyIdOrderBySortOrderAsc(companyId).stream()
                .collect(Collectors.toMap(st -> st.getName().toLowerCase(), PipelineStage::getId, (a, b) -> a));
        int rulesAdded = 0;
        for (Map<String, Object> w : workflows) {
            String ruleName = (String) w.get("name");
            if (ruleRepository.existsByCompanyIdAndName(companyId, ruleName)) {
                continue;
            }
            WorkflowTrigger trigger = WorkflowTrigger.valueOf((String) w.get("trigger"));
            Long triggerStageId = null;
            if (trigger == WorkflowTrigger.LEAD_STAGE_CHANGED) {
                triggerStageId = stageIds.get(((String) w.get("stage")).toLowerCase());
                if (triggerStageId == null) {
                    continue;   // the company has no such stage, so skip this rule
                }
            }
            WorkflowRule rule = new WorkflowRule();
            rule.setCompanyId(companyId);
            rule.setName(ruleName);
            rule.setTriggerType(trigger);
            rule.setTriggerStageId(triggerStageId);
            rule.setTaskTitle((String) w.get("taskTitle"));
            rule.setDueInDays(((Number) w.getOrDefault("dueInDays", 1)).intValue());
            rule.setAssignTo(AssignTarget.valueOf((String) w.getOrDefault("assignTo", "LEAD_ASSIGNEE")));
            ruleRepository.save(rule);
            rulesAdded++;
        }

        // 2c) Job statuses (service job cards, repair jobs...), only when the template uses the JOBS module
        List<String> chosenModules = (List<String>) def.getOrDefault("modules", List.of());
        List<Map<String, Object>> jobStatuses =
                (List<Map<String, Object>>) def.getOrDefault("jobStatuses", List.of());
        if (chosenModules.contains("JOBS") && !jobStatuses.isEmpty()) {
            List<JobStatus> haveStatuses = jobStatusRepository.findByCompanyIdOrderBySortOrderAsc(companyId);
            Set<String> haveNames = haveStatuses.stream()
                    .map(s -> s.getName().toLowerCase()).collect(Collectors.toSet());
            int jobOrder = haveStatuses.stream().mapToInt(JobStatus::getSortOrder).max().orElse(0);
            for (Map<String, Object> js : jobStatuses) {
                String name = (String) js.get("name");
                if (haveNames.add(name.toLowerCase())) {
                    JobStatus s = new JobStatus();
                    s.setCompanyId(companyId);
                    s.setName(name);
                    s.setSortOrder(++jobOrder);
                    s.setKind(JobKind.valueOf((String) js.getOrDefault("kind", "OPEN")));
                    jobStatusRepository.save(s);
                }
            }
        }

        // 3) Remember which template this company uses
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));
        company.setBlueprintCode(code);
        List<String> templateModules = (List<String>) def.get("modules");
        if (templateModules != null) {
            company.setModules(new ArrayList<>(templateModules));
        }
        Map<String, String> templateLabels = (Map<String, String>) def.get("labels");
        if (templateLabels != null) {
            company.setLabels(new HashMap<>(templateLabels));
        }
        companyRepository.save(company);

        boolean sampleLoaded = sampleData
                && sampleDataService.load(companyId, (Map<String, Object>) def.get("sample"));
        return new ApplyResult(code, replaced, stagesAdded, fieldsAdded, rulesAdded, sampleLoaded);
    }

    // Returns a copy of the template with only what the visitor chose. Never adds anything new.
    @SuppressWarnings("unchecked")
    private Map<String, Object> personalize(Map<String, Object> def, Personalization p) {
        Map<String, Object> out = new HashMap<>(def);

        if (p.stages() != null) {
            List<String> all = (List<String>) def.getOrDefault("stages", List.of());
            List<String> picked = pick(all, p.stages(), s -> s, "stage");
            if (picked.size() < 2) {
                throw new IllegalArgumentException("Keep at least 2 pipeline stages");
            }
            out.put("stages", picked);
        }
        if (p.fields() != null) {
            List<Map<String, Object>> all = (List<Map<String, Object>>) def.getOrDefault("fields", List.of());
            out.put("fields", pick(all, p.fields(), f -> (String) f.get("key"), "field"));
        }
        if (p.workflows() != null) {
            List<Map<String, Object>> all = (List<Map<String, Object>>) def.getOrDefault("workflows", List.of());
            out.put("workflows", pick(all, p.workflows(), w -> (String) w.get("name"), "workflow"));
        }
        if (p.modules() != null) {
            List<String> all = (List<String>) def.getOrDefault("modules", List.of());
            out.put("modules", pick(all, p.modules(), m -> m, "module"));
        }
        if (p.labels() != null) {
            Map<String, String> labels = new HashMap<>(
                    (Map<String, String>) def.getOrDefault("labels", Map.of()));
            for (Map.Entry<String, String> e : p.labels().entrySet()) {
                // any label the app knows is allowed, even if this template's JSON does not list it
                if (!WorkspaceService.isLabelKey(e.getKey())) {
                    throw new IllegalArgumentException("Unknown label: " + e.getKey());
                }
                String v = e.getValue();
                if (v == null || v.isBlank() || v.trim().length() > 40) {
                    throw new IllegalArgumentException("Label '" + e.getKey() + "' must be 1-40 characters");
                }
                labels.put(e.getKey(), v.trim());
            }
            out.put("labels", labels);
        }
        return out;
    }

    // Keeps only the template items the visitor asked for (template order is preserved).
    // A name the template doesn't have is rejected.
    private <T> List<T> pick(List<T> available, List<String> wanted,
                             Function<T, String> nameOf, String what) {
        Set<String> known = available.stream()
                .map(a -> nameOf.apply(a).toLowerCase()).collect(Collectors.toSet());
        Set<String> want = new HashSet<>();
        for (String w : wanted) {
            String n = w == null ? "" : w.trim().toLowerCase();
            if (!known.contains(n)) {
                throw new IllegalArgumentException("Unknown " + what + ": " + w);
            }
            want.add(n);
        }
        return available.stream()
                .filter(a -> want.contains(nameOf.apply(a).toLowerCase()))
                .toList();
    }

    private Blueprint find(String code) {
        return blueprintRepository.findByCode(code)
                .orElseThrow(() -> new ResourceNotFoundException("Template not found"));
    }
}