package com.mosaic.backend.export;

import com.mosaic.backend.company.CompanyRepository;
import com.mosaic.backend.customer.Customer;
import com.mosaic.backend.customer.CustomerRepository;
import com.mosaic.backend.lead.Lead;
import com.mosaic.backend.lead.LeadRepository;
import com.mosaic.backend.pipeline.PipelineStage;
import com.mosaic.backend.pipeline.PipelineStageRepository;
import com.mosaic.backend.task.Task;
import com.mosaic.backend.task.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Builds CSV files of one company's data. The company id always comes from the login (or the daily job). */
@Service
@RequiredArgsConstructor
public class ExportService {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final LeadRepository leadRepository;
    private final PipelineStageRepository stageRepository;
    private final CustomerRepository customerRepository;
    private final TaskRepository taskRepository;
    private final CompanyRepository companyRepository;

    public byte[] leadsCsv(Long companyId) {
        requireModule(companyId, "LEADS");
        Map<Long, String> stageName = new HashMap<>();
        for (PipelineStage s : stageRepository.findByCompanyIdOrderBySortOrderAsc(companyId)) {
            stageName.put(s.getId(), s.getName());
        }
        List<Lead> leads = leadRepository.findByCompanyIdOrderByCreatedAtDesc(companyId);
        Set<String> keys = new TreeSet<>();
        for (Lead l : leads) {
            Map<String, ?> cd = l.getCustomData();
            if (cd != null) {
                keys.addAll(cd.keySet());
            }
        }
        List<Object> header = new ArrayList<>(List.of("ID", "Name", "Phone", "Email", "Source", "Stage",
                "Created", "Last updated"));
        header.addAll(keys);
        CsvWriter w = new CsvWriter().row(header);
        for (Lead l : leads) {
            List<Object> row = new ArrayList<>(List.of(
                    l.getId(), nz(l.getFullName()), nz(l.getPhone()), nz(l.getEmail()), nz(l.getSource()),
                    nz(stageName.get(l.getStageId())), stamp(l.getCreatedAt()), stamp(l.getUpdatedAt())));
            addCustom(row, keys, l.getCustomData());
            w.row(row);
        }
        return w.bytes();
    }

    public byte[] customersCsv(Long companyId) {
        requireModule(companyId, "CUSTOMERS");
        List<Customer> customers = customerRepository.findByCompanyIdOrderByCreatedAtDesc(companyId);
        Set<String> keys = new TreeSet<>();
        for (Customer c : customers) {
            Map<String, ?> cd = c.getCustomData();
            if (cd != null) {
                keys.addAll(cd.keySet());
            }
        }
        List<Object> header = new ArrayList<>(List.of("ID", "Name", "Phone", "Email", "Source", "Created"));
        header.addAll(keys);
        CsvWriter w = new CsvWriter().row(header);
        for (Customer c : customers) {
            List<Object> row = new ArrayList<>(List.of(
                    c.getId(), nz(c.getFullName()), nz(c.getPhone()), nz(c.getEmail()), nz(c.getSource()),
                    stamp(c.getCreatedAt())));
            addCustom(row, keys, c.getCustomData());
            w.row(row);
        }
        return w.bytes();
    }

    public byte[] tasksCsv(Long companyId) {
        CsvWriter w = new CsvWriter().row(List.of("ID", "Title", "Description", "Due date", "Status",
                "Assigned user id", "Lead id", "Customer id", "Created", "Last updated"));
        for (Task t : taskRepository.findByCompanyIdOrderByDueDateAscCreatedAtDesc(companyId)) {
            w.row(java.util.Arrays.asList(t.getId(), nz(t.getTitle()), nz(t.getDescription()),
                    t.getDueDate(), t.getStatus(), t.getAssignedUserId(), t.getLeadId(), t.getCustomerId(),
                    stamp(t.getCreatedAt()), stamp(t.getUpdatedAt())));
        }
        return w.bytes();
    }

    private static void addCustom(List<Object> row, Set<String> keys, Map<String, ?> cd) {
        for (String k : keys) {
            row.add(cd == null ? "" : cd.get(k));
        }
    }

    private void requireModule(Long companyId, String module) {
        boolean on = companyRepository.findById(companyId)
                .map(c -> c.getModules() != null && c.getModules().contains(module))
                .orElse(false);
        if (!on) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This workspace does not use the " + module + " module.");
        }
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static String stamp(Instant i) {
        return i == null ? "" : STAMP.format(i.atZone(ZoneId.systemDefault()));
    }
}