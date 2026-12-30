package com.billing.dao;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface FarmerSalesReportDao {

    List<Map<String, Object>> findSalesByFarmerAndDate(Long groupId, String farmerId, LocalDate date);

    List<Map<String, Object>> findSalesByDateRange(Long groupId, LocalDate fromDate, LocalDate toDate);

    List<Map<String, Object>> findTodaySales(Long groupId);

    List<Map<String, Object>> findSalesByIds(Long groupId, List<Long> salesIds);
}
