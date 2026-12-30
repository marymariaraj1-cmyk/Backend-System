package com.billing.dao.impl;

import com.billing.dao.BuyerTransactionDao;
import com.billing.entity.BuyerTransaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Component
public class BuyerTransactionDaoImpl implements BuyerTransactionDao {

    private static final Logger logger = LoggerFactory.getLogger(BuyerTransactionDaoImpl.class);

    private final DataSource dataSource;

    public BuyerTransactionDaoImpl(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    private static final String SELECT_COLUMNS =
            "BUYER_TRANSACTION_ID, CLIENT_ID, CLIENT_USERNAME, GROUP_ID, BUYER_ID, BUYER_NAME, TRANSACTION_DATE, CASH_PAID_AMT, DIS_AMT, PAYMENT_MODE, LEDGER_ACTIVE ";

    private static final String INSERT_SQL =
            "INSERT INTO BLOOMBUDDY_BUYER_TRANSACTION (CLIENT_ID, CLIENT_USERNAME, GROUP_ID, BUYER_ID, BUYER_NAME, TRANSACTION_DATE, CASH_PAID_AMT, DIS_AMT, PAYMENT_MODE, LEDGER_ACTIVE) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String SELECT_BY_BUYER_DATE_SQL =
            "SELECT " + SELECT_COLUMNS
                    + "FROM BLOOMBUDDY_BUYER_TRANSACTION "
                    + "WHERE GROUP_ID = ? AND BUYER_ID = ? AND TRANSACTION_DATE BETWEEN ? AND ? "
                    + "ORDER BY TRANSACTION_DATE DESC, BUYER_TRANSACTION_ID DESC";

    private static final String SELECT_BY_ID_SQL =
            "SELECT " + SELECT_COLUMNS
                    + "FROM BLOOMBUDDY_BUYER_TRANSACTION "
                    + "WHERE GROUP_ID = ? AND BUYER_TRANSACTION_ID = ?";

    private static final String UPDATE_AMOUNTS_SQL =
            "UPDATE BLOOMBUDDY_BUYER_TRANSACTION SET CASH_PAID_AMT = ?, DIS_AMT = ?, PAYMENT_MODE = ? "
                    + "WHERE BUYER_TRANSACTION_ID = ? AND GROUP_ID = ?";

    private static final String DELETE_BY_ID_SQL =
            "DELETE FROM BLOOMBUDDY_BUYER_TRANSACTION "
                    + "WHERE BUYER_TRANSACTION_ID = ? AND GROUP_ID = ?";

    private static final String DEACTIVATE_LEDGER_ACTIVE_SQL =
            "UPDATE BLOOMBUDDY_BUYER_TRANSACTION SET LEDGER_ACTIVE = 'N' "
                    + "WHERE GROUP_ID = ? AND BUYER_ID = ? AND TRANSACTION_DATE <= ? "
                    + "AND LEDGER_ACTIVE = 'Y'";

    @Override
    public BuyerTransaction insert(BuyerTransaction txn, Connection conn) {
        logger.info("insert: buyerId={}, clientId={}, groupId={}, cashPaidAmt={}, disAmt={}", txn.getBuyerId(), txn.getClientId(), txn.getGroupId(), txn.getCashPaidAmt(), txn.getDisAmt());
        try (PreparedStatement ps = conn.prepareStatement(INSERT_SQL, new String[]{"BUYER_TRANSACTION_ID"})) {
            ps.setLong(1, txn.getClientId());
            ps.setString(2, txn.getClientUsername());
            ps.setLong(3, txn.getGroupId());
            ps.setString(4, txn.getBuyerId());
            ps.setString(5, txn.getBuyerName());
            ps.setDate(6, Date.valueOf(txn.getTransactionDate()));
            ps.setBigDecimal(7, txn.getCashPaidAmt());
            ps.setBigDecimal(8, txn.getDisAmt());
            ps.setString(9, txn.getPaymentMode() != null ? txn.getPaymentMode() : "C");
            ps.setString(10, (txn.getLedgerActive() != null && !txn.getLedgerActive().trim().isEmpty()) ? txn.getLedgerActive().trim() : "Y");
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    txn.setBuyerTransactionId(keys.getLong(1));
                }
            }
            logger.info("insert: buyer transaction inserted, id={}", txn.getBuyerTransactionId());
        } catch (SQLException e) {
            logger.error("insert: SQL exception while inserting buyer transaction", e);
            throw new RuntimeException("Failed to insert buyer transaction", e);
        }
        return txn;
    }

    @Override
    public List<BuyerTransaction> findByBuyerAndDateRange(Long clientId, String buyerId, LocalDate fromDate, LocalDate toDate) {
        logger.info("findByBuyerAndDateRange: clientId={}, buyerId={}, from={}, to={}", clientId, buyerId, fromDate, toDate);
        List<BuyerTransaction> result = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_BY_BUYER_DATE_SQL)) {
            ps.setLong(1, clientId);
            ps.setString(2, buyerId);
            ps.setDate(3, Date.valueOf(fromDate));
            ps.setDate(4, Date.valueOf(toDate));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            logger.error("findByBuyerAndDateRange: SQL exception", e);
            throw new RuntimeException("Failed to fetch buyer transactions", e);
        }
        logger.info("findByBuyerAndDateRange: count={}", result.size());
        return result;
    }

    @Override
    public BuyerTransaction findById(Long clientId, Long buyerTransactionId, Connection conn) {
        logger.info("findById: clientId={}, buyerTransactionId={}", clientId, buyerTransactionId);
        try (PreparedStatement ps = conn.prepareStatement(SELECT_BY_ID_SQL)) {
            ps.setLong(1, clientId);
            ps.setLong(2, buyerTransactionId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            logger.error("findById: SQL exception while fetching buyer transaction", e);
            throw new RuntimeException("Failed to fetch buyer transaction", e);
        }
    }

    @Override
    public int updateAmounts(Long clientId, Long buyerTransactionId, BigDecimal cashPaidAmt,
                             BigDecimal disAmt, String paymentMode, Connection conn) {
        logger.info("updateAmounts: clientId={}, buyerTransactionId={}, cashPaidAmt={}, disAmt={}",
                clientId, buyerTransactionId, cashPaidAmt, disAmt);
        try (PreparedStatement ps = conn.prepareStatement(UPDATE_AMOUNTS_SQL)) {
            ps.setBigDecimal(1, cashPaidAmt);
            ps.setBigDecimal(2, disAmt);
            ps.setString(3, paymentMode != null ? paymentMode : "C");
            ps.setLong(4, buyerTransactionId);
            ps.setLong(5, clientId);
            int updated = ps.executeUpdate();
            logger.info("updateAmounts: updated rows={}", updated);
            return updated;
        } catch (SQLException e) {
            logger.error("updateAmounts: SQL exception while updating buyer transaction", e);
            throw new RuntimeException("Failed to update buyer transaction", e);
        }
    }

    @Override
    public int deleteById(Long clientId, Long buyerTransactionId, Connection conn) {
        logger.info("deleteById: clientId={}, buyerTransactionId={}", clientId, buyerTransactionId);
        try (PreparedStatement ps = conn.prepareStatement(DELETE_BY_ID_SQL)) {
            ps.setLong(1, buyerTransactionId);
            ps.setLong(2, clientId);
            int deleted = ps.executeUpdate();
            logger.info("deleteById: deleted rows={}", deleted);
            return deleted;
        } catch (SQLException e) {
            logger.error("deleteById: SQL exception while deleting buyer transaction", e);
            throw new RuntimeException("Failed to delete buyer transaction", e);
        }
    }

    @Override
    public int deactivateLedgerActive(Long groupId, String buyerId, LocalDate upToDate, Connection conn) {
        logger.info("deactivateLedgerActive: groupId={}, buyerId={}, upToDate={}", groupId, buyerId, upToDate);
        try (PreparedStatement ps = conn.prepareStatement(DEACTIVATE_LEDGER_ACTIVE_SQL)) {
            ps.setLong(1, groupId);
            ps.setString(2, buyerId);
            ps.setDate(3, Date.valueOf(upToDate));
            int updated = ps.executeUpdate();
            logger.info("deactivateLedgerActive: deactivated rows={}", updated);
            return updated;
        } catch (SQLException e) {
            logger.error("deactivateLedgerActive: SQL exception", e);
            throw new RuntimeException("Failed to deactivate buyer transaction ledger active flag", e);
        }
    }

    private BuyerTransaction mapRow(ResultSet rs) throws SQLException {
        BuyerTransaction txn = new BuyerTransaction();
        txn.setBuyerTransactionId(rs.getLong("BUYER_TRANSACTION_ID"));
        txn.setClientId(rs.getLong("CLIENT_ID"));
        txn.setClientUsername(rs.getString("CLIENT_USERNAME"));
        long gid = rs.getLong("GROUP_ID");
        txn.setGroupId(rs.wasNull() ? null : gid);
        txn.setBuyerId(rs.getString("BUYER_ID"));
        txn.setBuyerName(rs.getString("BUYER_NAME"));
        txn.setTransactionDate(rs.getDate("TRANSACTION_DATE").toLocalDate());
        txn.setCashPaidAmt(rs.getBigDecimal("CASH_PAID_AMT"));
        txn.setDisAmt(rs.getBigDecimal("DIS_AMT"));
        try { txn.setPaymentMode(rs.getString("PAYMENT_MODE")); } catch (SQLException ignored) { txn.setPaymentMode("C"); }
        if (txn.getPaymentMode() == null) txn.setPaymentMode("C");
        try { txn.setLedgerActive(rs.getString("LEDGER_ACTIVE")); } catch (SQLException ignored) { txn.setLedgerActive(null); }
        return txn;
    }
}
