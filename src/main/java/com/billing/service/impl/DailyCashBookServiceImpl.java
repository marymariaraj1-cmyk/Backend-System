package com.billing.service.impl;

import com.billing.dao.DailyCashBookDao;
import com.billing.dto.DailyCashBookSaveRequest;
import com.billing.dto.ManualAmountEntry;
import com.billing.mail.CashBookSavedEvent;
import com.billing.mail.MailOutbox;
import com.billing.service.DailyCashBookService;
import com.billing.util.ManualValuesUtil;
import com.billing.util.RoundOffUtil;
import com.billing.util.SalesUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DailyCashBookServiceImpl implements DailyCashBookService {

    private static final Logger logger = LoggerFactory.getLogger(DailyCashBookServiceImpl.class);

    private final DataSource dataSource;
    private final DailyCashBookDao dailyCashBookDao;
    private final MailOutbox mailOutbox;

    public DailyCashBookServiceImpl(DataSource dataSource, DailyCashBookDao dailyCashBookDao,
                                    MailOutbox mailOutbox) {
        this.dataSource = dataSource;
        this.dailyCashBookDao = dailyCashBookDao;
        this.mailOutbox = mailOutbox;
    }

    @Override
    public Map<String, Object> computeBlocks(Long groupId, LocalDate bookDate) {
        logger.info("computeBlocks: groupId={}, bookDate={}", groupId, bookDate);
        BigDecimal buyerPurchaseTotal = dailyCashBookDao.sumBuyerPurchaseTotal(groupId, bookDate);
        List<Map<String, Object>> excessCashList =
                dailyCashBookDao.findFarmerExcessDebitCashList(groupId, bookDate);
        BigDecimal buyerReceivedTotal = dailyCashBookDao.sumBuyerReceivedTotal(groupId, bookDate);
        BigDecimal commissionTotal = dailyCashBookDao.sumCommissionTotal(groupId, bookDate);
        BigDecimal installmentTotal = dailyCashBookDao.sumInstallmentTotal(groupId, bookDate);
        List<Map<String, Object>> excessNonCashList =
                dailyCashBookDao.findFarmerExcessDebitNonCashList(groupId, bookDate);

        BigDecimal farmerExcessDebitCash = sumList(excessCashList);
        BigDecimal farmerExcessDebitNonCash = sumList(excessNonCashList);

        Map<String, Object> blocks = new LinkedHashMap<>();
        blocks.put("buyerPurchaseTotal", buyerPurchaseTotal);
        blocks.put("farmerExcessDebitCashList", excessCashList);
        blocks.put("farmerExcessDebitCash", farmerExcessDebitCash);
        blocks.put("buyerReceivedTotal", buyerReceivedTotal);
        blocks.put("commissionTotal", commissionTotal);
        blocks.put("installmentTotal", installmentTotal);
        blocks.put("farmerExcessDebitNonCashList", excessNonCashList);
        blocks.put("farmerExcessDebitNonCash", farmerExcessDebitNonCash);
        return blocks;
    }

    @Override
    public Map<String, Object> computeDetails(Long groupId, LocalDate bookDate) {
        logger.info("computeDetails: groupId={}, bookDate={}", groupId, bookDate);
        List<Map<String, Object>> buyerPurchaseList = dailyCashBookDao.findBuyerPurchaseBreakdown(groupId, bookDate);
        List<Map<String, Object>> buyerReceivedList = dailyCashBookDao.findBuyerReceivedBreakdown(groupId, bookDate);
        List<Map<String, Object>> commissionList = dailyCashBookDao.findCommissionBreakdown(groupId, bookDate);
        List<Map<String, Object>> installmentList = dailyCashBookDao.findInstallmentBreakdown(groupId, bookDate);

        BigDecimal buyerPurchaseTotal = BigDecimal.ZERO;
        for (Map<String, Object> row : buyerPurchaseList) {
            buyerPurchaseTotal = buyerPurchaseTotal.add((BigDecimal) row.get("amount"));
        }
        buyerPurchaseTotal = RoundOffUtil.round(buyerPurchaseTotal);

        BigDecimal buyerReceivedTotal = BigDecimal.ZERO;
        for (Map<String, Object> row : buyerReceivedList) {
            buyerReceivedTotal = buyerReceivedTotal.add((BigDecimal) row.get("amount"));
        }
        buyerReceivedTotal = RoundOffUtil.round(buyerReceivedTotal);

        BigDecimal commissionTotal = BigDecimal.ZERO;
        for (Map<String, Object> row : commissionList) {
            commissionTotal = commissionTotal.add((BigDecimal) row.get("amount"));
        }
        commissionTotal = RoundOffUtil.round(commissionTotal);

        BigDecimal installmentTotal = BigDecimal.ZERO;
        for (Map<String, Object> row : installmentList) {
            installmentTotal = installmentTotal.add((BigDecimal) row.get("amount"));
        }
        installmentTotal = RoundOffUtil.round(installmentTotal);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("buyerPurchaseList", buyerPurchaseList);
        details.put("buyerPurchaseTotal", buyerPurchaseTotal);
        details.put("buyerReceivedList", buyerReceivedList);
        details.put("buyerReceivedTotal", buyerReceivedTotal);
        details.put("commissionList", commissionList);
        details.put("commissionTotal", commissionTotal);
        details.put("installmentList", installmentList);
        details.put("installmentTotal", installmentTotal);
        return details;
    }

    @Override
    public Map<String, Object> loadBook(Long groupId, LocalDate bookDate) {
        logger.info("loadBook: groupId={}, bookDate={}", groupId, bookDate);
        Map<String, Object> header = dailyCashBookDao.findHeaderByGroupAndDate(groupId, bookDate);
        if (header == null) {
            return null;
        }
        Long headerId = (Long) header.get("dailyCashBookId");
        List<Map<String, Object>> details = dailyCashBookDao.findDetailsByHeaderId(headerId);
        List<Map<String, Object>> cashList = new ArrayList<>();
        List<Map<String, Object>> nonCashList = new ArrayList<>();
        for (Map<String, Object> detail : details) {
            if ("FARMER_EXCESS_DEBIT_CASH".equals(detail.get("entryType"))) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("farmerId", detail.get("farmerId"));
                row.put("farmerName", detail.get("entryLabel"));
                row.put("amount", detail.get("amount"));
                cashList.add(row);
            } else if ("FARMER_EXCESS_DEBIT_NONCASH".equals(detail.get("entryType"))) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("farmerId", detail.get("farmerId"));
                row.put("farmerName", detail.get("entryLabel"));
                row.put("amount", detail.get("amount"));
                nonCashList.add(row);
            }
        }
        header.put("farmerExcessDebitCashList", cashList);
        header.put("farmerExcessDebitNonCashList", nonCashList);
        header.put("manualDebitEntries", ManualValuesUtil.parse((String) header.get("manualDebitValues")));
        header.put("manualCreditEntries", ManualValuesUtil.parse((String) header.get("manualCreditValues")));
        return header;
    }

    @Override
    public Map<String, Object> saveBook(Long groupId, Long clientId, String clientUsername, DailyCashBookSaveRequest request) {
        if (request.getBookDate() == null || request.getBookDate().trim().isEmpty()) {
            throw new IllegalArgumentException("Book date is required");
        }
        LocalDate bookDate;
        try {
            bookDate = LocalDate.parse(request.getBookDate().trim());
        } catch (Exception e) {
            throw new IllegalArgumentException("Book date must be yyyy-MM-dd");
        }
        if (bookDate.isAfter(SalesUtil.today())) {
            throw new IllegalArgumentException("Future-dated cash books cannot be saved");
        }
        logger.info("saveBook: groupId={}, clientId={}, bookDate={}", groupId, clientId, bookDate);

        // Used only for the notification subject: true when a header for this date
        // already existed, i.e. this save updates the book instead of creating it.
        boolean updated = false;
        try {
            updated = dailyCashBookDao.findHeaderByGroupAndDate(groupId, bookDate) != null;
        } catch (Throwable t) {
            logger.warn("saveBook: could not determine if this is an update: {}", t.toString());
        }

        // Snapshot live system values at save time - never trust client-supplied block totals.
        Map<String, Object> blocks = computeBlocks(groupId, bookDate);
        BigDecimal buyerPurchaseTotal = (BigDecimal) blocks.get("buyerPurchaseTotal");
        BigDecimal farmerExcessDebitCash = (BigDecimal) blocks.get("farmerExcessDebitCash");
        BigDecimal buyerReceivedTotal = (BigDecimal) blocks.get("buyerReceivedTotal");
        BigDecimal commissionTotal = (BigDecimal) blocks.get("commissionTotal");
        BigDecimal installmentTotal = (BigDecimal) blocks.get("installmentTotal");
        BigDecimal farmerExcessDebitNonCash = (BigDecimal) blocks.get("farmerExcessDebitNonCash");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> cashList =
                (List<Map<String, Object>>) blocks.get("farmerExcessDebitCashList");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> nonCashList =
                (List<Map<String, Object>>) blocks.get("farmerExcessDebitNonCashList");

        List<ManualAmountEntry> manualDebitEntries =
                request.getManualDebitEntries() != null ? request.getManualDebitEntries() : List.of();
        List<ManualAmountEntry> manualCreditEntries =
                request.getManualCreditEntries() != null ? request.getManualCreditEntries() : List.of();
        checkDuplicateLabels(manualDebitEntries, "Debit");
        checkDuplicateLabels(manualCreditEntries, "Credit");

        String manualDebitValues = ManualValuesUtil.build(manualDebitEntries);
        String manualCreditValues = ManualValuesUtil.build(manualCreditEntries);
        BigDecimal manualDebitTotal = sumManualEntries(ManualValuesUtil.parse(manualDebitValues));
        BigDecimal manualCreditTotal = sumManualEntries(ManualValuesUtil.parse(manualCreditValues));

        BigDecimal totalDebit = RoundOffUtil.round(buyerPurchaseTotal.add(farmerExcessDebitCash).add(manualDebitTotal));
        BigDecimal totalCredit = RoundOffUtil.round(
                buyerReceivedTotal.add(commissionTotal).add(installmentTotal).add(manualCreditTotal));
        BigDecimal closing = RoundOffUtil.round(totalDebit.subtract(totalCredit));

        Map<String, Object> header = new LinkedHashMap<>();
        header.put("groupId", groupId);
        header.put("clientId", clientId);
        header.put("clientUsername", clientUsername);
        header.put("bookDate", bookDate);
        header.put("manualDebitValues", manualDebitValues);
        header.put("manualCreditValues", manualCreditValues);
        header.put("manualDebitTotal", manualDebitTotal);
        header.put("manualCreditTotal", manualCreditTotal);
        header.put("buyerPurchaseTotal", buyerPurchaseTotal);
        header.put("farmerExcessDebitCash", farmerExcessDebitCash);
        header.put("buyerReceivedTotal", buyerReceivedTotal);
        header.put("commissionTotal", commissionTotal);
        header.put("installmentTotal", installmentTotal);
        header.put("farmerExcessDebitNonCash", farmerExcessDebitNonCash);
        header.put("totalDebitSide", totalDebit);
        header.put("totalCreditSide", totalCredit);
        header.put("closingBalance", closing);
        header.put("remarks", request.getRemarks() != null ? request.getRemarks().trim() : null);

        Connection conn = null;
        try {
            conn = dataSource.getConnection();
            conn.setAutoCommit(false);
            Long headerId = dailyCashBookDao.upsertHeader(header, conn);
            dailyCashBookDao.deleteDetailsByHeaderId(headerId, conn);
            int order = 0;
            for (Map<String, Object> row : cashList) {
                dailyCashBookDao.insertDetail(headerId, groupId, clientId, clientUsername, bookDate,
                        "FARMER_EXCESS_DEBIT_CASH", String.valueOf(row.get("farmerName")),
                        row.get("farmerId") != null ? String.valueOf(row.get("farmerId")) : null,
                        (BigDecimal) row.get("amount"), order++, conn);
            }
            for (Map<String, Object> row : nonCashList) {
                dailyCashBookDao.insertDetail(headerId, groupId, clientId, clientUsername, bookDate,
                        "FARMER_EXCESS_DEBIT_NONCASH", String.valueOf(row.get("farmerName")),
                        row.get("farmerId") != null ? String.valueOf(row.get("farmerId")) : null,
                        (BigDecimal) row.get("amount"), order++, conn);
            }
            conn.commit();
            logger.info("saveBook: committed, headerId={}", headerId);
        } catch (Exception e) {
            logger.error("saveBook: failed, rolling back", e);
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (Exception rollbackEx) {
                    logger.error("saveBook: rollback failed", rollbackEx);
                }
            }
            if (e instanceof IllegalArgumentException) {
                throw (IllegalArgumentException) e;
            }
            throw new RuntimeException("Failed to save daily cash book", e);
        } finally {
            if (conn != null) {
                try {
                    conn.close();
                } catch (Exception closeEx) {
                    logger.error("saveBook: close failed", closeEx);
                }
            }
        }
        Map<String, Object> saved = loadBook(groupId, bookDate);
        publishCashBookSaved(groupId, clientId, bookDate, updated);
        return saved;
    }

    private void publishCashBookSaved(Long groupId, Long clientId, LocalDate bookDate, boolean updated) {
        try {
            mailOutbox.publishCashBookSaved(
                    new CashBookSavedEvent(groupId, clientId, bookDate, updated, LocalDateTime.now()));
        } catch (Throwable t) {
            logger.warn("saveBook: cash book mail event skipped: {}", t.toString());
        }
    }

    private BigDecimal sumList(List<Map<String, Object>> rows) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Map<String, Object> row : rows) {
            Object amount = row.get("amount");
            if (amount instanceof BigDecimal) {
                sum = sum.add((BigDecimal) amount);
            }
        }
        return RoundOffUtil.round(sum);
    }

    private BigDecimal sumManualEntries(List<ManualAmountEntry> entries) {
        BigDecimal sum = BigDecimal.ZERO;
        for (ManualAmountEntry entry : entries) {
            if (entry.getAmount() != null) {
                sum = sum.add(entry.getAmount());
            }
        }
        return sum.setScale(2);
    }

    private void checkDuplicateLabels(List<ManualAmountEntry> entries, String side) {
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (ManualAmountEntry entry : entries) {
            if (entry.getLabel() == null) {
                continue;
            }
            String key = entry.getLabel().trim().toLowerCase();
            if (!key.isEmpty() && !seen.add(key)) {
                throw new IllegalArgumentException("Duplicate " + side + " label: " + entry.getLabel().trim());
            }
        }
    }
}
