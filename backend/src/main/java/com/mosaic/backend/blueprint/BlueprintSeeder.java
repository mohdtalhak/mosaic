package com.mosaic.backend.blueprint;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.InputStream;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Component
@RequiredArgsConstructor
public class BlueprintSeeder implements ApplicationRunner {

    private static final Set<String> FIELD_TYPES = Set.of("TEXT", "NUMBER", "DATE", "BOOLEAN", "DROPDOWN");
    private static final Set<String> ENTITY_TYPES = Set.of("CUSTOMER", "LEAD", "ITEM", "JOB", "APPOINTMENT");
    private static final Set<String> JOB_KINDS = Set.of("OPEN", "DONE", "CANCELLED");
    private static final Set<String> APPOINTMENT_STATUSES = Set.of("SCHEDULED", "DONE", "CANCELLED", "NO_SHOW");
    private static final Set<String> KNOWN_MODULES = Set.of(
            "LEADS", "CUSTOMERS", "TASKS", "PAYMENTS", "INVENTORY", "APPOINTMENTS", "JOBS", "RENEWALS");

    private final BlueprintRepository repository;
    private final ObjectMapper mapper;

    @Value("${mosaic.blueprints.seed:true}")
    private boolean enabled;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (!enabled) {
            return;
        }
        Resource[] files = new PathMatchingResourcePatternResolver().getResources("classpath:blueprints/*.json");
        for (Resource file : files) {
            try (InputStream in = file.getInputStream()) {
                save(file.getFilename(), mapper.readValue(in, Map.class));
            } catch (Exception e) {
                log.error("Template file {} could not be loaded: {}", file.getFilename(), e.getMessage());
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void save(String fileName, Map<String, Object> file) {
        String code = (String) file.get("code");
        String name = (String) file.get("name");
        Map<String, Object> def = (Map<String, Object>) file.get("definition");
        if (code == null || name == null || def == null) {
            log.error("Template file {} skipped: needs code, name and definition", fileName);
            return;
        }
        List<String> problems = problems(def);
        if (!problems.isEmpty()) {
            log.error("Template file {} skipped, {} problem(s):", fileName, problems.size());
            problems.forEach(p -> log.error("  - {}", p));
            return;
        }
        Blueprint bp = repository.findByCode(code).orElseGet(() -> {
            Blueprint b = new Blueprint();
            b.setCode(code);
            if (file.get("priceMonthly") instanceof Number n) {
                b.setPriceMonthly(n.intValue());    // only for a new template, an admin's price is never overwritten
            }
            return b;
        });
        bp.setName(name);
        bp.setDescription((String) file.get("description"));
        bp.setBusinessType((String) file.get("businessType"));
        bp.setDefinition(def);
        repository.save(bp);
        log.info("Template '{}' loaded from {}", code, fileName);
    }

    @SuppressWarnings("unchecked")
    private List<String> problems(Map<String, Object> def) {
        List<String> out = new ArrayList<>();
        List<String> stages = (List<String>) def.getOrDefault("stages", List.of());
        List<Map<String, Object>> fields = maps(def, "fields");
        List<Map<String, Object>> workflows = maps(def, "workflows");
        Map<String, Object> sample = (Map<String, Object>) def.getOrDefault("sample", Map.of());
        List<String> modules = (List<String>) def.getOrDefault("modules", List.of());

        if (stages.size() < 2) {
            out.add("needs at least 2 stages");
        }
        List<String> stagesLower = stages.stream().map(String::toLowerCase).toList();

        Map<String, Map<String, Object>> fieldByKey = new HashMap<>();
        for (Map<String, Object> f : fields) {
            String type = (String) f.get("type");
            String entity = (String) f.get("entityType");
            String key = (String) f.get("key");
            if (key == null || !FIELD_TYPES.contains(type) || !ENTITY_TYPES.contains(entity)) {
                out.add("bad field: " + f);
                continue;
            }
            if (type.equals("DROPDOWN") && (f.get("options") == null || ((List<?>) f.get("options")).isEmpty())) {
                out.add("dropdown field '" + key + "' has no options");
            }
            if (fieldByKey.put(entity + ":" + key, f) != null) {
                out.add("field '" + key + "' appears twice for " + entity);
            }
        }

        for (Map<String, Object> w : workflows) {
            if ("LEAD_STAGE_CHANGED".equals(w.get("trigger"))
                    && (w.get("stage") == null || !stagesLower.contains(((String) w.get("stage")).toLowerCase()))) {
                out.add("workflow '" + w.get("name") + "' uses an unknown stage: " + w.get("stage"));
            }
        }

        // job statuses: unique names, valid kinds, at least one open and one done status
        List<Map<String, Object>> jobStatuses = maps(def, "jobStatuses");
        Set<String> jobStatusNames = new HashSet<>();
        boolean hasOpen = false, hasDone = false;
        for (Map<String, Object> js : jobStatuses) {
            String jsName = (String) js.get("name");
            String kind = String.valueOf(js.getOrDefault("kind", "OPEN"));
            if (jsName == null || !jobStatusNames.add(jsName.toLowerCase())) {
                out.add("job status missing a name or used twice: " + js);
            }
            if (!JOB_KINDS.contains(kind)) {
                out.add("job status '" + jsName + "' has a bad kind: " + kind);
            }
            hasOpen |= kind.equals("OPEN");
            hasDone |= kind.equals("DONE");
        }
        if (modules.contains("JOBS") && jobStatuses.isEmpty()) {
            out.add("the JOBS module needs jobStatuses");
        }
        if (!jobStatuses.isEmpty() && (!hasOpen || !hasDone)) {
            out.add("jobStatuses needs at least one OPEN and one DONE status");
        }

        // appointment types and renewal types are plain lists of text
        for (String key : List.of("appointmentTypes", "renewalTypes")) {
            Object v = def.get(key);
            if (v != null && !(v instanceof List<?> l && l.stream().allMatch(o -> o instanceof String))) {
                out.add(key + " must be a list of text");
            }
        }

        // renewal rules: what happens when a job is finished
        List<Map<String, Object>> renewalRules = maps(def, "renewalRules");
        if (!renewalRules.isEmpty() && !(modules.contains("RENEWALS") && modules.contains("JOBS"))) {
            out.add("renewalRules need both the JOBS and the RENEWALS module");
        }
        for (Map<String, Object> rule : renewalRules) {
            if (!(rule.get("title") instanceof String)) {
                out.add("a renewal rule needs a title: " + rule);
            }
            if (rule.get("afterMonths") != null
                    && !(rule.get("afterMonths") instanceof Number n && n.intValue() >= 1 && n.intValue() <= 120)) {
                out.add("renewal rule '" + rule.get("title") + "': afterMonths must be 1 to 120");
            }
            if (rule.get("remindDaysBefore") != null
                    && !(rule.get("remindDaysBefore") instanceof Number n && n.intValue() >= 0 && n.intValue() <= 365)) {
                out.add("renewal rule '" + rule.get("title") + "': remindDaysBefore must be 0 to 365");
            }
            if ((rule.get("matchField") == null) != (rule.get("matchValues") == null)) {
                out.add("renewal rule '" + rule.get("title") + "': matchField and matchValues go together");
            }
            for (String key : List.of("matchField", "dateField")) {
                if (rule.get(key) instanceof String f && !fieldByKey.containsKey("JOB:" + f)) {
                    out.add("renewal rule '" + rule.get("title") + "': " + key + " '" + f + "' is not a JOB field");
                }
            }
        }

        List<Map<String, Object>> sampleLeads = maps(sample, "leads");
        List<String> customerNames = maps(sample, "customers").stream().map(c -> (String) c.get("name")).toList();
        List<String> leadNames = sampleLeads.stream().map(l -> (String) l.get("name")).toList();
        for (Map<String, Object> l : sampleLeads) {
            if (!stagesLower.contains(String.valueOf(l.get("stage")).toLowerCase())) {
                out.add("sample lead '" + l.get("name") + "' uses an unknown stage: " + l.get("stage"));
            }
            if (l.get("customer") != null && !customerNames.contains(l.get("customer"))) {
                out.add("sample lead '" + l.get("name") + "' points at a missing customer: " + l.get("customer"));
            }
            checkCustom(out, "LEAD", l, fieldByKey);
        }
        for (Map<String, Object> c : maps(sample, "customers")) {
            checkCustom(out, "CUSTOMER", c, fieldByKey);
        }
        for (Map<String, Object> i : maps(sample, "items")) {
            checkCustom(out, "ITEM", i, fieldByKey);
            if (i.get("reservedFor") != null && !leadNames.contains(i.get("reservedFor"))) {
                out.add("sample item '" + i.get("name") + "' is reserved for a missing lead: " + i.get("reservedFor"));
            }
        }
        for (Map<String, Object> j : maps(sample, "jobs")) {
            if (!jobStatusNames.contains(String.valueOf(j.get("status")).toLowerCase())) {
                out.add("sample job '" + j.get("title") + "' uses an unknown status: " + j.get("status"));
            }
            if (j.get("customer") != null && !customerNames.contains(j.get("customer"))) {
                out.add("sample job '" + j.get("title") + "' points at a missing customer: " + j.get("customer"));
            }
            checkCustom(out, "JOB", j, fieldByKey);
        }
        for (Map<String, Object> a : maps(sample, "appointments")) {
            String title = String.valueOf(a.get("title"));
            if (a.get("title") == null) {
                out.add("a sample appointment needs a title: " + a);
            }
            String status = String.valueOf(a.getOrDefault("status", "SCHEDULED")).toUpperCase();
            if (!APPOINTMENT_STATUSES.contains(status)) {
                out.add("sample appointment '" + title + "' has a bad status: " + status);
            }
            if (a.get("at") != null) {
                try {
                    LocalTime.parse(String.valueOf(a.get("at")));
                } catch (Exception e) {
                    out.add("sample appointment '" + title + "' has a bad time (use HH:mm): " + a.get("at"));
                }
            }
            if (a.get("customer") != null && !customerNames.contains(a.get("customer"))) {
                out.add("sample appointment '" + title + "' points at a missing customer: " + a.get("customer"));
            }
            if (a.get("lead") != null && !leadNames.contains(a.get("lead"))) {
                out.add("sample appointment '" + title + "' points at a missing lead: " + a.get("lead"));
            }
            checkCustom(out, "APPOINTMENT", a, fieldByKey);
        }
        for (Map<String, Object> r : maps(sample, "renewals")) {
            String title = String.valueOf(r.get("title"));
            if (r.get("title") == null) {
                out.add("a sample renewal needs a title: " + r);
            }
            if (r.get("customer") != null && !customerNames.contains(r.get("customer"))) {
                out.add("sample renewal '" + title + "' points at a missing customer: " + r.get("customer"));
            }
            if (r.get("lead") != null && !leadNames.contains(r.get("lead"))) {
                out.add("sample renewal '" + title + "' points at a missing lead: " + r.get("lead"));
            }
        }
        for (Map<String, Object> t : maps(sample, "tasks")) {
            if (t.get("lead") != null && !leadNames.contains(t.get("lead"))) {
                out.add("sample task '" + t.get("title") + "' points at a missing lead: " + t.get("lead"));
            }
        }
        for (Map<String, Object> p : maps(sample, "payments")) {
            if (p.get("lead") != null && !leadNames.contains(p.get("lead"))) {
                out.add("sample payment '" + p.get("note") + "' points at a missing lead: " + p.get("lead"));
            }
            if (p.get("customer") != null && !customerNames.contains(p.get("customer"))) {
                out.add("sample payment '" + p.get("note") + "' points at a missing customer: " + p.get("customer"));
            }
        }

        for (String m : modules) {
            if (!KNOWN_MODULES.contains(m)) {
                log.warn("Template uses an unusual module name: {}", m);
            }
        }
        return out;
    }

    // custom values in demo data must use defined fields, and dropdown values must be real options
    @SuppressWarnings("unchecked")
    private void checkCustom(List<String> out, String entity, Map<String, Object> row,
                             Map<String, Map<String, Object>> fieldByKey) {
        Object custom = row.get("custom");
        if (custom == null) {
            return;
        }
        for (Map.Entry<String, Object> e : ((Map<String, Object>) custom).entrySet()) {
            Map<String, Object> def = fieldByKey.get(entity + ":" + e.getKey());
            String who = String.valueOf(row.getOrDefault("name", row.get("title")));
            if (def == null) {
                out.add("sample '" + who + "' uses an undefined " + entity + " field: " + e.getKey());
            } else if ("DROPDOWN".equals(def.get("type"))
                    && !((List<?>) def.get("options")).contains(e.getValue())) {
                out.add("sample '" + who + "': '" + e.getValue() + "' is not an option of " + e.getKey());
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> maps(Map<String, Object> m, String key) {
        Object v = m.get(key);
        return v == null ? List.of() : (List<Map<String, Object>>) v;
    }
}