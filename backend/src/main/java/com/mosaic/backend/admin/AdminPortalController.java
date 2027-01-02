package com.mosaic.backend.admin;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// Read-only platform admin portal under /api/admin/portal. Only a verified user whose email is in
// mosaic.admin.emails gets in (see JwtAuthFilter and SecurityConfig). Every look at a business's data
// is written to admin_audit_log.
// Note: jsonb columns (modules, labels, custom_data) arrive as JSON text, so the frontend should JSON.parse them.
@RestController
@RequestMapping("/api/admin/portal")
@RequiredArgsConstructor
public class AdminPortalController {

    // what the admin asks for  ->  real table (only these can ever be read)
    private static final Map<String, String> DATA = new LinkedHashMap<>();
    private static final List<String> COUNT_KEYS = List.of(
            "leads", "customers", "tasks", "appointments", "renewals", "payments", "inventory", "jobs", "activity");

    static {
        DATA.put("leads", "lead");
        DATA.put("customers", "customer");
        DATA.put("tasks", "task");
        DATA.put("appointments", "appointment");
        DATA.put("renewals", "renewal");
        DATA.put("payments", "payment");
        DATA.put("inventory", "inventory_item");
        DATA.put("stock-movements", "stock_movement");
        DATA.put("jobs", "job");
        DATA.put("job-notes", "job_note");
        DATA.put("job-parts", "job_part");
        DATA.put("activity", "activity");
        DATA.put("notifications", "notification");
        DATA.put("pipeline-stages", "pipeline_stage");
        DATA.put("custom-fields", "custom_field_definition");
        DATA.put("job-statuses", "job_status");
        DATA.put("workflow-rules", "workflow_rule");
    }

    private final JdbcTemplate jdbc;
    private final AdminAuditService audit;

    @Value("${mosaic.admin.emails:}")
    private List<String> adminEmails;

    // ---------- overview ----------

    @GetMapping("/overview")
    public Map<String, Object> overview() {
        Map<String, Object> out = new LinkedHashMap<>();

        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("companies", count("select count(*) from company c where 1=1" + notHq("c.id")));
        totals.put("users", count("select count(*) from app_user where 1=1" + notHq("company_id")));
        totals.put("leads", count("select count(*) from lead where 1=1" + notHq("company_id")));
        totals.put("customers", count("select count(*) from customer where 1=1" + notHq("company_id")));
        totals.put("tasks", count("select count(*) from task where 1=1" + notHq("company_id")));
        out.put("totals", totals);

        out.put("planStatus", clean(jdbc.queryForList(
                "select c.plan_status as status, count(*) as total from company c where 1=1" + notHq("c.id")
                        + " group by c.plan_status order by total desc")));

        out.put("templates", templateUsage());

        out.put("signupsLast30Days", clean(jdbc.queryForList(
                "select to_char(c.created_at at time zone 'Asia/Kolkata', 'YYYY-MM-DD') as day, count(*) as total "
                        + "from company c where c.created_at > now() - interval '30 days'" + notHq("c.id")
                        + " group by 1 order by 1")));

        out.put("subscriptionPayments", clean(jdbc.queryForList(
                "select status, count(*) as total, coalesce(sum(amount_paise), 0) as amount_paise "
                        + "from billing_payment where 1=1" + notHq("company_id") + " group by status")));

        out.put("recentSignups", clean(jdbc.queryForList(
                "select c.id, c.name, c.business_type, c.blueprint_code, c.plan_status, c.created_at, "
                        + "(select u.email from app_user u where u.company_id = c.id and u.role = 'OWNER' "
                        + "order by u.id limit 1) as owner_email "
                        + "from company c where 1=1" + notHq("c.id") + " order by c.id desc limit 10")));
        return out;
    }

    // ---------- which template is chosen by how many businesses ----------

    @GetMapping("/templates/popularity")
    public Map<String, Object> popularity() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("templates", templateUsage());
        out.put("noTemplateChosen", count(
                "select count(*) from company c where c.blueprint_code is null" + notHq("c.id")));
        return out;
    }

    private List<Map<String, Object>> templateUsage() {
        return clean(jdbc.queryForList(
                "select b.code, b.name, count(c.id) as companies from blueprint b "
                        + "left join company c on c.blueprint_code = b.code" + notHq("c.id")
                        + " group by b.code, b.name order by companies desc, b.name"));
    }

    // ---------- companies ----------

    @GetMapping("/companies")
    public ResponseEntity<List<Map<String, Object>>> companies(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "template", required = false) String template,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {

        StringBuilder where = new StringBuilder(" where 1=1");
        List<Object> args = new ArrayList<>();
        if (q != null && !q.isBlank()) {
            String like = "%" + q.trim().toLowerCase() + "%";
            where.append(" and (lower(c.name) like ? or exists (select 1 from app_user u "
                    + "where u.company_id = c.id and lower(u.email) like ?))");
            args.add(like);
            args.add(like);
        }
        if (status != null && !status.isBlank()) {
            where.append(" and c.plan_status = ?");
            args.add(status.trim().toUpperCase());
        }
        if (template != null && !template.isBlank()) {
            where.append(" and c.blueprint_code = ?");
            args.add(template.trim());
        }
        where.append(notHq("c.id"));

        int p = clampPage(page);
        int s = clampSize(size);
        long total = count("select count(*) from company c" + where, args.toArray());

        List<Object> listArgs = new ArrayList<>(args);
        listArgs.add(s);
        listArgs.add(p * s);
        List<Map<String, Object>> rows = clean(jdbc.queryForList(
                "select c.*, "
                        + "(select count(*) from app_user u where u.company_id = c.id) as user_count, "
                        + "(select u.email from app_user u where u.company_id = c.id and u.role = 'OWNER' "
                        + "order by u.id limit 1) as owner_email, "
                        + "(select u.full_name from app_user u where u.company_id = c.id and u.role = 'OWNER' "
                        + "order by u.id limit 1) as owner_name "
                        + "from company c" + where + " order by c.id desc limit ? offset ?",
                listArgs.toArray()));
        return page(rows, total);
    }

    @GetMapping("/companies/{id}")
    public Map<String, Object> company(@PathVariable("id") Long id, Authentication auth) {
        List<Map<String, Object>> rows = clean(jdbc.queryForList("select * from company where id = ?", id));
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Company not found");
        }
        audit.log(auth, "VIEW_COMPANY", id, "company detail");

        Map<String, Object> counts = new LinkedHashMap<>();
        for (String key : COUNT_KEYS) {
            counts.put(key, count("select count(*) from " + DATA.get(key) + " where company_id = ?", id));
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("company", rows.get(0));
        out.put("counts", counts);
        out.put("users", clean(jdbc.queryForList(
                "select id, full_name, email, role, active, email_verified, (google_sub is not null) as google_linked, "
                        + "created_at from app_user where company_id = ? order by id", id)));
        out.put("subscriptionPayments", clean(jdbc.queryForList(
                "select * from billing_payment where company_id = ? order by id desc", id)));
        return out;
    }

    // what = leads, customers, tasks, appointments, renewals, payments, inventory, stock-movements, jobs,
    //        job-notes, job-parts, activity, notifications, pipeline-stages, custom-fields, job-statuses, workflow-rules
    @GetMapping("/companies/{id}/data/{what}")
    public ResponseEntity<List<Map<String, Object>>> data(
            @PathVariable("id") Long id,
            @PathVariable("what") String what,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "25") int size,
            Authentication auth) {

        String table = DATA.get(what);
        if (table == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Unknown data set. Use one of: " + String.join(", ", DATA.keySet()));
        }
        int p = clampPage(page);
        int s = clampSize(size);
        audit.log(auth, "VIEW_DATA", id, what + " page " + p);

        long total = count("select count(*) from " + table + " where company_id = ?", id);
        List<Map<String, Object>> rows = clean(jdbc.queryForList(
                "select * from " + table + " where company_id = ? order by id desc limit ? offset ?",
                id, s, p * s));
        return page(rows, total);
    }

    // ---------- payments, template requests, audit ----------

    @GetMapping("/payments")
    public ResponseEntity<List<Map<String, Object>>> payments(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "25") int size) {
        int p = clampPage(page);
        int s = clampSize(size);
        long total = count("select count(*) from billing_payment");
        List<Map<String, Object>> rows = clean(jdbc.queryForList(
                "select bp.*, c.name as company_name from billing_payment bp "
                        + "left join company c on c.id = bp.company_id order by bp.id desc limit ? offset ?",
                s, p * s));
        return page(rows, total);
    }

    @GetMapping("/template-requests")
    public ResponseEntity<List<Map<String, Object>>> templateRequests(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "25") int size) {
        int p = clampPage(page);
        int s = clampSize(size);
        long total = count("select count(*) from template_request");
        List<Map<String, Object>> rows = clean(jdbc.queryForList(
                "select * from template_request order by id desc limit ? offset ?", s, p * s));
        return page(rows, total);
    }

    @GetMapping("/audit")
    public ResponseEntity<List<Map<String, Object>>> auditLog(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "25") int size) {
        int p = clampPage(page);
        int s = clampSize(size);
        long total = count("select count(*) from admin_audit_log");
        List<Map<String, Object>> rows = clean(jdbc.queryForList(
                "select * from admin_audit_log order by id desc limit ? offset ?", s, p * s));
        return page(rows, total);
    }

    // ---------- helpers ----------

    private ResponseEntity<List<Map<String, Object>>> page(List<Map<String, Object>> rows, long total) {
        return ResponseEntity.ok().header("X-Total-Count", String.valueOf(total)).body(rows);
    }

    private long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    private static int clampPage(int page) {
        return Math.max(0, page);
    }

    private static int clampSize(int size) {
        return Math.max(1, Math.min(size, 100));
    }

    // The admins' own company ("Mosaic HQ") is left out of every list and statistic
    private String notHq(String column) {
        List<String> emails = adminEmails == null ? List.of() : adminEmails.stream()
                .map(e -> e.trim().toLowerCase()).filter(e -> !e.isEmpty()).toList();
        if (emails.isEmpty()) {
            return "";
        }
        String marks = String.join(",", Collections.nCopies(emails.size(), "?"));
        List<Long> ids = jdbc.queryForList(
                "select distinct company_id from app_user where lower(email) in (" + marks + ")",
                Long.class, emails.toArray());
        if (ids.isEmpty()) {
            return "";
        }
        String joined = ids.stream().map(String::valueOf).collect(Collectors.joining(","));
        return " and " + column + " not in (" + joined + ")";
    }

    // jsonb values come back as database objects; turn them into plain JSON text
    private static List<Map<String, Object>> clean(List<Map<String, Object>> rows) {
        for (Map<String, Object> row : rows) {
            for (Map.Entry<String, Object> e : row.entrySet()) {
                Object v = e.getValue();
                if (v != null && v.getClass().getName().equals("org.postgresql.util.PGobject")) {
                    e.setValue(v.toString());
                }
            }
        }
        return rows;
    }
}