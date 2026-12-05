package com.mosaic.backend.dashboard;

import com.mosaic.backend.payment.PaymentSummary;

import java.util.List;

public record DashboardResponse(LeadStats leads, long totalCustomers, TaskStats tasks, PaymentSummary payments) {

    public record LeadStats(long total, long newThisWeek, long notTouchedIn3Days, List<StageCount> byStage) {}

    public record StageCount(Long stageId, String stageName, long count) {}

    public record TaskStats(long open, long overdue, long dueToday) {}
}