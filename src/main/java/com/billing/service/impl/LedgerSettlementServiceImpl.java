package com.billing.service.impl;

import com.billing.dao.BuyerLedgerDao;
import com.billing.dao.BuyerTransactionDao;
import com.billing.dao.FarmerLedgerDao;
import com.billing.dao.FarmerTransactionDao;
import com.billing.dao.OpeningBalanceConfigDao;
import com.billing.entity.BuyerLedger;
import com.billing.entity.FarmerLedger;
import com.billing.mail.LedgerClosedEvent;
import com.billing.mail.MailOutbox;
import com.billing.service.LedgerSettlementService;
import com.billing.util.RoundOffUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class LedgerSettlementServiceImpl implements LedgerSettlementService {

    private static final Logger logger = LoggerFactory.getLogger(LedgerSettlementServiceImpl.class);

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final FarmerLedgerDao farmerLedgerDao;
    private final FarmerTransactionDao farmerTransactionDao;
    private final BuyerLedgerDao buyerLedgerDao;
    private final BuyerTransactionDao buyerTransactionDao;
    private final OpeningBalanceConfigDao openingBalanceConfigDao;
    private final MailOutbox mailOutbox;

    public LedgerSettlementServiceImpl(FarmerLedgerDao farmerLedgerDao,
                                       FarmerTransactionDao farmerTransactionDao,
                                       BuyerLedgerDao buyerLedgerDao,
                                       BuyerTransactionDao buyerTransactionDao,
                                       OpeningBalanceConfigDao openingBalanceConfigDao,
                                       MailOutbox mailOutbox) {
        this.farmerLedgerDao = farmerLedgerDao;
        this.farmerTransactionDao = farmerTransactionDao;
        this.buyerLedgerDao = buyerLedgerDao;
        this.buyerTransactionDao = buyerTransactionDao;
        this.openingBalanceConfigDao = openingBalanceConfigDao;
        this.mailOutbox = mailOutbox;
    }

    @Override
    public void settleFarmerIfClosed(Long clientId, String farmerId, LocalDate writtenDate, Connection conn) {
        Long groupId = com.billing.config.GroupContext.requireGroupId();
        List<FarmerLedger> rows = farmerLedgerDao.findAll(groupId, farmerId, conn);
        if (rows.isEmpty()) {
            return;
        }
        BigDecimal obValue = openingBalanceConfigDao.findFarmerOpeningBalance(groupId, farmerId, conn);
        LocalDate obDate = openingBalanceConfigDao.findFarmerOpeningBalanceDate(groupId, farmerId, conn);
        SettleResult result = findLatestFarmerZeroDate(rows, writtenDate, obValue, obDate);
        if (result.zeroDate != null) {
            farmerLedgerDao.deactivateLedgerRows(groupId, farmerId, result.zeroDate, conn);
            farmerLedgerDao.mergeDeactivatedRows(groupId, farmerId, result.zeroDate, conn);
            // Keep farmer transaction LEDGER_ACTIVE in sync with the closed ledger rows so
            // same-date closed+reopened debit breakdowns do not mix old and new transactions.
            int deactivatedTxns = farmerTransactionDao.deactivateLedgerActive(groupId, farmerId, result.zeroDate, conn);
            logger.info("settleFarmerIfClosed: deactivated farmer transaction rows, farmerId={}, zeroDate={}, rows={}",
                    farmerId, result.zeroDate, deactivatedTxns);
            stampFarmerOpenings(groupId, farmerId, result, conn);
            openingBalanceConfigDao.clearFarmerOpeningBalance(groupId, farmerId, conn);
            publishFarmerClosed(groupId, farmerId, result.zeroDate, rows, result, false);
        }
    }

    @Override
    public void inactivateFarmerLedger(Long clientId, String farmerId, LocalDate writtenDate, Connection conn) {
        Long groupId = com.billing.config.GroupContext.requireGroupId();
        List<FarmerLedger> rows = farmerLedgerDao.findAll(groupId, farmerId, conn);
        if (rows.isEmpty()) {
            return;
        }
        BigDecimal obValue = openingBalanceConfigDao.findFarmerOpeningBalance(groupId, farmerId, conn);
        LocalDate obDate = openingBalanceConfigDao.findFarmerOpeningBalanceDate(groupId, farmerId, conn);
        SettleResult result = findLatestFarmerZeroDate(rows, writtenDate, obValue, obDate);
        LocalDate inactivationDate = writtenDate.minusDays(1);
        farmerLedgerDao.deactivateLedgerRows(groupId, farmerId, inactivationDate, conn);
        farmerLedgerDao.mergeDeactivatedRows(groupId, farmerId, inactivationDate, conn);
        stampFarmerOpenings(groupId, farmerId, result, conn);
        openingBalanceConfigDao.clearFarmerOpeningBalance(groupId, farmerId, conn);
        if (hasActiveHistoryBefore(rows, writtenDate)) {
            publishFarmerClosed(groupId, farmerId, writtenDate, rows, result, true);
        }
    }

    @Override
    public void settleBuyerIfClosed(Long clientId, String buyerId, LocalDate writtenDate, Connection conn) {
        Long groupId = com.billing.config.GroupContext.requireGroupId();
        List<BuyerLedger> rows = buyerLedgerDao.findAll(groupId, buyerId, conn);
        if (rows.isEmpty()) {
            return;
        }
        BigDecimal obValue = openingBalanceConfigDao.findBuyerOpeningBalance(groupId, buyerId, conn);
        LocalDate obDate = openingBalanceConfigDao.findBuyerOpeningBalanceDate(groupId, buyerId, conn);
        SettleResult result = findLatestBuyerZeroDate(rows, writtenDate, obValue, obDate);
        if (result.zeroDate != null) {
            buyerLedgerDao.deactivateLedgerRows(groupId, buyerId, result.zeroDate, conn);
            buyerLedgerDao.mergeDeactivatedRows(groupId, buyerId, result.zeroDate, conn);
            // Keep buyer transaction LEDGER_ACTIVE in sync with the closed ledger rows.
            int deactivatedTxns = buyerTransactionDao.deactivateLedgerActive(groupId, buyerId, result.zeroDate, conn);
            logger.info("settleBuyerIfClosed: deactivated buyer transaction rows, buyerId={}, zeroDate={}, rows={}",
                    buyerId, result.zeroDate, deactivatedTxns);
            stampBuyerOpenings(groupId, buyerId, result, conn);
            openingBalanceConfigDao.clearBuyerOpeningBalance(groupId, buyerId, conn);
            publishBuyerClosed(groupId, buyerId, result.zeroDate, rows, result);
        }
    }

    private void stampFarmerOpenings(Long groupId, String farmerId, SettleResult result, Connection conn) {
        for (Map.Entry<LocalDate, BigDecimal> entry : result.openings.entrySet()) {
            if (result.zeroDate == null || !entry.getKey().isAfter(result.zeroDate)) {
                farmerLedgerDao.updateOpeningBalance(groupId, farmerId, entry.getKey(), entry.getValue(), conn);
            }
        }
    }

    private void stampBuyerOpenings(Long groupId, String buyerId, SettleResult result, Connection conn) {
        for (Map.Entry<LocalDate, BigDecimal> entry : result.openings.entrySet()) {
            if (!entry.getKey().isAfter(result.zeroDate)) {
                buyerLedgerDao.updateOpeningBalance(groupId, buyerId, entry.getKey(), entry.getValue(), conn);
            }
        }
    }

    private SettleResult findLatestFarmerZeroDate(List<FarmerLedger> rows, LocalDate writtenDate,
                                                  BigDecimal obValue, LocalDate obDate) {
        BigDecimal running = ZERO;
        BigDecimal activeRunning = ZERO;
        boolean haveActive = false;
        LocalDate latestZero = null;
        Map<LocalDate, BigDecimal> openings = new LinkedHashMap<>();
        for (FarmerLedger row : rows) {
            LocalDate date = row.getSalesDate();
            boolean active = isActive(row.getLedgerActive());
            BigDecimal opening;
            if (active) {
                opening = haveActive ? activeRunning : ZERO;
                if (obValue != null && obDate != null && obDate.equals(date)) {
                    opening = opening.add(obValue);
                }
            } else {
                opening = running;
            }
            BigDecimal credit = row.getCreditAmt() == null ? ZERO : row.getCreditAmt();
            BigDecimal debit = row.getDebitAmt() == null ? ZERO : row.getDebitAmt();
            BigDecimal closing = RoundOffUtil.round(opening.add(credit).subtract(debit));
            if (active && closing.compareTo(ZERO) == 0) {
                latestZero = date;
            }
            openings.putIfAbsent(date, opening);
            running = closing;
            if (active) {
                activeRunning = closing;
                haveActive = true;
            }
        }
        return new SettleResult(latestZero, openings);
    }

    private SettleResult findLatestBuyerZeroDate(List<BuyerLedger> rows, LocalDate writtenDate,
                                                 BigDecimal obValue, LocalDate obDate) {
        BigDecimal running = ZERO;
        BigDecimal activeRunning = ZERO;
        boolean haveActive = false;
        LocalDate latestZero = null;
        Map<LocalDate, BigDecimal> openings = new LinkedHashMap<>();
        for (BuyerLedger row : rows) {
            LocalDate date = row.getSalesDate();
            boolean active = isActive(row.getLedgerActive());
            BigDecimal opening;
            if (active) {
                opening = haveActive ? activeRunning : ZERO;
                if (obValue != null && obDate != null && obDate.equals(date)) {
                    opening = opening.add(obValue);
                }
            } else {
                opening = running;
            }
            BigDecimal debit = row.getDebitAmt() == null ? ZERO : row.getDebitAmt();
            BigDecimal credit = row.getCreditAmt() == null ? ZERO : row.getCreditAmt();
            BigDecimal closing = RoundOffUtil.round(opening.add(debit).subtract(credit));
            if (active && closing.compareTo(ZERO) == 0) {
                latestZero = date;
            }
            openings.putIfAbsent(date, opening);
            running = closing;
            if (active) {
                activeRunning = closing;
                haveActive = true;
            }
        }
        return new SettleResult(latestZero, openings);
    }

    private boolean isActive(String ledgerActive) {
        return ledgerActive == null || "Y".equalsIgnoreCase(ledgerActive.trim());
    }

    // ------------------------------------------------------------------
    // Mail notification hooks (publish only; never throw)
    // ------------------------------------------------------------------

    private boolean hasActiveHistoryBefore(List<FarmerLedger> rows, LocalDate date) {
        for (FarmerLedger row : rows) {
            if (isActive(row.getLedgerActive()) && row.getSalesDate() != null
                    && row.getSalesDate().isBefore(date)) {
                return true;
            }
        }
        return false;
    }

    private void publishFarmerClosed(Long groupId, String farmerId, LocalDate closureDate,
                                     List<FarmerLedger> rows, SettleResult result, boolean accountCheck) {
        try {
            List<FarmerLedger> closureRows = new ArrayList<>();
            for (FarmerLedger row : rows) {
                if (isActive(row.getLedgerActive()) && row.getSalesDate() != null
                        && !row.getSalesDate().isAfter(closureDate)) {
                    closureRows.add(row);
                }
            }
            if (closureRows.isEmpty()) {
                return;
            }

            LocalDate periodStart = closureRows.get(0).getSalesDate();
            BigDecimal opening = result.openings.getOrDefault(periodStart, ZERO);
            BigDecimal debit = ZERO;
            BigDecimal credit = ZERO;
            String partyName = null;
            Long clientId = null;
            SalesIdCollector salesIds = new SalesIdCollector();
            for (FarmerLedger row : closureRows) {
                debit = debit.add(nvl(row.getDebitAmt()));
                credit = credit.add(nvl(row.getCreditAmt()));
                if (partyName == null) {
                    partyName = row.getFarmerName();
                }
                if (clientId == null) {
                    clientId = row.getClientId();
                }
                salesIds.add(row.getSalesIds());
            }
            if (clientId == null) {
                clientId = com.billing.config.GroupContext.getClientId();
            }
            String reason = accountCheck
                    ? LedgerClosedEvent.REASON_ACCOUNT_CHECK
                    : (credit.compareTo(debit) == 0
                            ? LedgerClosedEvent.REASON_FARMER_BALANCE_ZERO
                            : LedgerClosedEvent.REASON_BALANCE_ZERO);

            mailOutbox.publishLedgerClosed(LedgerClosedEvent.builder()
                    .groupId(groupId)
                    .clientId(clientId)
                    .ledgerType(LedgerClosedEvent.TYPE_FARMER)
                    .partyId(farmerId)
                    .partyName(partyName)
                    .periodStart(periodStart)
                    .periodEnd(closureDate)
                    .closureDate(closureDate)
                    .occurredAt(LocalDateTime.now())
                    .openingBalance(opening)
                    .totalDebit(debit)
                    .totalCredit(credit)
                    .discount(ZERO)
                    .finalBalance(ZERO)
                    .reasonCode(reason)
                    .salesIds(salesIds.getIds())
                    .salesIdCount(salesIds.getCount())
                    .build());
        } catch (Throwable t) {
            logger.warn("publishFarmerClosed: mail event skipped for farmerId={}: {}", farmerId, t.toString());
        }
    }

    private void publishBuyerClosed(Long groupId, String buyerId, LocalDate closureDate,
                                    List<BuyerLedger> rows, SettleResult result) {
        try {
            List<BuyerLedger> closureRows = new ArrayList<>();
            for (BuyerLedger row : rows) {
                if (isActive(row.getLedgerActive()) && row.getSalesDate() != null
                        && !row.getSalesDate().isAfter(closureDate)) {
                    closureRows.add(row);
                }
            }
            if (closureRows.isEmpty()) {
                return;
            }

            LocalDate periodStart = closureRows.get(0).getSalesDate();
            BigDecimal opening = result.openings.getOrDefault(periodStart, ZERO);
            BigDecimal debit = ZERO;
            BigDecimal credit = ZERO;
            BigDecimal discount = ZERO;
            String partyName = null;
            Long clientId = null;
            SalesIdCollector salesIds = new SalesIdCollector();
            for (BuyerLedger row : closureRows) {
                debit = debit.add(nvl(row.getDebitAmt()));
                credit = credit.add(nvl(row.getCreditAmt()));
                discount = discount.add(nvl(row.getDisAmt()));
                if (partyName == null) {
                    partyName = row.getBuyerName();
                }
                if (clientId == null) {
                    clientId = row.getClientId();
                }
                salesIds.add(row.getSalesIds());
            }
            if (clientId == null) {
                clientId = com.billing.config.GroupContext.getClientId();
            }
            String reason = debit.compareTo(credit) == 0
                    ? LedgerClosedEvent.REASON_BUYER_BALANCE_ZERO
                    : LedgerClosedEvent.REASON_BALANCE_ZERO;

            mailOutbox.publishLedgerClosed(LedgerClosedEvent.builder()
                    .groupId(groupId)
                    .clientId(clientId)
                    .ledgerType(LedgerClosedEvent.TYPE_BUYER)
                    .partyId(buyerId)
                    .partyName(partyName)
                    .periodStart(periodStart)
                    .periodEnd(closureDate)
                    .closureDate(closureDate)
                    .occurredAt(LocalDateTime.now())
                    .openingBalance(opening)
                    .totalDebit(debit)
                    .totalCredit(credit)
                    .discount(discount)
                    .finalBalance(ZERO)
                    .reasonCode(reason)
                    .salesIds(salesIds.getIds())
                    .salesIdCount(salesIds.getCount())
                    .build());
        } catch (Throwable t) {
            logger.warn("publishBuyerClosed: mail event skipped for buyerId={}: {}", buyerId, t.toString());
        }
    }

    private BigDecimal nvl(BigDecimal value) {
        return value == null ? ZERO : value;
    }

    private static class SalesIdCollector {
        private static final int MAX_IDS = 100;

        private final List<Long> ids = new ArrayList<>();
        private final Set<Long> seen = new HashSet<>();
        private int count;

        private void add(String raw) {
            if (raw == null) {
                return;
            }
            for (String part : raw.split(",")) {
                String value = part.trim();
                if (value.isEmpty() || "0".equals(value)) {
                    continue;
                }
                try {
                    long id = Long.parseLong(value);
                    count++;
                    if (ids.size() < MAX_IDS && seen.add(id)) {
                        ids.add(id);
                    }
                } catch (NumberFormatException ignored) {
                    // ignore malformed sales ids
                }
            }
        }

        private List<Long> getIds() {
            return ids;
        }

        private int getCount() {
            return count;
        }
    }


    private static class SettleResult {
        private final LocalDate zeroDate;
        private final Map<LocalDate, BigDecimal> openings;

        private SettleResult(LocalDate zeroDate, Map<LocalDate, BigDecimal> openings) {
            this.zeroDate = zeroDate;
            this.openings = openings;
        }
    }
}
