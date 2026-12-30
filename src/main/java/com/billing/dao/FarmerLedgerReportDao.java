package com.billing.dao;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface FarmerLedgerReportDao {

    List<Map<String, Object>> findByDateRange(Long groupId, String farmerId,
                                              LocalDate fromDate, LocalDate toDate);

    List<Map<String, Object>> findAll(Long groupId, String farmerId);

    List<Map<String, Object>> findFarmerList(Long groupId);

    BigDecimal findConfiguredOpeningBalance(Long groupId, String farmerId);

    LocalDate findConfiguredOpeningBalanceDate(Long groupId, String farmerId);

    /** Returns {openingBalance, openingBalanceDate} in one query (both may be null). */
    Map<String, Object> findConfiguredOpeningBalanceRow(Long groupId, String farmerId);
}
