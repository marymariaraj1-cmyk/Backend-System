package com.billing.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface SalesEditDao {

    List<Map<String, Object>> fetchSales(Long groupId, String farmerId, LocalDate salesDate);

    Map<String, Object> fetchSummary(Long groupId, String farmerId, LocalDate salesDate);

    Map<String, Object> findSalesRow(Long groupId, Long salesId);

    void updateSalesRow(Long salesId, Long groupId, String flowerType,
                        BigDecimal totalWeight, BigDecimal perKgRate, BigDecimal price,
                        String flowerId, Integer bagCount,
                        Connection conn);

    void adjustSummarySalesAmounts(Long groupId, String farmerId, LocalDate salesDate,
                                   BigDecimal totalDelta, BigDecimal commissionDelta,
                                   BigDecimal netDelta, BigDecimal finalDelta,
                                   Connection conn);

    void reconcileSummary(Long groupId, Long clientId, String clientUsername, String farmerId, String farmerName,
                          LocalDate salesDate, BigDecimal totalSalesAmt, BigDecimal commissionAmt,
                          BigDecimal totalNetAmt, BigDecimal debitAmt, BigDecimal finalAmt,
                          Connection conn);

    void updateSalesRowCustomerName(Long salesId, Long groupId, String customerName,
                                    String buyerId, Connection conn);

    void deleteSalesRow(Long salesId, Long groupId, Connection conn);
}
