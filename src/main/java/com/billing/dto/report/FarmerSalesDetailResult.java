package com.billing.dto.report;

import java.math.BigDecimal;
import java.util.List;

/** Popup payload: only the items and summary figures the popup/print displays. */
public final class FarmerSalesDetailResult {
    private final List<FarmerSalesDetailItemDto> items;
    private final BigDecimal total;
    private final BigDecimal commission;
    private final BigDecimal netAmount;
    private final BigDecimal debit;
    private final BigDecimal finalTotal;
    private final String debitBreakdown;
    private final List<BigDecimal> debitDetails;

    public FarmerSalesDetailResult(List<FarmerSalesDetailItemDto> items,
                                   BigDecimal total, BigDecimal commission, BigDecimal netAmount,
                                   BigDecimal debit, BigDecimal finalTotal,
                                   String debitBreakdown, List<BigDecimal> debitDetails) {
        this.items = items;
        this.total = total;
        this.commission = commission;
        this.netAmount = netAmount;
        this.debit = debit;
        this.finalTotal = finalTotal;
        this.debitBreakdown = debitBreakdown;
        this.debitDetails = debitDetails;
    }

    public List<FarmerSalesDetailItemDto> getItems() {
        return items;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public BigDecimal getCommission() {
        return commission;
    }

    public BigDecimal getNetAmount() {
        return netAmount;
    }

    public BigDecimal getDebit() {
        return debit;
    }

    public BigDecimal getFinalTotal() {
        return finalTotal;
    }

    public String getDebitBreakdown() {
        return debitBreakdown;
    }

    public List<BigDecimal> getDebitDetails() {
        return debitDetails;
    }
}
