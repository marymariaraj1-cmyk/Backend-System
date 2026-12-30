package com.billing.dao;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface BuyerSalesReportDao {

    List<Map<String, Object>> findSalesByBuyerAndDate(Long groupId, String buyerId, LocalDate date);

    List<Map<String, Object>> findBuyerSummaryByDateRange(Long groupId, LocalDate fromDate, LocalDate toDate);

    List<Map<String, Object>> findDiscountByDateRange(Long groupId, LocalDate fromDate, LocalDate toDate);

    List<Map<String, Object>> findSalesDetailByDateRange(Long groupId, LocalDate fromDate, LocalDate toDate);

    List<Map<String, Object>> findSalesByIds(Long groupId, List<Long> salesIds);
}
