package com.billing.dao;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface DashboardDao {

    Map<String, Object> findTodayKpi(Long groupId);

    Map<String, Object> findMasterCounts(Long groupId);

    List<Map<String, Object>> findSalesTrend(Long groupId, LocalDate fromDate, LocalDate toDate);

    List<Map<String, Object>> findTopFlowersByWeight(Long groupId, LocalDate fromDate, LocalDate toDate);

    List<Map<String, Object>> findTopFarmersBySales(Long groupId, LocalDate fromDate, LocalDate toDate);

    List<Map<String, Object>> findTopOutstandingFarmers(Long groupId);

    List<Map<String, Object>> findTopOutstandingBuyers(Long groupId);

    Map<String, Object> findDirectPayments(Long groupId, LocalDate fromDate, LocalDate toDate);
}
