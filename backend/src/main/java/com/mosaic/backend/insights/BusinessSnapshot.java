package com.mosaic.backend.insights;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The "printed summary sheet" the AI gets: counts only, never names, phones or emails of real people.
 */
public record BusinessSnapshot(
        String businessName,
        String date,
        List<String> modules,
        long leadsTotal,
        long leadsNewLast7Days,
        long leadsNewPrevious7Days,
        long leadsNotUpdated3Days,
        long leadsNotUpdated7Days,
        List<StageLine> stages,
        List<SourceLine> sources,
        long customersTotal,
        long customersNewLast7Days,
        long tasksOpen,
        long tasksOverdue,
        long tasksDueToday,
        long tasksDueNext7Days,
        long tasksUnassigned,
        Map<String, Object> payments) {

    public record StageLine(String stage, long leads, long notUpdated7Days) {
    }

    public record SourceLine(String source, long leads) {
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("businessName", businessName);
        m.put("today", date);
        m.put("enabledModules", modules);

        Map<String, Object> leads = new LinkedHashMap<>();
        leads.put("total", leadsTotal);
        leads.put("newInLast7Days", leadsNewLast7Days);
        leads.put("newInThe7DaysBefore", leadsNewPrevious7Days);
        leads.put("notUpdatedFor3Days", leadsNotUpdated3Days);
        leads.put("notUpdatedFor7Days", leadsNotUpdated7Days);
        List<Object> st = new ArrayList<>();
        for (StageLine s : stages) {
            Map<String, Object> one = new LinkedHashMap<>();
            one.put("stage", s.stage());
            one.put("leads", s.leads());
            one.put("notUpdatedFor7Days", s.notUpdated7Days());
            st.add(one);
        }
        leads.put("byStage_inPipelineOrder", st);
        List<Object> so = new ArrayList<>();
        for (SourceLine s : sources) {
            Map<String, Object> one = new LinkedHashMap<>();
            one.put("source", s.source());
            one.put("leads", s.leads());
            so.add(one);
        }
        leads.put("bySource", so);
        m.put("leads", leads);

        Map<String, Object> customers = new LinkedHashMap<>();
        customers.put("total", customersTotal);
        customers.put("newInLast7Days", customersNewLast7Days);
        m.put("customers", customers);

        Map<String, Object> tasks = new LinkedHashMap<>();
        tasks.put("open", tasksOpen);
        tasks.put("overdue", tasksOverdue);
        tasks.put("dueToday", tasksDueToday);
        tasks.put("dueInNext7Days", tasksDueNext7Days);
        tasks.put("openAndUnassigned", tasksUnassigned);
        m.put("tasks", tasks);

        if (payments != null && !payments.isEmpty()) {
            m.put("payments_amountsInRupees", payments);
        }
        return m;
    }
}