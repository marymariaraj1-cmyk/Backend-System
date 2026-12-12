package com.billing.dao;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface CurrentDayProfitDao {

    List<Map<String, Object>> findSummary(Long groupId, LocalDate from, LocalDate to);

    List<Map<String, Object>> findSalesDetails(Long groupId, String farmerId, LocalDate from, LocalDate to);
}
