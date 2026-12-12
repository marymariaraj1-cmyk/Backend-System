package com.billing.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface BuyerLedgerReportService {

    List<Map<String, Object>> getBuyerLedgerReport(Long groupId, String buyerId,
                                                   LocalDate fromDate, LocalDate toDate);

    List<Map<String, Object>> getBuyerList(Long groupId);

    Map<String, Object> getBuyerLedgerDetail(Long groupId, String buyerId,
                                             LocalDate fromDate, LocalDate toDate);

    Map<String, Object> getBuyerLedgerDetailAll(Long groupId, String buyerId);

    Map<String, Object> getBuyerLedgerReportDetail(Long groupId, String buyerId,
                                                   LocalDate fromDate, LocalDate toDate);
}
