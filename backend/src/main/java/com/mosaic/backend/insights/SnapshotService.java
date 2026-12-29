package com.mosaic.backend.insights;

import com.mosaic.backend.company.Company;
import com.mosaic.backend.company.CompanyRepository;
import com.mosaic.backend.customer.Customer;
import com.mosaic.backend.customer.CustomerRepository;
import com.mosaic.backend.insights.BusinessSnapshot.SourceLine;
import com.mosaic.backend.insights.BusinessSnapshot.StageLine;
import com.mosaic.backend.lead.Lead;
import com.mosaic.backend.lead.LeadRepository;
import com.mosaic.backend.payment.PaymentService;
import com.mosaic.backend.pipeline.PipelineStage;
import com.mosaic.backend.pipeline.PipelineStageRepository;
import com.mosaic.backend.task.Task;
import com.mosaic.backend.task.TaskRepository;
import com.mosaic.backend.task.TaskStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Counts everything the AI and the daily report need, for one company. Never returns personal details. */
@Slf4j
@Service
@RequiredArgsConstructor
public class SnapshotService {

    private final LeadRepository leadRepository;
    private final PipelineStageRepository stageRepository;
    private final CustomerRepository customerRepository;
    private final TaskRepository taskRepository;
    private final CompanyRepository companyRepository;
    private final PaymentService paymentService;

    /**
     * withPayments=true only from a normal request (the payment summary reads the company from the login).
     * The 8 AM job passes false.
     */
    public BusinessSnapshot build(Long companyId, boolean withPayments) {
        Instant now = Instant.now();
        LocalDate today = LocalDate.now();
        Instant d3 = now.minus(3, ChronoUnit.DAYS);
        Instant d7 = now.minus(7, ChronoUnit.DAYS);
        Instant d14 = now.minus(14, ChronoUnit.DAYS);

        Company company = companyRepository.findById(companyId).orElse(null);
        String name = company == null || company.getName() == null ? "This business" : company.getName();
        List<String> modules = company == null || company.getModules() == null
                ? List.of() : new ArrayList<>(company.getModules());

        // ----- leads
        List<Lead> leads = leadRepository.findByCompanyIdOrderByCreatedAtDesc(companyId);
        long new7 = leads.stream().filter(l -> l.getCreatedAt().isAfter(d7)).count();
        long newPrev = leads.stream()
                .filter(l -> l.getCreatedAt().isAfter(d14) && !l.getCreatedAt().isAfter(d7)).count();
        long stale3 = leads.stream().filter(l -> l.getUpdatedAt().isBefore(d3)).count();
        long stale7 = leads.stream().filter(l -> l.getUpdatedAt().isBefore(d7)).count();

        List<StageLine> stages = new ArrayList<>();
        for (PipelineStage s : stageRepository.findByCompanyIdOrderBySortOrderAsc(companyId)) {
            long inStage = leads.stream().filter(l -> s.getId().equals(l.getStageId())).count();
            long staleInStage = leads.stream()
                    .filter(l -> s.getId().equals(l.getStageId()) && l.getUpdatedAt().isBefore(d7)).count();
            stages.add(new StageLine(clean(s.getName(), 40), inStage, staleInStage));
        }

        Map<String, Long> perSource = new LinkedHashMap<>();
        for (Lead l : leads) {
            String src = l.getSource() == null || l.getSource().isBlank() ? "Unknown" : clean(l.getSource(), 40);
            perSource.merge(src, 1L, Long::sum);
        }
        List<SourceLine> sources = new ArrayList<>();
        long other = 0;
        List<Map.Entry<String, Long>> sorted = new ArrayList<>(perSource.entrySet());
        sorted.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
        for (int i = 0; i < sorted.size(); i++) {
            if (i < 8) {
                sources.add(new SourceLine(sorted.get(i).getKey(), sorted.get(i).getValue()));
            } else {
                other += sorted.get(i).getValue();
            }
        }
        if (other > 0) {
            sources.add(new SourceLine("Other sources", other));
        }

        // ----- customers
        List<Customer> customers = customerRepository.findByCompanyIdOrderByCreatedAtDesc(companyId);
        long customersNew7 = customers.stream().filter(c -> c.getCreatedAt().isAfter(d7)).count();

        // ----- tasks (open ones only)
        List<Task> open = taskRepository.findByCompanyIdOrderByDueDateAscCreatedAtDesc(companyId).stream()
                .filter(t -> t.getStatus() == TaskStatus.OPEN).toList();
        long overdue = open.stream().filter(t -> t.getDueDate() != null && t.getDueDate().isBefore(today)).count();
        long dueToday = open.stream().filter(t -> t.getDueDate() != null && t.getDueDate().isEqual(today)).count();
        long next7 = open.stream().filter(t -> t.getDueDate() != null
                && t.getDueDate().isAfter(today) && !t.getDueDate().isAfter(today.plusDays(7))).count();
        long unassigned = open.stream().filter(t -> t.getAssignedUserId() == null).count();

        // ----- payments: numbers only
        Map<String, Object> payments = null;
        if (withPayments && modules.contains("PAYMENTS")) {
            try {
                payments = PlainData.numbersOnly(paymentService.summary());
            } catch (RuntimeException e) {
                log.warn("Could not read payment summary for the AI: {}", e.getMessage());
            }
        }

        return new BusinessSnapshot(clean(name, 60), today.toString(), modules,
                leads.size(), new7, newPrev, stale3, stale7, stages, sources,
                customers.size(), customersNew7,
                open.size(), overdue, dueToday, next7, unassigned, payments);
    }

    private static String clean(String s, int max) {
        if (s == null) {
            return "";
        }
        String t = s.replaceAll("\\p{Cntrl}", " ").replaceAll("\\s+", " ").trim();
        return t.length() > max ? t.substring(0, max) : t;
    }
}