package com.mosaic.backend.admin;

import com.mosaic.backend.customfield.EntityType;
import com.mosaic.backend.customfield.FieldType;
import com.mosaic.backend.workflow.AssignTarget;
import com.mosaic.backend.workflow.WorkflowTrigger;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// Checks the structure of a template definition and gives a clear message for the first problem.
final class TemplateValidator {

    private static final Set<String> TOP_KEYS =
            Set.of("stages", "fields", "workflows", "modules", "labels", "sample");
    private static final Set<String> MODULES = Set.of("LEADS", "CUSTOMERS", "TASKS", "PAYMENTS");
    private static final Pattern FIELD_KEY = Pattern.compile("[a-z][a-z0-9_]{0,39}");
    private static final Pattern LABEL_KEY = Pattern.compile("[a-z]{2,20}");

    private TemplateValidator() {}

    static void validate(Map<String, Object> def) {
        for (String k : def.keySet()) {
            if (!TOP_KEYS.contains(k)) {
                throw bad("Unknown key '" + k + "' in definition (allowed: " + TOP_KEYS + ")");
            }
        }
        List<String> stages = stages(def);
        Map<String, List<String>> fields = fields(def);
        workflows(def, stages);
        modules(def);
        labels(def);
        sample(def, stages, fields);
    }

    // ---- stages -------------------------------------------------------------------------
    private static List<String> stages(Map<String, Object> def) {
        List<?> raw = list(def.get("stages"), "stages", true);
        if (raw.size() < 2 || raw.size() > 15) {
            throw bad("stages: a template needs 2 to 15 stages");
        }
        List<String> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Object o : raw) {
            String s = text(o, "stage name", 50);
            if (!seen.add(s.toLowerCase())) {
                throw bad("Duplicate stage: " + s);
            }
            out.add(s);
        }
        return out;
    }

    // ---- fields: returns "ENTITY:key" -> dropdown options (empty list when not a dropdown) ---
    private static Map<String, List<String>> fields(Map<String, Object> def) {
        Map<String, List<String>> out = new LinkedHashMap<>();
        List<?> raw = list(def.get("fields"), "fields", false);
        if (raw.size() > 30) {
            throw bad("fields: at most 30 fields");
        }
        int i = 0;
        for (Object o : raw) {
            i++;
            final String where = "fields[" + i + "]";
            Map<String, Object> f = map(o, where);

            String entity = text(f.get("entityType"), where + ".entityType", 20);
            try {
                EntityType.valueOf(entity);
            } catch (IllegalArgumentException e) {
                throw bad(where + ": unknown entityType '" + entity + "'");
            }
            String key = text(f.get("key"), where + ".key", 40);
            if (!FIELD_KEY.matcher(key).matches()) {
                throw bad(where + ".key must be lower_snake_case, for example service_type");
            }
            text(f.get("label"), where + ".label", 60);
            String type = text(f.get("type"), where + ".type", 20);
            try {
                FieldType.valueOf(type);
            } catch (IllegalArgumentException e) {
                throw bad(where + ": unknown type '" + type + "'");
            }
            List<String> options = List.of();
            if ("DROPDOWN".equals(type)) {
                List<?> opts = list(f.get("options"), where + ".options", true);
                if (opts.isEmpty() || opts.size() > 30) {
                    throw bad(where + ": a DROPDOWN needs 1 to 30 options");
                }
                options = opts.stream().map(x -> text(x, where + " option", 60)).toList();
            }
            if (out.put(entity + ":" + key, options) != null) {
                throw bad("Duplicate field '" + key + "' for " + entity);
            }
        }
        return out;
    }

    // ---- workflows ----------------------------------------------------------------------
    private static void workflows(Map<String, Object> def, List<String> stages) {
        Set<String> stageSet = lower(stages);
        List<?> raw = list(def.get("workflows"), "workflows", false);
        if (raw.size() > 20) {
            throw bad("workflows: at most 20 rules");
        }
        Set<String> names = new HashSet<>();
        int i = 0;
        for (Object o : raw) {
            i++;
            String where = "workflows[" + i + "]";
            Map<String, Object> w = map(o, where);

            String name = text(w.get("name"), where + ".name", 100);
            if (!names.add(name.toLowerCase())) {
                throw bad("Duplicate workflow name: " + name);
            }
            String trigger = text(w.get("trigger"), where + ".trigger", 40);
            WorkflowTrigger t;
            try {
                t = WorkflowTrigger.valueOf(trigger);
            } catch (IllegalArgumentException e) {
                throw bad(where + ": unknown trigger '" + trigger + "'");
            }
            if (t == WorkflowTrigger.LEAD_STAGE_CHANGED) {
                String st = text(w.get("stage"), where + ".stage", 50);
                if (!stageSet.contains(st.toLowerCase())) {
                    throw bad(where + " ('" + name + "'): stage '" + st + "' is not in the stages list");
                }
            }
            text(w.get("taskTitle"), where + ".taskTitle", 200);
            Object days = w.get("dueInDays");
            if (days != null && (!(days instanceof Number n) || n.intValue() < 0 || n.intValue() > 365)) {
                throw bad(where + ".dueInDays must be a number from 0 to 365");
            }
            Object assign = w.get("assignTo");
            if (assign != null) {
                String a = text(assign, where + ".assignTo", 40);
                try {
                    AssignTarget.valueOf(a);
                } catch (IllegalArgumentException e) {
                    throw bad(where + ": unknown assignTo '" + a + "'");
                }
            }
        }
    }

    // ---- modules ------------------------------------------------------------------------
    private static void modules(Map<String, Object> def) {
        List<?> raw = list(def.get("modules"), "modules", true);
        if (raw.isEmpty()) {
            throw bad("modules: switch on at least one module");
        }
        Set<String> seen = new HashSet<>();
        for (Object o : raw) {
            String m = text(o, "module", 30);
            if (!MODULES.contains(m)) {
                throw bad("Unknown module '" + m + "' (allowed: " + MODULES + ")");
            }
            if (!seen.add(m)) {
                throw bad("Duplicate module: " + m);
            }
        }
    }

    // ---- labels -------------------------------------------------------------------------
    private static void labels(Map<String, Object> def) {
        Object raw = def.get("labels");
        if (raw == null) {
            return;
        }
        map(raw, "labels").forEach((k, v) -> {
            if (!LABEL_KEY.matcher(k).matches()) {
                throw bad("labels: key '" + k + "' must be lowercase letters, for example customer");
            }
            text(v, "label '" + k + "'", 40);
        });
    }

    // ---- sample data --------------------------------------------------------------------
    private static void sample(Map<String, Object> def, List<String> stages,
                               Map<String, List<String>> fields) {
        Object raw = def.get("sample");
        if (raw == null) {
            return;
        }
        Map<String, Object> s = map(raw, "sample");
        Set<String> stageSet = lower(stages);

        Set<String> customerNames = new HashSet<>();
        for (Object o : list(s.get("customers"), "sample.customers", false)) {
            Map<String, Object> c = map(o, "sample customer");
            String name = text(c.get("name"), "sample customer name", 100);
            customerNames.add(name.toLowerCase());
            customFields(c, "CUSTOMER", fields, "sample customer '" + name + "'");
        }

        Set<String> leadNames = new HashSet<>();
        for (Object o : list(s.get("leads"), "sample.leads", false)) {
            Map<String, Object> l = map(o, "sample lead");
            String name = text(l.get("name"), "sample lead name", 100);
            leadNames.add(name.toLowerCase());
            Object st = l.get("stage");
            if (st != null && !stageSet.contains(String.valueOf(st).toLowerCase())) {
                throw bad("sample lead '" + name + "' uses stage '" + st + "', which is not in stages");
            }
            customFields(l, "LEAD", fields, "sample lead '" + name + "'");
            Object cust = l.get("customer");
            if (cust != null && !customerNames.contains(String.valueOf(cust).toLowerCase())) {
                throw bad("sample lead '" + name + "' links to customer '" + cust
                        + "', who is not in sample.customers");
            }
        }

        for (Object o : list(s.get("tasks"), "sample.tasks", false)) {
            Map<String, Object> t = map(o, "sample task");
            Object lead = t.get("lead");
            if (lead != null && !leadNames.contains(String.valueOf(lead).toLowerCase())) {
                throw bad("sample task '" + t.get("title") + "' links to lead '" + lead
                        + "', who is not in sample.leads");
            }
        }
    }

    private static void customFields(Map<String, Object> row, String entity,
                                     Map<String, List<String>> fields, String who) {
        Object c = row.get("custom");
        if (c == null) {
            return;
        }
        map(c, who + ".custom").forEach((k, v) -> {
            List<String> options = fields.get(entity + ":" + k);
            if (options == null) {
                throw bad(who + " uses " + entity.toLowerCase() + " field '" + k
                        + "', which is not declared in fields");
            }
            if (!options.isEmpty() && !options.contains(String.valueOf(v))) {
                throw bad(who + ": '" + v + "' is not one of the options for '" + k + "'");
            }
        });
    }

    // ---- small helpers ------------------------------------------------------------------
    private static IllegalArgumentException bad(String message) {
        return new IllegalArgumentException(message);
    }

    private static Set<String> lower(List<String> values) {
        return values.stream().map(String::toLowerCase).collect(Collectors.toSet());
    }

    private static List<?> list(Object o, String what, boolean required) {
        if (o == null) {
            if (required) {
                throw bad(what + " is required");
            }
            return List.of();
        }
        if (!(o instanceof List<?> l)) {
            throw bad(what + " must be a list");
        }
        return l;
    }

    private static Map<String, Object> map(Object o, String what) {
        if (!(o instanceof Map<?, ?> m)) {
            throw bad(what + " must be an object");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        m.forEach((k, v) -> out.put(String.valueOf(k), v));
        return out;
    }

    private static String text(Object o, String what, int max) {
        if (!(o instanceof String s) || s.isBlank()) {
            throw bad(what + " must be non-empty text");
        }
        String t = s.trim();
        if (t.length() > max) {
            throw bad(what + " is too long (max " + max + " characters)");
        }
        return t;
    }
}