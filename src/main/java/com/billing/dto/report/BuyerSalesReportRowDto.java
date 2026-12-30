package com.billing.dto.report;

import java.math.BigDecimal;

public final class BuyerSalesReportRowDto {
    private final String buyerId;
    private final String buyerName;
    private final BigDecimal totalWeight;
    private final BigDecimal discount;
    private final BigDecimal totalAmount;

    public BuyerSalesReportRowDto(String buyerId, String buyerName, BigDecimal totalWeight,
                                  BigDecimal discount, BigDecimal totalAmount) {
        this.buyerId = buyerId;
        this.buyerName = buyerName;
        this.totalWeight = totalWeight;
        this.discount = discount;
        this.totalAmount = totalAmount;
    }

    public String getBuyerId() {
        return buyerId;
    }

    public String getBuyerName() {
        return buyerName;
    }

    public BigDecimal getTotalWeight() {
        return totalWeight;
    }

    public BigDecimal getDiscount() {
        return discount;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }
}
