package com.billing.service.impl;

import com.billing.dao.BuyerLedgerReportDao;
import com.billing.service.BuyerLedgerReportService;
import com.billing.util.RoundOffUtil;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class BuyerLedgerReportServiceImpl implements BuyerLedgerReportService {

    private final BuyerLedgerReportDao buyerLedgerReportDao;

    public BuyerLedgerReportServiceImpl(BuyerLedgerReportDao buyerLedgerReportDao) {
        this.buyerLedgerReportDao = buyerLedgerReportDao;
    }

    @Override
    public List<Map<String, Object>> getBuyerLedgerReport(Long groupId, String buyerId,
                                                          LocalDate fromDate, LocalDate toDate) {
        return buyerLedgerReportDao.findByDateRange(groupId, buyerId, fromDate, toDate);
    }

    @Override
    public List<Map<String, Object>> getBuyerList(Long groupId) {
        return buyerLedgerReportDao.findBuyerList(groupId);
    }

    @Override
    public Map<String, Object> getBuyerLedgerDetail(Long groupId, String buyerId,
                                                    LocalDate fromDate, LocalDate toDate) {
        List<Map<String, Object>> rows = buyerLedgerReportDao.findAll(groupId, buyerId);
        return buildDetail(rows, groupId, buyerId, true, fromDate, toDate);
    }

    @Override
    public Map<String, Object> getBuyerLedgerDetailAll(Long groupId, String buyerId) {
        List<Map<String, Object>> rows = buyerLedgerReportDao.findAll(groupId, buyerId);
        return buildDetail(rows, groupId, buyerId, false, null, null);
    }

    @Override
    public Map<String, Object> getBuyerLedgerReportDetail(Long groupId, String buyerId,
                                                          LocalDate fromDate, LocalDate toDate) {
        List<Map<String, Object>> rows = buyerLedgerReportDao.findAll(groupId, buyerId);
        return buildDetail(rows, groupId, buyerId, false, fromDate, toDate);
    }

    private Map<String, Object> buildDetail(List<Map<String, Object>> rows, Long groupId, String buyerId,
                                            boolean activeOnly, LocalDate fromDate, LocalDate toDate) {
        List<Map<String, Object>> result = new ArrayList<>();
        Map<String, Object> obRow = buyerLedgerReportDao.findConfiguredOpeningBalanceRow(groupId, buyerId);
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
            BigDecimal debit = toDecimal(row.get("debitAmt"));
            BigDecimal credit = toDecimal(row.get("creditAmt"));
            BigDecimal discount = toDecimal(row.get("disAmt"));
            BigDecimal closing = RoundOffUtil.round(opening.add(debit).subtract(credit));
            boolean inRange = (fromDate == null || !date.isBefore(fromDate))
                    && (toDate == null || !date.isAfter(toDate));
            if (inRange && (!activeOnly || active)) {
                if (setOpening == null) {
                    setOpening = opening;
                }
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("salesDate", row.get("salesDate"));
                out.put("openingBalance", RoundOffUtil.round(opening));
                out.put("purchase", RoundOffUtil.round(debit));
                out.put("cash", RoundOffUtil.round(credit));
                out.put("discount", RoundOffUtil.round(discount));
                out.put("closingBalance", closing);
                out.put("ledgerActive", row.get("ledgerActive"));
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
