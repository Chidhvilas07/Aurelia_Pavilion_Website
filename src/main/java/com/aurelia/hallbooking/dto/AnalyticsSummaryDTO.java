package com.aurelia.hallbooking.dto;

import java.math.BigDecimal;

public class AnalyticsSummaryDTO {
    private long totalBookings;
    private long confirmedCount;
    private long pendingCount;
    private long cancelledCount;
    private BigDecimal confirmedRevenue;
    private BigDecimal pendingReceivables;
    private BigDecimal collectedAdvances;
    private int averageCapacity;
    private long upcomingWithin30Days;

    public long getTotalBookings() { return totalBookings; }
    public void setTotalBookings(long totalBookings) { this.totalBookings = totalBookings; }

    public long getConfirmedCount() { return confirmedCount; }
    public void setConfirmedCount(long confirmedCount) { this.confirmedCount = confirmedCount; }

    public long getPendingCount() { return pendingCount; }
    public void setPendingCount(long pendingCount) { this.pendingCount = pendingCount; }

    public long getCancelledCount() { return cancelledCount; }
    public void setCancelledCount(long cancelledCount) { this.cancelledCount = cancelledCount; }

    public BigDecimal getConfirmedRevenue() { return confirmedRevenue; }
    public void setConfirmedRevenue(BigDecimal confirmedRevenue) { this.confirmedRevenue = confirmedRevenue; }

    public BigDecimal getPendingReceivables() { return pendingReceivables; }
    public void setPendingReceivables(BigDecimal pendingReceivables) { this.pendingReceivables = pendingReceivables; }

    public BigDecimal getCollectedAdvances() { return collectedAdvances; }
    public void setCollectedAdvances(BigDecimal collectedAdvances) { this.collectedAdvances = collectedAdvances; }

    public int getAverageCapacity() { return averageCapacity; }
    public void setAverageCapacity(int averageCapacity) { this.averageCapacity = averageCapacity; }

    public long getUpcomingWithin30Days() { return upcomingWithin30Days; }
    public void setUpcomingWithin30Days(long upcomingWithin30Days) { this.upcomingWithin30Days = upcomingWithin30Days; }
}
