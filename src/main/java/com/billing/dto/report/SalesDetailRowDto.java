package com.billing.dto.report;

import java.math.BigDecimal;

/** Slim row for the paged Total Commission Report detail popup. */
public final class SalesDetailRowDto {
    private final String salesDate;
    private final String farmerId;
    private final String farmerName;
    private final String custName;
    private final String flowerType;
    private final BigDecimal totalWeight;
    private final BigDecimal perKgRate;
    private final BigDecimal price;

    public SalesDetailRowDto(String salesDate, String farmerId, String farmerName, String custName,
                             String flowerType, BigDecimal totalWeight,
                             BigDecimal perKgRate, BigDecimal price) {
        this.salesDate = salesDate;
        this.farmerId = farmerId;
        this.farmerName = farmerName;
        this.custName = custName;
        this.flowerType = flowerType;
        this.totalWeight = totalWeight;
        this.perKgRate = perKgRate;
        this.price = price;
    }

    public String getSalesDate() {
        return salesDate;
    }

    public String getFarmerId() {
        return farmerId;
    }

    public String getFarmerName() {
        return farmerName;
    }

    public String getCustName() {
        return custName;
    }

    public String getFlowerType() {
        return flowerType;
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
