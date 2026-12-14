package com.mosaic.backend.dashboard;

import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.customer.CustomerRepository;
import com.mosaic.backend.dashboard.DashboardResponse.LeadStats;
import com.mosaic.backend.dashboard.DashboardResponse.StageCount;
import com.mosaic.backend.dashboard.DashboardResponse.TaskStats;
import com.mosaic.backend.lead.Lead;
import com.mosaic.backend.lead.LeadRepository;
import com.mosaic.backend.payment.PaymentService;
import com.mosaic.backend.pipeline.PipelineStageRepository;
import com.mosaic.backend.task.Task;
import com.mosaic.backend.task.TaskRepository;
import com.mosaic.backend.task.TaskStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.mosaic.backend.company.CompanyRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final LeadRepository leadRepository;
    private final PipelineStageRepository stageRepository;
    private final CustomerRepository customerRepository;
    private final TaskRepository taskRepository;
    private final PaymentService paymentService;
    private final CompanyRepository companyRepository;

    public DashboardResponse get(Long currentUserId, boolean salesperson) {
        Long companyId = TenantContext.get();
        Instant now = Instant.now();

        // Leads
        List<Lead> leads = leadRepository.findByCompanyIdOrderByCreatedAtDesc(companyId);
        Map<Long, Long> perStage = leads.stream()
                .collect(Collectors.groupingBy(Lead::getStageId, Collectors.counting()));
        List<StageCount> byStage = stageRepository.findByCompanyIdOrderBySortOrderAsc(companyId).stream()
                .map(s -> new StageCount(s.getId(), s.getName(), perStage.getOrDefault(s.getId(), 0L)))
                .toList();
        long newThisWeek = leads.stream()
                .filter(l -> l.getCreatedAt().isAfter(now.minus(7, ChronoUnit.DAYS))).count();
        long notTouched = leads.stream()
                .filter(l -> l.getUpdatedAt().isBefore(now.minus(3, ChronoUnit.DAYS))).count();

        // Tasks: a salesperson only counts their own
        LocalDate today = LocalDate.now();
        List<Task> openTasks = taskRepository.findByCompanyIdOrderByDueDateAscCreatedAtDesc(companyId).stream()
                .filter(t -> t.getStatus() == TaskStatus.OPEN)
                .filter(t -> !salesperson || currentUserId.equals(t.getAssignedUserId()))
                .toList();
        long overdue = openTasks.stream()
                .filter(t -> t.getDueDate() != null && t.getDueDate().isBefore(today)).count();
        long dueToday = openTasks.stream()
                .filter(t -> t.getDueDate() != null && t.getDueDate().isEqual(today)).count();
        boolean paymentsOn = companyRepository.findById(companyId)
                .map(c -> c.getModules().contains("PAYMENTS")).orElse(false);

        return new DashboardResponse(
                new LeadStats(leads.size(), newThisWeek, notTouched, byStage),
                customerRepository.countByCompanyId(companyId),
                new TaskStats(openTasks.size(), overdue, dueToday),
                (salesperson || !paymentsOn) ? null : paymentService.summary());
    }
}