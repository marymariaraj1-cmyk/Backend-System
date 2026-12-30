package com.billing.service.impl;

import com.billing.dao.FarmerLedgerDao;
import com.billing.dao.FarmerSalesReportDao;
import com.billing.dao.FarmerTransactionDao;
import com.billing.dao.SalesTotalSummaryDao;
import com.billing.service.FarmerCommissionConfigService;
import com.billing.service.FarmerSalesReportService;
import com.billing.util.RoundOffUtil;
import com.billing.util.SalesUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class FarmerSalesReportServiceImpl implements FarmerSalesReportService {

    private static final Logger logger = LoggerFactory.getLogger(FarmerSalesReportServiceImpl.class);

    private final FarmerSalesReportDao farmerSalesReportDao;
    private final FarmerLedgerDao farmerLedgerDao;
    private final SalesTotalSummaryDao salesTotalSummaryDao;
    private final FarmerTransactionDao farmerTransactionDao;
    private final FarmerCommissionConfigService commissionConfigService;

    public FarmerSalesReportServiceImpl(FarmerSalesReportDao farmerSalesReportDao,
                                        FarmerLedgerDao farmerLedgerDao,
                                        SalesTotalSummaryDao salesTotalSummaryDao,
                                        FarmerTransactionDao farmerTransactionDao,
                                        FarmerCommissionConfigService commissionConfigService) {
        this.farmerSalesReportDao = farmerSalesReportDao;
        this.farmerLedgerDao = farmerLedgerDao;
        this.salesTotalSummaryDao = salesTotalSummaryDao;
        this.farmerTransactionDao = farmerTransactionDao;
        this.commissionConfigService = commissionConfigService;
    }

    @Override
    public Map<String, Object> getFarmerSalesByDate(Long groupId, String farmerId, LocalDate date, String ledgerActive, BigDecimal creditAmt) {
        logger.info("getFarmerSalesByDate: groupId={}, farmerId={}, date={}, ledgerActive={}, creditAmt={}", groupId, farmerId, date, ledgerActive, creditAmt);
        String salesIdsStr = farmerLedgerDao.findSalesIds(groupId, farmerId, date, ledgerActive);
        boolean hasAdjustment = containsAdjustmentMarker(salesIdsStr);
        List<Map<String, Object>> rows;
        if (salesIdsStr == null || salesIdsStr.trim().isEmpty()) {
            rows = Collections.emptyList();
        } else {
            List<Long> ids = parseSalesIds(salesIdsStr);
            rows = ids.isEmpty() ? Collections.emptyList() : farmerSalesReportDao.findSalesByIds(groupId, ids);
        }

        // Option 1 (ledger-specific popup): same-date closed+reopened ledgers share one
        // BLOOMBUDDY_SALES_TOTALSUMMARY row (date-level). For a specific ledger view,
        // compute totals from the filtered sales rows and take debit from the ledgerActive
        // scoped BLOOMBUDDY_FARMER_TRANSACTION rows so values do not mix across ledgers.
        // Reports still use TOTALSUMMARY.
        boolean ledgerSpecific = ledgerActive != null && !ledgerActive.trim().isEmpty();
        Map<String, Object> stored = ledgerSpecific ? null : salesTotalSummaryDao.findRow(groupId, farmerId, date);

        BigDecimal total;
        BigDecimal commission;
        BigDecimal netAmount;
        BigDecimal debit;
        BigDecimal finalTotal;
        List<BigDecimal> debAmts = null;

        if (stored != null && stored.get("totalNetAmt") != null) {
            total = RoundOffUtil.round((BigDecimal) stored.get("totalSalesAmt"));
            commission = RoundOffUtil.round((BigDecimal) stored.get("commissionAmt"));
            netAmount = RoundOffUtil.round((BigDecimal) stored.get("totalNetAmt"));
            debit = RoundOffUtil.round((BigDecimal) stored.get("debitAmt"));
            finalTotal = RoundOffUtil.round((BigDecimal) stored.get("finalAmt"));
        } else {
            // Ledger-specific popup / legacy fallback: compute from filtered rows.
            total = BigDecimal.ZERO;
            for (Map<String, Object> row : rows) {
                Object priceObj = row.get("price");
                if (priceObj instanceof BigDecimal) {
                    total = total.add((BigDecimal) priceObj);
                }
            }
            total = RoundOffUtil.round(total);

            BigDecimal rate = commissionConfigService.getCommissionPercent(groupId).movePointLeft(2);
            commission = RoundOffUtil.round(total.multiply(rate));
            netAmount = RoundOffUtil.round(total.subtract(commission));

            // For ledger-specific popup, debit comes only from BLOOMBUDDY_FARMER_TRANSACTION.DEB_AMT
            // (sales-entry / transaction debit). EXCESS_DEBIT_AMT is exit/account-check debit and is
            // intentionally excluded; FARMER_LEDGER.DEBIT_AMT is not used here.
            debAmts = ledgerSpecific
                    ? farmerTransactionDao.findDebAmts(groupId, farmerId, date, ledgerActive)
                    : farmerTransactionDao.findDebAmts(groupId, farmerId, date);
            if (ledgerSpecific) {
                debit = BigDecimal.ZERO;
                if (debAmts != null) {
                    for (BigDecimal d : debAmts) {
                        debit = debit.add(d != null ? d : BigDecimal.ZERO);
                    }
                }
                debit = RoundOffUtil.round(debit);
                finalTotal = RoundOffUtil.round(netAmount.subtract(debit));
            } else {
                BigDecimal legacyFinal = creditAmt != null ? RoundOffUtil.round(creditAmt) : BigDecimal.ZERO;
                finalTotal = legacyFinal;
                debit = BigDecimal.ZERO;
            }
        }

        BigDecimal adjustmentAmt = BigDecimal.ZERO;
        if (hasAdjustment) {
            BigDecimal latestCashPaid = farmerTransactionDao.findLatestCashPaid(groupId, farmerId, date);
            if (latestCashPaid != null) {
                adjustmentAmt = RoundOffUtil.round(latestCashPaid);
            }
        }

        // Fetch debit breakdown from BLOOMBUDDY_FARMER_TRANSACTION for display purpose.
        // For ledger-specific popup, scope by ledgerActive (NULL included for migration safety).
        if (debAmts == null) {
            debAmts = ledgerSpecific
                    ? farmerTransactionDao.findDebAmts(groupId, farmerId, date, ledgerActive)
                    : farmerTransactionDao.findDebAmts(groupId, farmerId, date);
        }
        String debitBreakdown = "";
        if (debAmts != null && !debAmts.isEmpty()) {
            debitBreakdown = debAmts.stream()
                    .map(this::stripTrailingZeros)
                    .collect(java.util.stream.Collectors.joining(" + "));
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total", total);
        summary.put("commission", commission);
        summary.put("netAmount", netAmount);
        summary.put("debit", debit);
        summary.put("finalTotal", finalTotal);
        summary.put("adjustmentAmt", adjustmentAmt);
        summary.put("debitBreakdown", debitBreakdown);
        summary.put("debitDetails", debAmts);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("data", rows);
        data.put("summary", summary);
        return data;
    }

    private boolean containsAdjustmentMarker(String salesIdsStr) {
        if (salesIdsStr == null || salesIdsStr.trim().isEmpty()) {
            return false;
        }
        for (String part : salesIdsStr.split(",")) {
            if ("0".equals(part.trim())) {
                return true;
            }
        }
        return false;
    }

    private String stripTrailingZeros(BigDecimal value) {
        if (value == null) return "0";
        return value.stripTrailingZeros().toPlainString();
    }

    private List<Long> parseSalesIds(String salesIdsStr) {
        if (salesIdsStr == null || salesIdsStr.trim().isEmpty()) {
            return Collections.emptyList();
        }
        String[] parts = salesIdsStr.split(",");
        List<Long> ids = new ArrayList<>();
        for (String part : parts) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty() && !"0".equals(trimmed)) {
                try {
                    ids.add(Long.parseLong(trimmed));
                } catch (NumberFormatException e) {
                    logger.warn("parseSalesIds: skipping invalid ID '{}'", trimmed);
                }
            }
        }
        return ids;
    }

    @Override
    public Map<String, Object> getFarmerSummaryByDate(Long groupId, String farmerId, LocalDate date) {
        logger.info("getFarmerSummaryByDate: groupId={}, farmerId={}, date={}", groupId, farmerId, date);
        Map<String, Object> summary = salesTotalSummaryDao.findRow(groupId, farmerId, date);
        if (summary == null) {
            return null;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("farmerId", summary.get("farmerId"));
        out.put("farmerName", summary.get("farmerName"));
        out.put("salesDate", summary.get("salesDate"));
        out.put("total", RoundOffUtil.round((BigDecimal) summary.get("totalSalesAmt")));
        out.put("commission", RoundOffUtil.round((BigDecimal) summary.get("commissionAmt")));
        out.put("netAmount", RoundOffUtil.round((BigDecimal) summary.get("totalNetAmt")));
        out.put("debit", RoundOffUtil.round((BigDecimal) summary.get("debitAmt")));
        out.put("finalTotal", RoundOffUtil.round((BigDecimal) summary.get("finalAmt")));
        return out;
    }

    @Override
    public List<Map<String, Object>> getFarmerSalesReport(Long groupId, LocalDate fromDate, LocalDate toDate) {
        logger.info("getFarmerSalesReport: groupId={}, fromDate={}, toDate={}", groupId, fromDate, toDate);

        List<Map<String, Object>> summaryRows = salesTotalSummaryDao.findSummaryByDateRange(groupId, fromDate, toDate);
        List<Map<String, Object>> rawRows = farmerSalesReportDao.findSalesByDateRange(groupId, fromDate, toDate);

        Map<String, List<Map<String, Object>>> itemsByFarmer = new LinkedHashMap<>();
        for (Map<String, Object> row : rawRows) {
            String farmerId = (String) row.get("farmerId");
            itemsByFarmer.computeIfAbsent(farmerId, k -> new ArrayList<>()).add(row);
        }

        Map<String, Map<String, Object>> byFarmer = new LinkedHashMap<>();
        for (Map<String, Object> summary : summaryRows) {
            String farmerId = (String) summary.get("farmerId");
            Map<String, Object> farmerRow = byFarmer.computeIfAbsent(farmerId, k -> {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("farmerId", farmerId);
                map.put("farmerName", summary.get("farmerName"));
                map.put("total", BigDecimal.ZERO);
                map.put("commission", BigDecimal.ZERO);
                map.put("debit", BigDecimal.ZERO);
                map.put("netAmount", BigDecimal.ZERO);
                map.put("totalNetAmt", BigDecimal.ZERO);
                map.put("finalTotal", BigDecimal.ZERO);
                map.put("items", itemsByFarmer.getOrDefault(farmerId, new ArrayList<>()));
                return map;
            });
            farmerRow.put("total", ((BigDecimal) farmerRow.get("total"))
                    .add((BigDecimal) summary.get("totalSalesAmt")));
            farmerRow.put("commission", ((BigDecimal) farmerRow.get("commission"))
                    .add((BigDecimal) summary.get("commissionAmt")));
            farmerRow.put("debit", ((BigDecimal) farmerRow.get("debit"))
                    .add((BigDecimal) summary.get("debitAmt")));
            farmerRow.put("netAmount", ((BigDecimal) farmerRow.get("netAmount"))
                    .add((BigDecimal) summary.get("totalNetAmt")));
            farmerRow.put("totalNetAmt", ((BigDecimal) farmerRow.get("totalNetAmt"))
                    .add((BigDecimal) summary.get("finalAmt")));
            farmerRow.put("finalTotal", ((BigDecimal) farmerRow.get("finalTotal"))
                    .add((BigDecimal) summary.get("finalAmt")));
        }

        List<Map<String, Object>> report = new ArrayList<>();
        for (Map<String, Object> farmerRow : byFarmer.values()) {
            farmerRow.put("total", RoundOffUtil.round((BigDecimal) farmerRow.get("total")));
            farmerRow.put("commission", RoundOffUtil.round((BigDecimal) farmerRow.get("commission")));
            farmerRow.put("debit", RoundOffUtil.round((BigDecimal) farmerRow.get("debit")));
            farmerRow.put("netAmount", RoundOffUtil.round((BigDecimal) farmerRow.get("netAmount")));
            farmerRow.put("totalNetAmt", RoundOffUtil.round((BigDecimal) farmerRow.get("totalNetAmt")));
            farmerRow.put("finalTotal", RoundOffUtil.round((BigDecimal) farmerRow.get("finalTotal")));
            // Add debit breakdown for display (from BLOOMBUDDY_FARMER_TRANSACTION)
            try {
                String fid = (String) farmerRow.get("farmerId");
                List<BigDecimal> debAmts = farmerTransactionDao.findByFarmerAndDateRange(groupId, fid, fromDate, toDate).stream()
                        .map(txn -> RoundOffUtil.round(txn.getDebAmt()))
                        .filter(d -> d.compareTo(BigDecimal.ZERO) > 0)
                        .collect(java.util.stream.Collectors.toList());
                String breakdown = debAmts.stream().map(this::stripTrailingZeros).collect(java.util.stream.Collectors.joining(" + "));
                farmerRow.put("debitBreakdown", breakdown);
                farmerRow.put("debitDetails", debAmts);
            } catch (Exception e) {
                farmerRow.put("debitBreakdown", "");
                farmerRow.put("debitDetails", java.util.Collections.emptyList());
            }
            report.add(farmerRow);
        }

        logger.info("getFarmerSalesReport: farmers={}", report.size());
        return report;
    }

    @Override
    public List<Map<String, Object>> getTodayFarmerSales(Long groupId) {
        logger.info("getTodayFarmerSales: groupId={}", groupId);

        LocalDate today = SalesUtil.today();
        List<Map<String, Object>> summaryRows = salesTotalSummaryDao.findSummaryForDate(groupId, today);
        List<Map<String, Object>> rawRows = farmerSalesReportDao.findTodaySales(groupId);

        Map<String, List<Map<String, Object>>> itemsByFarmer = new LinkedHashMap<>();
        for (Map<String, Object> row : rawRows) {
            String farmerId = (String) row.get("farmerId");
            itemsByFarmer.computeIfAbsent(farmerId, k -> new ArrayList<>()).add(row);
        }

        Map<String, Map<String, Object>> byFarmer = new LinkedHashMap<>();
        for (Map<String, Object> summary : summaryRows) {
            String farmerId = (String) summary.get("farmerId");
            Map<String, Object> farmerRow = byFarmer.computeIfAbsent(farmerId, k -> {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("farmerId", farmerId);
                map.put("farmerName", summary.get("farmerName"));
                map.put("total", BigDecimal.ZERO);
                map.put("commission", BigDecimal.ZERO);
                map.put("debit", BigDecimal.ZERO);
                map.put("netAmount", BigDecimal.ZERO);
                map.put("totalNetAmt", BigDecimal.ZERO);
                map.put("finalTotal", BigDecimal.ZERO);
                map.put("items", itemsByFarmer.getOrDefault(farmerId, new ArrayList<>()));
                return map;
            });
            farmerRow.put("total", ((BigDecimal) farmerRow.get("total"))
                    .add((BigDecimal) summary.get("totalSalesAmt")));
            farmerRow.put("commission", ((BigDecimal) farmerRow.get("commission"))
                    .add((BigDecimal) summary.get("commissionAmt")));
            farmerRow.put("debit", ((BigDecimal) farmerRow.get("debit"))
                    .add((BigDecimal) summary.get("debitAmt")));
            farmerRow.put("netAmount", ((BigDecimal) farmerRow.get("netAmount"))
                    .add((BigDecimal) summary.get("totalNetAmt")));
            farmerRow.put("totalNetAmt", ((BigDecimal) farmerRow.get("totalNetAmt"))
                    .add((BigDecimal) summary.get("finalAmt")));
            farmerRow.put("finalTotal", ((BigDecimal) farmerRow.get("finalTotal"))
                    .add((BigDecimal) summary.get("finalAmt")));
        }

        List<Map<String, Object>> report = new ArrayList<>();
        for (Map<String, Object> farmerRow : byFarmer.values()) {
            farmerRow.put("total", RoundOffUtil.round((BigDecimal) farmerRow.get("total")));
            farmerRow.put("commission", RoundOffUtil.round((BigDecimal) farmerRow.get("commission")));
            farmerRow.put("debit", RoundOffUtil.round((BigDecimal) farmerRow.get("debit")));
            farmerRow.put("netAmount", RoundOffUtil.round((BigDecimal) farmerRow.get("netAmount")));
            farmerRow.put("totalNetAmt", RoundOffUtil.round((BigDecimal) farmerRow.get("totalNetAmt")));
            farmerRow.put("finalTotal", RoundOffUtil.round((BigDecimal) farmerRow.get("finalTotal")));
            try {
                String fid = (String) farmerRow.get("farmerId");
                LocalDate todayDate = SalesUtil.today();
                List<BigDecimal> debAmtsToday = farmerTransactionDao.findByFarmerAndDateRange(groupId, fid, todayDate, todayDate).stream()
                        .map(txn -> RoundOffUtil.round(txn.getDebAmt()))
                        .filter(d -> d.compareTo(BigDecimal.ZERO) > 0)
                        .collect(java.util.stream.Collectors.toList());
                String breakdownToday = debAmtsToday.stream().map(this::stripTrailingZeros).collect(java.util.stream.Collectors.joining(" + "));
                farmerRow.put("debitBreakdown", breakdownToday);
                farmerRow.put("debitDetails", debAmtsToday);
            } catch (Exception e) {
                farmerRow.put("debitBreakdown", "");
                farmerRow.put("debitDetails", java.util.Collections.emptyList());
            }
            report.add(farmerRow);
        }

        logger.info("getTodayFarmerSales: farmers={}", report.size());
        return report;
    }
}
