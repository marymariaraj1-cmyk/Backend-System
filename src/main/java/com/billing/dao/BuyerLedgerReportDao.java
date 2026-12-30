package com.billing.dao;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface BuyerLedgerReportDao {

    List<Map<String, Object>> findByDateRange(Long groupId, String buyerId,
                                              LocalDate fromDate, LocalDate toDate);

    List<Map<String, Object>> findAll(Long groupId, String buyerId);

    List<Map<String, Object>> findBuyerList(Long groupId);

    BigDecimal findConfiguredOpeningBalance(Long groupId, String buyerId);

    LocalDate findConfiguredOpeningBalanceDate(Long groupId, String buyerId);

    /** Returns {openingBalance, openingBalanceDate} in one query (both may be null). */
    Map<String, Object> findConfiguredOpeningBalanceRow(Long groupId, String buyerId);
}
