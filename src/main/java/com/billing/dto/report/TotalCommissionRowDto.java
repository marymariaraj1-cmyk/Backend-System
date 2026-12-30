package com.billing.dto.report;

import java.math.BigDecimal;

public final class TotalCommissionRowDto {
    private final String farmerId;
    private final String farmerName;
    private final BigDecimal totalSalesAmt;
    private final BigDecimal totalNetAmt;
    private final BigDecimal debitAmt;
    private final BigDecimal finalAmt;
    private final BigDecimal commissionAmt;

    public TotalCommissionRowDto(String farmerId, String farmerName,
                                 BigDecimal totalSalesAmt, BigDecimal totalNetAmt,
                                 BigDecimal debitAmt, BigDecimal finalAmt,
                                 BigDecimal commissionAmt) {
        this.farmerId = farmerId;
        this.farmerName = farmerName;
        this.totalSalesAmt = totalSalesAmt;
        this.totalNetAmt = totalNetAmt;
        this.debitAmt = debitAmt;
        this.finalAmt = finalAmt;
        this.commissionAmt = commissionAmt;
    }

    public String getFarmerId() {
        return farmerId;
    }

    public String getFarmerName() {
        return farmerName;
    }

    public BigDecimal getTotalSalesAmt() {
        return totalSalesAmt;
    }

    public BigDecimal getTotalNetAmt() {
        return totalNetAmt;
    }

    public BigDecimal getDebitAmt() {
        return debitAmt;
    }

    public BigDecimal getFinalAmt() {
        return finalAmt;
    }

    public BigDecimal getCommissionAmt() {
        return commissionAmt;
    }
}
