package com.billing.dto.report;

import java.math.BigDecimal;

public final class FarmerSalesReportRowDto {
    private final String farmerId;
    private final String farmerName;
    private final BigDecimal total;
    private final BigDecimal commission;
    private final BigDecimal debit;
    private final BigDecimal netAmount;
    private final BigDecimal totalNetAmt;
    private final BigDecimal finalTotal;

    public FarmerSalesReportRowDto(String farmerId, String farmerName,
                                   BigDecimal total, BigDecimal commission, BigDecimal debit,
                                   BigDecimal netAmount, BigDecimal totalNetAmt, BigDecimal finalTotal) {
        this.farmerId = farmerId;
        this.farmerName = farmerName;
        this.total = total;
        this.commission = commission;
        this.debit = debit;
        this.netAmount = netAmount;
        this.totalNetAmt = totalNetAmt;
        this.finalTotal = finalTotal;
    }

    public String getFarmerId() {
        return farmerId;
    }

    public String getFarmerName() {
        return farmerName;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public BigDecimal getCommission() {
        return commission;
    }

    public BigDecimal getDebit() {
        return debit;
    }

    public BigDecimal getNetAmount() {
        return netAmount;
    }

    public BigDecimal getTotalNetAmt() {
        return totalNetAmt;
    }

    public BigDecimal getFinalTotal() {
        return finalTotal;
    }
}
