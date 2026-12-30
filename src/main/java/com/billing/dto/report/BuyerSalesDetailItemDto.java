package com.billing.dto.report;

import java.math.BigDecimal;

/** Slim detail row shown in the Buyer Purchase Report eye popup and its print. */
public final class BuyerSalesDetailItemDto {
    private final String salesDate;
    private final String flowerType;
    private final String farmerName;
    private final BigDecimal totalWeight;
    private final BigDecimal perKgRate;
    private final BigDecimal price;

    public BuyerSalesDetailItemDto(String salesDate, String flowerType, String farmerName,
                                   BigDecimal totalWeight, BigDecimal perKgRate, BigDecimal price) {
        this.salesDate = salesDate;
        this.flowerType = flowerType;
        this.farmerName = farmerName;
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

    public String getFarmerName() {
        return farmerName;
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
