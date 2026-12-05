package com.billing.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface FarmerLedgerReportService {

    List<Map<String, Object>> getFarmerLedgerReport(Long groupId, String farmerId,
                                                    LocalDate fromDate, LocalDate toDate);

    List<Map<String, Object>> getFarmerList(Long groupId);

    List<Map<String, Object>> getFarmerLedgerDetail(Long groupId, String farmerId,
                                                    LocalDate fromDate, LocalDate toDate);

    List<Map<String, Object>> getFarmerLedgerDetailAll(Long groupId, String farmerId);

    List<Map<String, Object>> getFarmerLedgerReportDetail(Long groupId, String farmerId,
                                                          LocalDate fromDate, LocalDate toDate);
}
