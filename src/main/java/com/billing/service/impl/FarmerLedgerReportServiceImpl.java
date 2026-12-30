package com.billing.service.impl;

import com.billing.dao.FarmerLedgerReportDao;
import com.billing.service.FarmerLedgerReportService;
import com.billing.util.RoundOffUtil;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class FarmerLedgerReportServiceImpl implements FarmerLedgerReportService {

    private final FarmerLedgerReportDao farmerLedgerReportDao;

    public FarmerLedgerReportServiceImpl(FarmerLedgerReportDao farmerLedgerReportDao) {
        this.farmerLedgerReportDao = farmerLedgerReportDao;
    }

    @Override
    public List<Map<String, Object>> getFarmerLedgerReport(Long groupId, String farmerId,
                                                           LocalDate fromDate, LocalDate toDate) {
        return farmerLedgerReportDao.findByDateRange(groupId, farmerId, fromDate, toDate);
    }

    @Override
    public List<Map<String, Object>> getFarmerList(Long groupId) {
        return farmerLedgerReportDao.findFarmerList(groupId);
    }

    @Override
    public Map<String, Object> getFarmerLedgerDetail(Long groupId, String farmerId,
                                                     LocalDate fromDate, LocalDate toDate) {
        List<Map<String, Object>> rows = farmerLedgerReportDao.findAll(groupId, farmerId);
        return buildDetail(rows, groupId, farmerId, true, fromDate, toDate);
    }

    @Override
    public Map<String, Object> getFarmerLedgerDetailAll(Long groupId, String farmerId) {
        List<Map<String, Object>> rows = farmerLedgerReportDao.findAll(groupId, farmerId);
        return buildDetail(rows, groupId, farmerId, false, null, null);
    }

    @Override
    public Map<String, Object> getFarmerLedgerReportDetail(Long groupId, String farmerId,
                                                           LocalDate fromDate, LocalDate toDate) {
        List<Map<String, Object>> rows = farmerLedgerReportDao.findAll(groupId, farmerId);
        return buildDetail(rows, groupId, farmerId, false, fromDate, toDate);
    }

    private Map<String, Object> buildDetail(List<Map<String, Object>> rows, Long groupId, String farmerId,
                                            boolean activeOnly, LocalDate fromDate, LocalDate toDate) {
        List<Map<String, Object>> result = new ArrayList<>();
        Map<String, Object> obRow = farmerLedgerReportDao.findConfiguredOpeningBalanceRow(groupId, farmerId);
        BigDecimal obValue = obRow == null ? null : (BigDecimal) obRow.get("openingBalance");
        LocalDate obDate = obRow == null ? null : (LocalDate) obRow.get("openingBalanceDate");
        BigDecimal running = BigDecimal.ZERO;
        BigDecimal activeRunning = BigDecimal.ZERO;
        boolean haveActive = false;
        // Opening of the first row of the displayed set, and the closing carried
        // into the set when it has no rows (empty period).
        BigDecimal setOpening = null;
        BigDecimal earlierClosing = null;
        boolean haveEarlier = false;
        for (Map<String, Object> row : rows) {
            LocalDate date = LocalDate.parse((String) row.get("salesDate"));
            boolean active = row.get("ledgerActive") == null
                    || "Y".equalsIgnoreCase(((String) row.get("ledgerActive")).trim());
            BigDecimal opening;
            BigDecimal storedOpening = row.get("openingBalanceStored") instanceof BigDecimal
                    ? (BigDecimal) row.get("openingBalanceStored") : null;
            if (active) {
                opening = haveActive ? activeRunning : BigDecimal.ZERO;
                if (obValue != null && obDate != null && obDate.equals(date)) {
                    opening = opening.add(obValue);
                }
            } else {
                opening = storedOpening != null ? storedOpening : running;
            }
            BigDecimal credit = toDecimal(row.get("creditAmt"));
            BigDecimal debit = toDecimal(row.get("debitAmt"));
            BigDecimal closing = RoundOffUtil.round(opening.add(credit).subtract(debit));
            boolean inRange = (fromDate == null || !date.isBefore(fromDate))
                    && (toDate == null || !date.isAfter(toDate));
            if (inRange && (!activeOnly || active)) {
                if (setOpening == null) {
                    setOpening = opening;
                }
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("salesDate", row.get("salesDate"));
                out.put("openingBalance", RoundOffUtil.round(opening));
                out.put("sales", RoundOffUtil.round(credit));
                out.put("creditAmount", RoundOffUtil.round(debit));
                out.put("closingBalance", closing);
                out.put("ledgerActive", row.get("ledgerActive"));
                out.put("salesIds", row.get("salesIds"));
                result.add(out);
            } else if (fromDate != null && date.isBefore(fromDate)) {
                // Carried balance for an empty period: closing of the latest
                // earlier row, using the same walk as every other closing.
                earlierClosing = closing;
                haveEarlier = true;
            }
            running = closing;
            if (active) {
                activeRunning = closing;
                haveActive = true;
            }
        }
        BigDecimal openingForSet;
        if (setOpening != null) {
            openingForSet = setOpening;
        } else if (haveEarlier) {
            openingForSet = earlierClosing;
        } else if (obValue != null) {
            // No ledger rows at all: the configured opening balance is the balance.
            openingForSet = obValue;
        } else {
            openingForSet = BigDecimal.ZERO;
        }
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("rows", result);
        response.put("openingBalance", RoundOffUtil.round(openingForSet));
        return response;
    }

    private BigDecimal toDecimal(Object value) {
        return value instanceof BigDecimal ? (BigDecimal) value : BigDecimal.ZERO;
    }
}
