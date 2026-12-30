package com.billing.dao;

import com.billing.entity.SalesTotalSummary;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface SalesTotalSummaryDao {

    void upsert(SalesTotalSummary summary, Connection conn);

    List<Map<String, Object>> findSummaryByDateRange(Long groupId, LocalDate fromDate, LocalDate toDate);

    List<Map<String, Object>> findSummaryForDate(Long groupId, LocalDate salesDate);

    Map<String, Object> findRow(Long groupId, String farmerId, LocalDate salesDate);

    Map<String, Object> findLatestBefore(Long groupId, String farmerId, LocalDate date);

    void adjustDebit(Long groupId, String farmerId, LocalDate salesDate, java.math.BigDecimal debitAmount, Connection conn);

    void deleteRow(Long groupId, String farmerId, LocalDate salesDate, Connection conn);
}
