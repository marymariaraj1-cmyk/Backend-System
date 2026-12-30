package com.billing.dto.report;

import java.math.BigDecimal;

/** Slim detail row shown in the Farmer Sales Report eye popup and its print. */
public final class FarmerSalesDetailItemDto {
    private final String salesDate;
    private final String flowerType;
    private final String custName;
    private final BigDecimal totalWeight;
    private final BigDecimal perKgRate;
    private final BigDecimal price;

    public FarmerSalesDetailItemDto(String salesDate, String flowerType, String custName,
                                    BigDecimal totalWeight, BigDecimal perKgRate, BigDecimal price) {
        this.salesDate = salesDate;
        this.flowerType = flowerType;
        this.custName = custName;
        this.totalWeight = totalWeight;
        this.perKgRate = perKgRate;
        this.price = price;
    }

    public String getSalesDate() {
        return salesDate;
    }

    public String getFlowerType() {
        return flowerType;
    }

    public String getCustName() {
        return custName;
    }

    public BigDecimal getTotalWeight() {
        return totalWeight;
    }

    public BigDecimal getPerKgRate() {
        return perKgRate;
    }

    public BigDecimal getPrice() {
        return price;
    }
}
