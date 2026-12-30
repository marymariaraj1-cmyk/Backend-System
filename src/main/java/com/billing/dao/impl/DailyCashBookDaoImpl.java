package com.billing.dao.impl;

import com.billing.dao.DailyCashBookDao;
import com.billing.util.RoundOffUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class DailyCashBookDaoImpl implements DailyCashBookDao {

    private static final Logger logger = LoggerFactory.getLogger(DailyCashBookDaoImpl.class);

    private static final String BUYER_PURCHASE_TOTAL_SQL =
            "SELECT COALESCE(SUM(PRICE), 0) AS TOTAL FROM BLOOMBUDDY_SALES " +
            "WHERE GROUP_ID = ? AND SALES_DATE = ? " +
            "AND BUYER_ID IS NOT NULL " +
            "AND CUST_NAME IS NOT NULL " +
            "AND LOWER(CUST_NAME) NOT LIKE '%cash%'";

    private static final String FARMER_EXCESS_DEBIT_LIST_SQL =
            "SELECT FARMER_ID, FARMER_NAME, COALESCE(SUM(EXCESS_DEBIT_AMT), 0) AS AMOUNT " +
            "FROM BLOOMBUDDY_FARMER_TRANSACTION " +
            "WHERE GROUP_ID = ? AND TRANSACTION_DATE = ? AND EXCESS_DEBIT_AMT > 0 AND %s " +
            "GROUP BY FARMER_ID, FARMER_NAME ORDER BY FARMER_NAME ASC";

    private static final String BUYER_RECEIVED_TOTAL_SQL =
            "SELECT COALESCE(SUM(CASH_PAID_AMT), 0) AS TOTAL FROM BLOOMBUDDY_BUYER_TRANSACTION " +
            "WHERE GROUP_ID = ? AND TRANSACTION_DATE = ? AND PAYMENT_MODE = 'C'";

    private static final String BUYER_RECEIVED_BREAKDOWN_SQL =
            "SELECT BUYER_NAME, COALESCE(SUM(CASH_PAID_AMT), 0) AS TOTAL " +
            "FROM BLOOMBUDDY_BUYER_TRANSACTION " +
            "WHERE GROUP_ID = ? AND TRANSACTION_DATE = ? AND PAYMENT_MODE = 'C' " +
            "GROUP BY BUYER_NAME ORDER BY BUYER_NAME ASC";

    private static final String COMMISSION_TOTAL_SQL =
            "SELECT COALESCE(SUM(COMMISSION_AMT), 0) AS TOTAL FROM BLOOMBUDDY_SALES_TOTALSUMMARY " +
            "WHERE GROUP_ID = ? AND SALES_DATE = ?";

    private static final String INSTALLMENT_TOTAL_SQL =
            "SELECT COALESCE(SUM(FINAL_AMT), 0) AS TOTAL FROM BLOOMBUDDY_SALES_TOTALSUMMARY " +
            "WHERE GROUP_ID = ? AND SALES_DATE = ?";

    private static final String BUYER_PURCHASE_BREAKDOWN_SQL =
            "SELECT CUST_NAME AS BUYER_NAME, COALESCE(SUM(PRICE), 0) AS TOTAL " +
            "FROM BLOOMBUDDY_SALES " +
            "WHERE GROUP_ID = ? AND SALES_DATE = ? " +
            "AND BUYER_ID IS NOT NULL AND CUST_NAME IS NOT NULL AND LOWER(CUST_NAME) NOT LIKE '%cash%' " +
            "GROUP BY CUST_NAME ORDER BY CUST_NAME ASC";

    private static final String COMMISSION_BREAKDOWN_SQL =
            "SELECT FARMER_NAME, COALESCE(SUM(COMMISSION_AMT), 0) AS TOTAL " +
            "FROM BLOOMBUDDY_SALES_TOTALSUMMARY " +
            "WHERE GROUP_ID = ? AND SALES_DATE = ? " +
            "GROUP BY FARMER_NAME ORDER BY FARMER_NAME ASC";

    private static final String INSTALLMENT_BREAKDOWN_SQL =
            "SELECT FARMER_NAME, COALESCE(SUM(FINAL_AMT), 0) AS TOTAL " +
            "FROM BLOOMBUDDY_SALES_TOTALSUMMARY " +
            "WHERE GROUP_ID = ? AND SALES_DATE = ? " +
            "GROUP BY FARMER_NAME ORDER BY FARMER_NAME ASC";

    private static final String FIND_HEADER_SQL =
            "SELECT DAILY_CASH_BOOK_ID, GROUP_ID, CLIENT_ID, CLIENT_USERNAME, BOOK_DATE, " +
            "MANUAL_DEBIT_VALUES, MANUAL_CREDIT_VALUES, MANUAL_DEBIT_TOTAL, MANUAL_CREDIT_TOTAL, " +
            "BUYER_PURCHASE_TOTAL, FARMER_EXCESS_DEBIT_CASH, " +
            "BUYER_RECEIVED_TOTAL, COMMISSION_TOTAL, INSTALLMENT_TOTAL, " +
            "FARMER_EXCESS_DEBIT_NONCASH, TOTAL_DEBIT_SIDE, TOTAL_CREDIT_SIDE, CLOSING_BALANCE, REMARKS " +
            "FROM BLOOMBUDDY_DAILY_CASH_BOOK WHERE GROUP_ID = ? AND BOOK_DATE = ?";

    private static final String FIND_HEADER_ID_SQL =
            "SELECT DAILY_CASH_BOOK_ID FROM BLOOMBUDDY_DAILY_CASH_BOOK WHERE GROUP_ID = ? AND BOOK_DATE = ?";

    private static final String UPSERT_HEADER_SQL =
            "INSERT INTO BLOOMBUDDY_DAILY_CASH_BOOK (GROUP_ID, CLIENT_ID, CLIENT_USERNAME, BOOK_DATE, " +
            "MANUAL_DEBIT_VALUES, MANUAL_CREDIT_VALUES, MANUAL_DEBIT_TOTAL, MANUAL_CREDIT_TOTAL, " +
            "BUYER_PURCHASE_TOTAL, FARMER_EXCESS_DEBIT_CASH, " +
            "BUYER_RECEIVED_TOTAL, COMMISSION_TOTAL, INSTALLMENT_TOTAL, " +
            "FARMER_EXCESS_DEBIT_NONCASH, TOTAL_DEBIT_SIDE, TOTAL_CREDIT_SIDE, CLOSING_BALANCE, REMARKS) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) " +
            "ON DUPLICATE KEY UPDATE CLIENT_ID = VALUES(CLIENT_ID), CLIENT_USERNAME = VALUES(CLIENT_USERNAME), " +
            "MANUAL_DEBIT_VALUES = VALUES(MANUAL_DEBIT_VALUES), MANUAL_CREDIT_VALUES = VALUES(MANUAL_CREDIT_VALUES), " +
            "MANUAL_DEBIT_TOTAL = VALUES(MANUAL_DEBIT_TOTAL), MANUAL_CREDIT_TOTAL = VALUES(MANUAL_CREDIT_TOTAL), " +
            "BUYER_PURCHASE_TOTAL = VALUES(BUYER_PURCHASE_TOTAL), " +
            "FARMER_EXCESS_DEBIT_CASH = VALUES(FARMER_EXCESS_DEBIT_CASH), " +
            "BUYER_RECEIVED_TOTAL = VALUES(BUYER_RECEIVED_TOTAL), COMMISSION_TOTAL = VALUES(COMMISSION_TOTAL), " +
            "INSTALLMENT_TOTAL = VALUES(INSTALLMENT_TOTAL), " +
            "FARMER_EXCESS_DEBIT_NONCASH = VALUES(FARMER_EXCESS_DEBIT_NONCASH), " +
            "TOTAL_DEBIT_SIDE = VALUES(TOTAL_DEBIT_SIDE), TOTAL_CREDIT_SIDE = VALUES(TOTAL_CREDIT_SIDE), " +
            "CLOSING_BALANCE = VALUES(CLOSING_BALANCE), REMARKS = VALUES(REMARKS)";

    private static final String FIND_DETAILS_SQL =
            "SELECT CASH_BOOK_DETAIL_ID, DAILY_CASH_BOOK_ID, GROUP_ID, CLIENT_ID, BOOK_DATE, " +
            "ENTRY_TYPE, ENTRY_LABEL, FARMER_ID, AMOUNT, DISPLAY_ORDER " +
            "FROM BLOOMBUDDY_DAILY_CASH_BOOK_DETAIL WHERE DAILY_CASH_BOOK_ID = ? ORDER BY DISPLAY_ORDER ASC";

    private static final String DELETE_DETAILS_SQL =
            "DELETE FROM BLOOMBUDDY_DAILY_CASH_BOOK_DETAIL WHERE DAILY_CASH_BOOK_ID = ?";

    private static final String INSERT_DETAIL_SQL =
            "INSERT INTO BLOOMBUDDY_DAILY_CASH_BOOK_DETAIL (DAILY_CASH_BOOK_ID, GROUP_ID, CLIENT_ID, CLIENT_USERNAME, " +
            "BOOK_DATE, ENTRY_TYPE, ENTRY_LABEL, FARMER_ID, AMOUNT, DISPLAY_ORDER) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private final DataSource dataSource;

    public DailyCashBookDaoImpl(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public BigDecimal sumBuyerPurchaseTotal(Long groupId, LocalDate bookDate) {
        return querySingleTotal(BUYER_PURCHASE_TOTAL_SQL, groupId, bookDate, "sumBuyerPurchaseTotal");
    }

    @Override
    public List<Map<String, Object>> findFarmerExcessDebitCashList(Long groupId, LocalDate bookDate) {
        return findFarmerExcessDebitList(groupId, bookDate, "PAYMENT_MODE = 'C'");
    }

    @Override
    public BigDecimal sumBuyerReceivedTotal(Long groupId, LocalDate bookDate) {
        return querySingleTotal(BUYER_RECEIVED_TOTAL_SQL, groupId, bookDate, "sumBuyerReceivedTotal");
    }

    @Override
    public BigDecimal sumCommissionTotal(Long groupId, LocalDate bookDate) {
        return querySingleTotal(COMMISSION_TOTAL_SQL, groupId, bookDate, "sumCommissionTotal");
    }

    @Override
    public BigDecimal sumInstallmentTotal(Long groupId, LocalDate bookDate) {
        return querySingleTotal(INSTALLMENT_TOTAL_SQL, groupId, bookDate, "sumInstallmentTotal");
    }

    @Override
    public List<Map<String, Object>> findFarmerExcessDebitNonCashList(Long groupId, LocalDate bookDate) {
        return findFarmerExcessDebitList(groupId, bookDate, "PAYMENT_MODE <> 'C'");
    }

    @Override
    public List<Map<String, Object>> findBuyerPurchaseBreakdown(Long groupId, LocalDate bookDate) {
        List<Map<String, Object>> results = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(BUYER_PURCHASE_BREAKDOWN_SQL)) {
            ps.setLong(1, groupId);
            ps.setDate(2, java.sql.Date.valueOf(bookDate));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("name", rs.getString("BUYER_NAME"));
                    row.put("amount", RoundOffUtil.round(rs.getBigDecimal("TOTAL")));
                    results.add(row);
                }
            }
        } catch (SQLException e) {
            logger.error("DailyCashBook findBuyerPurchaseBreakdown: SQL exception", e);
            throw new RuntimeException("Failed to fetch buyer purchase breakdown", e);
        }
        return results;
    }

    @Override
    public List<Map<String, Object>> findBuyerReceivedBreakdown(Long groupId, LocalDate bookDate) {
        return runPartyBreakdown(BUYER_RECEIVED_BREAKDOWN_SQL, "BUYER_NAME", groupId, bookDate);
    }

    @Override
    public List<Map<String, Object>> findCommissionBreakdown(Long groupId, LocalDate bookDate) {
        return runPartyBreakdown(COMMISSION_BREAKDOWN_SQL, "FARMER_NAME", groupId, bookDate);
    }

    @Override
    public List<Map<String, Object>> findInstallmentBreakdown(Long groupId, LocalDate bookDate) {
        return runPartyBreakdown(INSTALLMENT_BREAKDOWN_SQL, "FARMER_NAME", groupId, bookDate);
    }

    private List<Map<String, Object>> runPartyBreakdown(String sql, String nameColumn, Long groupId, LocalDate bookDate) {
        List<Map<String, Object>> results = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, groupId);
            ps.setDate(2, java.sql.Date.valueOf(bookDate));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("name", rs.getString(nameColumn));
                    row.put("amount", RoundOffUtil.round(rs.getBigDecimal("TOTAL")));
                    results.add(row);
                }
            }
        } catch (SQLException e) {
            logger.error("DailyCashBook runPartyBreakdown: SQL exception", e);
            throw new RuntimeException("Failed to fetch party breakdown", e);
        }
        return results;
    }

    private BigDecimal querySingleTotal(String sql, Long groupId, LocalDate bookDate, String op) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, groupId);
            ps.setDate(2, java.sql.Date.valueOf(bookDate));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    BigDecimal total = rs.getBigDecimal("TOTAL");
                    return RoundOffUtil.round(total != null ? total : BigDecimal.ZERO);
                }
            }
        } catch (SQLException e) {
            logger.error("DailyCashBook {}: SQL exception", op, e);
            throw new RuntimeException("Failed to calculate daily cash book block", e);
        }
        return BigDecimal.ZERO;
    }

    private List<Map<String, Object>> findFarmerExcessDebitList(Long groupId, LocalDate bookDate, String modeFilter) {
        List<Map<String, Object>> results = new ArrayList<>();
        String sql = String.format(FARMER_EXCESS_DEBIT_LIST_SQL, modeFilter);
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, groupId);
            ps.setDate(2, java.sql.Date.valueOf(bookDate));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("farmerId", rs.getString("FARMER_ID"));
                    row.put("farmerName", rs.getString("FARMER_NAME"));
                    BigDecimal amount = rs.getBigDecimal("AMOUNT");
                    row.put("amount", RoundOffUtil.round(amount != null ? amount : BigDecimal.ZERO));
                    results.add(row);
                }
            }
        } catch (SQLException e) {
            logger.error("DailyCashBook findFarmerExcessDebitList: SQL exception", e);
            throw new RuntimeException("Failed to fetch farmer excess debit list", e);
        }
        return results;
    }

    @Override
    public Map<String, Object> findHeaderByGroupAndDate(Long groupId, LocalDate bookDate) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(FIND_HEADER_SQL)) {
            ps.setLong(1, groupId);
            ps.setDate(2, java.sql.Date.valueOf(bookDate));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("dailyCashBookId", rs.getLong("DAILY_CASH_BOOK_ID"));
                    long gid = rs.getLong("GROUP_ID");
                    row.put("groupId", rs.wasNull() ? null : gid);
                    row.put("clientId", rs.getLong("CLIENT_ID"));
                    row.put("bookDate", rs.getDate("BOOK_DATE").toLocalDate().toString());
                    row.put("manualDebitValues", rs.getString("MANUAL_DEBIT_VALUES"));
                    row.put("manualCreditValues", rs.getString("MANUAL_CREDIT_VALUES"));
                    row.put("manualDebitTotal", dec(rs, "MANUAL_DEBIT_TOTAL"));
                    row.put("manualCreditTotal", dec(rs, "MANUAL_CREDIT_TOTAL"));
                    row.put("buyerPurchaseTotal", dec(rs, "BUYER_PURCHASE_TOTAL"));
                    row.put("farmerExcessDebitCash", dec(rs, "FARMER_EXCESS_DEBIT_CASH"));
                    row.put("buyerReceivedTotal", dec(rs, "BUYER_RECEIVED_TOTAL"));
                    row.put("commissionTotal", dec(rs, "COMMISSION_TOTAL"));
                    row.put("installmentTotal", dec(rs, "INSTALLMENT_TOTAL"));
                    row.put("farmerExcessDebitNonCash", dec(rs, "FARMER_EXCESS_DEBIT_NONCASH"));
                    row.put("totalDebitSide", dec(rs, "TOTAL_DEBIT_SIDE"));
                    row.put("totalCreditSide", dec(rs, "TOTAL_CREDIT_SIDE"));
                    row.put("closingBalance", dec(rs, "CLOSING_BALANCE"));
                    row.put("remarks", rs.getString("REMARKS"));
                    return row;
                }
            }
        } catch (SQLException e) {
            logger.error("DailyCashBook findHeaderByGroupAndDate: SQL exception", e);
            throw new RuntimeException("Failed to fetch daily cash book", e);
        }
        return null;
    }

    @Override
    public List<Map<String, Object>> findDetailsByHeaderId(Long headerId) {
        List<Map<String, Object>> results = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(FIND_DETAILS_SQL)) {
            ps.setLong(1, headerId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("entryType", rs.getString("ENTRY_TYPE"));
                    row.put("entryLabel", rs.getString("ENTRY_LABEL"));
                    row.put("farmerId", rs.getString("FARMER_ID"));
                    row.put("amount", dec(rs, "AMOUNT"));
                    row.put("displayOrder", rs.getInt("DISPLAY_ORDER"));
                    results.add(row);
                }
            }
        } catch (SQLException e) {
            logger.error("DailyCashBook findDetailsByHeaderId: SQL exception", e);
            throw new RuntimeException("Failed to fetch daily cash book details", e);
        }
        return results;
    }

    @Override
    public Long upsertHeader(Map<String, Object> header, Connection conn) {
        try (PreparedStatement ps = conn.prepareStatement(UPSERT_HEADER_SQL)) {
            ps.setLong(1, (Long) header.get("groupId"));
            ps.setLong(2, (Long) header.get("clientId"));
            ps.setString(3, (String) header.get("clientUsername"));
            ps.setDate(4, java.sql.Date.valueOf((LocalDate) header.get("bookDate")));
            int i = 5;
            ps.setString(i++, (String) header.get("manualDebitValues"));
            ps.setString(i++, (String) header.get("manualCreditValues"));
            ps.setBigDecimal(i++, (BigDecimal) header.get("manualDebitTotal"));
            ps.setBigDecimal(i++, (BigDecimal) header.get("manualCreditTotal"));
            ps.setBigDecimal(i++, (BigDecimal) header.get("buyerPurchaseTotal"));
            ps.setBigDecimal(i++, (BigDecimal) header.get("farmerExcessDebitCash"));
            ps.setBigDecimal(i++, (BigDecimal) header.get("buyerReceivedTotal"));
            ps.setBigDecimal(i++, (BigDecimal) header.get("commissionTotal"));
            ps.setBigDecimal(i++, (BigDecimal) header.get("installmentTotal"));
            ps.setBigDecimal(i++, (BigDecimal) header.get("farmerExcessDebitNonCash"));
            ps.setBigDecimal(i++, (BigDecimal) header.get("totalDebitSide"));
            ps.setBigDecimal(i++, (BigDecimal) header.get("totalCreditSide"));
            ps.setBigDecimal(i++, (BigDecimal) header.get("closingBalance"));
            ps.setString(i, (String) header.get("remarks"));
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.error("DailyCashBook upsertHeader: SQL exception", e);
            throw new RuntimeException("Failed to save daily cash book", e);
        }
        try (PreparedStatement ps = conn.prepareStatement(FIND_HEADER_ID_SQL)) {
            ps.setLong(1, (Long) header.get("groupId"));
            ps.setDate(2, java.sql.Date.valueOf((LocalDate) header.get("bookDate")));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getLong("DAILY_CASH_BOOK_ID");
                }
            }
        } catch (SQLException e) {
            logger.error("DailyCashBook upsertHeader (id lookup): SQL exception", e);
            throw new RuntimeException("Failed to save daily cash book", e);
        }
        throw new RuntimeException("Failed to save daily cash book");
    }

    @Override
    public void deleteDetailsByHeaderId(Long headerId, Connection conn) {
        try (PreparedStatement ps = conn.prepareStatement(DELETE_DETAILS_SQL)) {
            ps.setLong(1, headerId);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.error("DailyCashBook deleteDetailsByHeaderId: SQL exception", e);
            throw new RuntimeException("Failed to save daily cash book", e);
        }
    }

    @Override
    public void insertDetail(Long headerId, Long groupId, Long clientId, String clientUsername, LocalDate bookDate,
                             String entryType, String entryLabel, String farmerId, BigDecimal amount,
                             int displayOrder, Connection conn) {
        try (PreparedStatement ps = conn.prepareStatement(INSERT_DETAIL_SQL)) {
            ps.setLong(1, headerId);
            ps.setLong(2, groupId);
            ps.setLong(3, clientId);
            ps.setString(4, clientUsername);
            ps.setDate(5, java.sql.Date.valueOf(bookDate));
            ps.setString(6, entryType);
            ps.setString(7, entryLabel);
            ps.setString(8, farmerId);
            ps.setBigDecimal(9, amount);
            ps.setInt(10, displayOrder);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.error("DailyCashBook insertDetail: SQL exception", e);
            throw new RuntimeException("Failed to save daily cash book", e);
        }
    }

    private BigDecimal dec(ResultSet rs, String column) throws SQLException {
        BigDecimal value = rs.getBigDecimal(column);
        return RoundOffUtil.round(value != null ? value : BigDecimal.ZERO);
    }
}
