package com.mosaic.backend.blueprint;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Removes the demo rows a template loaded (rows marked is_sample), plus whatever hangs off them:
 * notes and activity, and tasks and payments linked to a demo lead or customer, and the reminder
 * tasks that a demo renewal created.
 * A real lead, job, appointment or stock item that pointed at a demo record stays, it just loses that link.
 * Demo stock items, jobs, appointments and renewals go too (their stock history, job notes and parts go with them).
 * Anything an owner edited is no longer marked as demo, so it stays.
 */
@Service
public class SampleDataCleaner {

    public record Counts(long leads, long customers, long tasks, long payments, long activity,
                         long items, long jobs, long appointments, long renewals) {
        public boolean any() {
            return leads + customers + tasks + payments + activity + items + jobs + appointments + renewals > 0;
        }
    }

    private static final String SAMPLE_LEADS = "select id from lead where company_id = :cid and is_sample";
    private static final String SAMPLE_CUSTOMERS = "select id from customer where company_id = :cid and is_sample";

    private static final String LINKED_TO_SAMPLE =
            " where company_id = :cid and (lead_id in (" + SAMPLE_LEADS + ")"
                    + " or customer_id in (" + SAMPLE_CUSTOMERS + "))";
    private static final String PAYMENT_WHERE =
            " where company_id = :cid and (is_sample or lead_id in (" + SAMPLE_LEADS + ")"
                    + " or customer_id in (" + SAMPLE_CUSTOMERS + "))";
    private static final String TASK_WHERE =
            " where company_id = :cid and (is_sample or lead_id in (" + SAMPLE_LEADS + ")"
                    + " or customer_id in (" + SAMPLE_CUSTOMERS + ")"
                    + " or id in (select task_id from renewal where company_id = :cid and is_sample"
                    + " and task_id is not null))";

    private final NamedParameterJdbcTemplate named;

    public SampleDataCleaner(NamedParameterJdbcTemplate named) {
        this.named = named;
    }

    /** What clearing would remove, without removing anything. */
    public Counts preview(Long companyId) {
        MapSqlParameterSource p = new MapSqlParameterSource("cid", companyId);
        return new Counts(
                count("select count(*) from lead where company_id = :cid and is_sample", p),
                count("select count(*) from customer where company_id = :cid and is_sample", p),
                count("select count(*) from task" + TASK_WHERE, p),
                count("select count(*) from payment" + PAYMENT_WHERE, p),
                count("select count(*) from activity" + LINKED_TO_SAMPLE, p),
                count("select count(*) from inventory_item where company_id = :cid and is_sample", p),
                count("select count(*) from job where company_id = :cid and is_sample", p),
                count("select count(*) from appointment where company_id = :cid and is_sample", p),
                count("select count(*) from renewal where company_id = :cid and is_sample", p));
    }

    @Transactional
    public Counts clear(Long companyId) {
        Counts before = preview(companyId);
        if (!before.any()) {
            return before;
        }
        MapSqlParameterSource p = new MapSqlParameterSource("cid", companyId);
        try {
            named.update("delete from activity" + LINKED_TO_SAMPLE, p);
            named.update("delete from task" + TASK_WHERE, p);       // before the renewals, it looks them up
            named.update("delete from payment" + PAYMENT_WHERE, p);
            named.update("delete from appointment where company_id = :cid and is_sample", p);
            named.update("delete from renewal where company_id = :cid and is_sample", p);
            named.update("delete from job where company_id = :cid and is_sample", p);
            named.update("delete from inventory_item where company_id = :cid and is_sample", p);
            named.update("update lead set customer_id = null where company_id = :cid and not is_sample"
                    + " and customer_id in (" + SAMPLE_CUSTOMERS + ")", p);
            named.update("delete from lead where company_id = :cid and is_sample", p);
            named.update("delete from customer where company_id = :cid and is_sample", p);
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Some demo records are still used by other data, so nothing was removed.");
        }
        return before;
    }

    private long count(String sql, MapSqlParameterSource p) {
        Long n = named.queryForObject(sql, p, Long.class);
        return n == null ? 0 : n;
    }
}