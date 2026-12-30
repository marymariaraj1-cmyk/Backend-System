package com.billing.util;

import com.billing.dao.BuyerLedgerDao;
import com.billing.dao.FarmerLedgerDao;
import com.billing.entity.BuyerLedger;
import com.billing.entity.FarmerLedger;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;

/**
 * Shared guard for all sales edit/delete services.
 * Sales that belong to a closed ledger (LEDGER_ACTIVE = 'N') are immutable.
 */
public final class ClosedLedgerSalesGuard {

    public static final String CLOSED_LEDGER_MESSAGE =
            "This sale belongs to a closed ledger and cannot be edited or deleted. / "
                    + "இந்த விற்பனை மூடப்பட்ட லெட்ஜருக்கு சொந்தமானது; இதை திருத்தவும் நீக்கவும் முடியாது.";

    private ClosedLedgerSalesGuard() {
    }

    public static void assertFarmerSalesEditable(FarmerLedgerDao farmerLedgerDao, Long groupId,
                                                  String farmerId, LocalDate date, Long salesId,
                                                  Connection conn) {
        List<FarmerLedger> rows = farmerLedgerDao.findAll(groupId, farmerId, conn);
        boolean hasActive = false;
        boolean hasClosed = false;
        for (FarmerLedger row : rows) {
            if (date == null || !date.equals(row.getSalesDate())) {
                continue;
            }
            if (isClosed(row.getLedgerActive())) {
                hasClosed = true;
                if (containsSalesId(row.getSalesIds(), salesId)) {
                    throw closedLedgerException();
                }
            } else {
                hasActive = true;
            }
        }
        if (hasClosed && !hasActive) {
            throw closedLedgerException();
        }
    }

    public static void assertBuyerSalesEditable(BuyerLedgerDao buyerLedgerDao, Long groupId,
                                                 String buyerId, LocalDate date, Long salesId,
                                                 Connection conn) {
        List<BuyerLedger> rows = buyerLedgerDao.findAll(groupId, buyerId, conn);
        boolean hasActive = false;
        boolean hasClosed = false;
        for (BuyerLedger row : rows) {
            if (date == null || !date.equals(row.getSalesDate())) {
                continue;
            }
            if (isClosed(row.getLedgerActive())) {
                hasClosed = true;
                if (containsSalesId(row.getSalesIds(), salesId)) {
                    throw closedLedgerException();
                }
            } else {
                hasActive = true;
            }
        }
        if (hasClosed && !hasActive) {
            throw closedLedgerException();
        }
    }

    public static void assertFarmerDateEditable(FarmerLedgerDao farmerLedgerDao, Long groupId,
                                                 String farmerId, LocalDate date, Connection conn) {
        List<FarmerLedger> rows = farmerLedgerDao.findAll(groupId, farmerId, conn);
        boolean hasActive = false;
        boolean hasClosed = false;
        for (FarmerLedger row : rows) {
            if (date == null || !date.equals(row.getSalesDate())) {
                continue;
            }
            if (isClosed(row.getLedgerActive())) {
                hasClosed = true;
            } else {
                hasActive = true;
            }
        }
        if (hasClosed && !hasActive) {
            throw closedLedgerException();
        }
    }

    public static void assertBuyerDateEditable(BuyerLedgerDao buyerLedgerDao, Long groupId,
                                                String buyerId, LocalDate date, Connection conn) {
        List<BuyerLedger> rows = buyerLedgerDao.findAll(groupId, buyerId, conn);
        boolean hasActive = false;
        boolean hasClosed = false;
        for (BuyerLedger row : rows) {
            if (date == null || !date.equals(row.getSalesDate())) {
                continue;
            }
            if (isClosed(row.getLedgerActive())) {
                hasClosed = true;
            } else {
                hasActive = true;
            }
        }
        if (hasClosed && !hasActive) {
            throw closedLedgerException();
        }
    }

    private static boolean isClosed(String ledgerActive) {
        return ledgerActive != null && "N".equalsIgnoreCase(ledgerActive.trim());
    }

    private static boolean containsSalesId(String salesIds, Long salesId) {
        if (salesIds == null || salesIds.trim().isEmpty() || salesId == null) {
            return false;
        }
        String target = String.valueOf(salesId);
        for (String part : salesIds.split(",")) {
            if (target.equals(part.trim())) {
                return true;
            }
        }
        return false;
    }

    private static IllegalArgumentException closedLedgerException() {
        return new IllegalArgumentException(CLOSED_LEDGER_MESSAGE);
    }
}
