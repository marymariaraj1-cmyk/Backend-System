package com.billing.dao.impl;

import com.billing.dao.OpeningBalanceConfigDao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class OpeningBalanceConfigDaoImpl implements OpeningBalanceConfigDao {

    private static final Logger logger = LoggerFactory.getLogger(OpeningBalanceConfigDaoImpl.class);

    private final DataSource dataSource;

    public OpeningBalanceConfigDaoImpl(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    private static final String FIND_ALL_FARMERS =
            "SELECT FARMER_ID, FARMER_NAME " +
            "FROM BLOOMBUDDY_FARMER_MASTER " +
            "WHERE GROUP_ID = ? " +
            "ORDER BY FARMER_NAME ASC";

    private static final String FIND_ALL_BUYERS =
            "SELECT BUYER_ID, BUYER_NAME " +
            "FROM BLOOMBUDDY_BUYER_MASTER " +
            "WHERE GROUP_ID = ? " +
            "ORDER BY BUYER_NAME ASC";

    private static final String FIND_FARMER_OB_MAP =
            "SELECT FARMER_ID, OPENING_BALANCE " +
            "FROM BLOOMBUDDY_FARMER_OPENING_BALANCE " +
            "WHERE GROUP_ID = ?";

    private static final String FIND_BUYER_OB_MAP =
            "SELECT BUYER_ID, OPENING_BALANCE " +
            "FROM BLOOMBUDDY_BUYER_OPENING_BALANCE " +
            "WHERE GROUP_ID = ?";

    private static final String FIND_FARMER_OB_DATE_MAP =
            "SELECT FARMER_ID, OPENING_BALANCE_DATE " +
            "FROM BLOOMBUDDY_FARMER_OPENING_BALANCE " +
            "WHERE GROUP_ID = ?";

    private static final String FIND_BUYER_OB_DATE_MAP =
            "SELECT BUYER_ID, OPENING_BALANCE_DATE " +
            "FROM BLOOMBUDDY_BUYER_OPENING_BALANCE " +
            "WHERE GROUP_ID = ?";

    private static final String FIND_FARMER_OB =
            "SELECT OPENING_BALANCE " +
            "FROM BLOOMBUDDY_FARMER_OPENING_BALANCE " +
            "WHERE GROUP_ID = ? AND FARMER_ID = ?";

    private static final String FIND_BUYER_OB =
            "SELECT OPENING_BALANCE " +
            "FROM BLOOMBUDDY_BUYER_OPENING_BALANCE " +
            "WHERE GROUP_ID = ? AND BUYER_ID = ?";

    private static final String FIND_FARMER_OB_DATE =
            "SELECT OPENING_BALANCE_DATE " +
            "FROM BLOOMBUDDY_FARMER_OPENING_BALANCE " +
            "WHERE GROUP_ID = ? AND FARMER_ID = ?";

    private static final String FIND_BUYER_OB_DATE =
            "SELECT OPENING_BALANCE_DATE " +
            "FROM BLOOMBUDDY_BUYER_OPENING_BALANCE " +
            "WHERE GROUP_ID = ? AND BUYER_ID = ?";

    private static final String FARMER_LEDGER_SETTLED_CHECK =
            "SELECT 1 FROM BLOOMBUDDY_FARMER_LEDGER n " +
            "WHERE n.GROUP_ID = ? AND n.FARMER_ID = ? AND n.LEDGER_ACTIVE = 'N' AND n.SALES_DATE >= ? " +
            "  AND NOT EXISTS (SELECT 1 FROM BLOOMBUDDY_FARMER_LEDGER y " +
            "                  WHERE y.GROUP_ID = n.GROUP_ID AND y.FARMER_ID = n.FARMER_ID " +
            "                    AND y.LEDGER_ACTIVE = 'Y' AND y.SALES_DATE <= ?) LIMIT 1";

    private static final String BUYER_LEDGER_SETTLED_CHECK =
            "SELECT 1 FROM BLOOMBUDDY_BUYER_LEDGER n " +
            "WHERE n.GROUP_ID = ? AND n.BUYER_ID = ? AND n.LEDGER_ACTIVE = 'N' AND n.SALES_DATE >= ? " +
            "  AND NOT EXISTS (SELECT 1 FROM BLOOMBUDDY_BUYER_LEDGER y " +
            "                  WHERE y.GROUP_ID = n.GROUP_ID AND y.BUYER_ID = n.BUYER_ID " +
            "                    AND y.LEDGER_ACTIVE = 'Y' AND y.SALES_DATE <= ?) LIMIT 1";

    private static final String UPSERT_FARMER_OB =
            "INSERT INTO BLOOMBUDDY_FARMER_OPENING_BALANCE (CLIENT_ID, GROUP_ID, CLIENT_USERNAME, FARMER_ID, FARMER_NAME, OPENING_BALANCE, OPENING_BALANCE_DATE) "
                    + "SELECT ?, ?, ?, ?, FARMER_NAME, ?, ? FROM BLOOMBUDDY_FARMER_MASTER WHERE GROUP_ID = ? AND FARMER_ID = ? "
                    + "ON DUPLICATE KEY UPDATE CLIENT_ID = VALUES(CLIENT_ID), CLIENT_USERNAME = VALUES(CLIENT_USERNAME), FARMER_NAME = VALUES(FARMER_NAME), "
                    + "OPENING_BALANCE = VALUES(OPENING_BALANCE), OPENING_BALANCE_DATE = VALUES(OPENING_BALANCE_DATE)";

    private static final String UPSERT_BUYER_OB =
            "INSERT INTO BLOOMBUDDY_BUYER_OPENING_BALANCE (CLIENT_ID, GROUP_ID, CLIENT_USERNAME, BUYER_ID, BUYER_NAME, OPENING_BALANCE, OPENING_BALANCE_DATE) "
                    + "SELECT ?, ?, ?, ?, BUYER_NAME, ?, ? FROM BLOOMBUDDY_BUYER_MASTER WHERE GROUP_ID = ? AND BUYER_ID = ? "
                    + "ON DUPLICATE KEY UPDATE CLIENT_ID = VALUES(CLIENT_ID), CLIENT_USERNAME = VALUES(CLIENT_USERNAME), BUYER_NAME = VALUES(BUYER_NAME), "
                    + "OPENING_BALANCE = VALUES(OPENING_BALANCE), OPENING_BALANCE_DATE = VALUES(OPENING_BALANCE_DATE)";

    private static final String CLEAR_FARMER_OB =
            "UPDATE BLOOMBUDDY_FARMER_OPENING_BALANCE " +
            "SET OPENING_BALANCE = 0, OPENING_BALANCE_DATE = NULL " +
            "WHERE GROUP_ID = ? AND FARMER_ID = ?";

    private static final String CLEAR_BUYER_OB =
            "UPDATE BLOOMBUDDY_BUYER_OPENING_BALANCE " +
            "SET OPENING_BALANCE = 0, OPENING_BALANCE_DATE = NULL " +
            "WHERE GROUP_ID = ? AND BUYER_ID = ?";

    @Override
    public List<Map<String, Object>> findAllFarmers(Long groupId) {
        logger.info("findAllFarmers: groupId={}", groupId);
        List<Map<String, Object>> results = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(FIND_ALL_FARMERS)) {
            ps.setLong(1, groupId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("farmerId", rs.getString("FARMER_ID"));
                    row.put("farmerName", rs.getString("FARMER_NAME"));
                    results.add(row);
                }
            }
        } catch (SQLException e) {
            logger.error("findAllFarmers: SQL exception", e);
            throw new RuntimeException("Failed to fetch farmers", e);
        }
        return results;
    }

    @Override
    public List<Map<String, Object>> findAllBuyers(Long groupId) {
        logger.info("findAllBuyers: groupId={}", groupId);
        List<Map<String, Object>> results = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(FIND_ALL_BUYERS)) {
            ps.setLong(1, groupId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("buyerId", rs.getString("BUYER_ID"));
                    row.put("buyerName", rs.getString("BUYER_NAME"));
                    results.add(row);
                }
            }
        } catch (SQLException e) {
            logger.error("findAllBuyers: SQL exception", e);
            throw new RuntimeException("Failed to fetch buyers", e);
        }
        return results;
    }

    @Override
    public Map<String, BigDecimal> findFarmerOpeningBalances(Long groupId) {
        logger.info("findFarmerOpeningBalances: groupId={}", groupId);
        Map<String, BigDecimal> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(FIND_FARMER_OB_MAP)) {
            ps.setLong(1, groupId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.put(rs.getString("FARMER_ID"), rs.getBigDecimal("OPENING_BALANCE"));
                }
            }
        } catch (SQLException e) {
            logger.error("findFarmerOpeningBalances: SQL exception", e);
            throw new RuntimeException("Failed to fetch farmer opening balances", e);
        }
        return result;
    }

    @Override
    public Map<String, BigDecimal> findBuyerOpeningBalances(Long groupId) {
        logger.info("findBuyerOpeningBalances: groupId={}", groupId);
        Map<String, BigDecimal> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(FIND_BUYER_OB_MAP)) {
            ps.setLong(1, groupId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.put(rs.getString("BUYER_ID"), rs.getBigDecimal("OPENING_BALANCE"));
                }
            }
        } catch (SQLException e) {
            logger.error("findBuyerOpeningBalances: SQL exception", e);
            throw new RuntimeException("Failed to fetch buyer opening balances", e);
        }
        return result;
    }

    @Override
    public Map<String, LocalDate> findFarmerOpeningBalanceDates(Long groupId) {
        logger.info("findFarmerOpeningBalanceDates: groupId={}", groupId);
        Map<String, LocalDate> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(FIND_FARMER_OB_DATE_MAP)) {
            ps.setLong(1, groupId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    java.sql.Date date = rs.getDate("OPENING_BALANCE_DATE");
                    result.put(rs.getString("FARMER_ID"), date == null ? null : date.toLocalDate());
                }
            }
        } catch (SQLException e) {
            logger.error("findFarmerOpeningBalanceDates: SQL exception", e);
            throw new RuntimeException("Failed to fetch farmer opening balance dates", e);
        }
        return result;
    }

    @Override
    public Map<String, LocalDate> findBuyerOpeningBalanceDates(Long groupId) {
        logger.info("findBuyerOpeningBalanceDates: groupId={}", groupId);
        Map<String, LocalDate> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(FIND_BUYER_OB_DATE_MAP)) {
            ps.setLong(1, groupId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    java.sql.Date date = rs.getDate("OPENING_BALANCE_DATE");
                    result.put(rs.getString("BUYER_ID"), date == null ? null : date.toLocalDate());
                }
            }
        } catch (SQLException e) {
            logger.error("findBuyerOpeningBalanceDates: SQL exception", e);
            throw new RuntimeException("Failed to fetch buyer opening balance dates", e);
        }
        return result;
    }

    @Override
    public BigDecimal findFarmerOpeningBalance(Long groupId, String farmerId) {
        logger.info("findFarmerOpeningBalance: groupId={}, farmerId={}", groupId, farmerId);
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(FIND_FARMER_OB)) {
            ps.setLong(1, groupId);
            ps.setString(2, farmerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getBigDecimal("OPENING_BALANCE");
                }
            }
        } catch (SQLException e) {
            logger.error("findFarmerOpeningBalance: SQL exception", e);
            throw new RuntimeException("Failed to fetch farmer opening balance", e);
        }
        return null;
    }

    @Override
    public BigDecimal findBuyerOpeningBalance(Long groupId, String buyerId) {
        logger.info("findBuyerOpeningBalance: groupId={}, buyerId={}", groupId, buyerId);
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(FIND_BUYER_OB)) {
            ps.setLong(1, groupId);
            ps.setString(2, buyerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getBigDecimal("OPENING_BALANCE");
                }
            }
        } catch (SQLException e) {
            logger.error("findBuyerOpeningBalance: SQL exception", e);
            throw new RuntimeException("Failed to fetch buyer opening balance", e);
        }
        return null;
    }

    @Override
    public LocalDate findFarmerOpeningBalanceDate(Long groupId, String farmerId) {
        logger.info("findFarmerOpeningBalanceDate: groupId={}, farmerId={}", groupId, farmerId);
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(FIND_FARMER_OB_DATE)) {
            ps.setLong(1, groupId);
            ps.setString(2, farmerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    java.sql.Date date = rs.getDate("OPENING_BALANCE_DATE");
                    return date == null ? null : date.toLocalDate();
                }
            }
        } catch (SQLException e) {
            logger.error("findFarmerOpeningBalanceDate: SQL exception", e);
            throw new RuntimeException("Failed to fetch farmer opening balance date", e);
        }
        return null;
    }

    @Override
    public LocalDate findBuyerOpeningBalanceDate(Long groupId, String buyerId) {
        logger.info("findBuyerOpeningBalanceDate: groupId={}, buyerId={}", groupId, buyerId);
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(FIND_BUYER_OB_DATE)) {
            ps.setLong(1, groupId);
            ps.setString(2, buyerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    java.sql.Date date = rs.getDate("OPENING_BALANCE_DATE");
                    return date == null ? null : date.toLocalDate();
                }
            }
        } catch (SQLException e) {
            logger.error("findBuyerOpeningBalanceDate: SQL exception", e);
            throw new RuntimeException("Failed to fetch buyer opening balance date", e);
        }
        return null;
    }

    @Override
    public BigDecimal findFarmerOpeningBalance(Long groupId, String farmerId, Connection conn) {
        return queryOpeningBalance(conn, FIND_FARMER_OB, groupId, farmerId);
    }

    @Override
    public BigDecimal findBuyerOpeningBalance(Long groupId, String buyerId, Connection conn) {
        return queryOpeningBalance(conn, FIND_BUYER_OB, groupId, buyerId);
    }

    @Override
    public LocalDate findFarmerOpeningBalanceDate(Long groupId, String farmerId, Connection conn) {
        return queryOpeningBalanceDate(conn, FIND_FARMER_OB_DATE, groupId, farmerId);
    }

    @Override
    public LocalDate findBuyerOpeningBalanceDate(Long groupId, String buyerId, Connection conn) {
        return queryOpeningBalanceDate(conn, FIND_BUYER_OB_DATE, groupId, buyerId);
    }

    @Override
    public boolean isFarmerLedgerSettled(Long groupId, String farmerId, LocalDate date) {
        logger.info("isFarmerLedgerSettled: groupId={}, farmerId={}, date={}", groupId, farmerId, date);
        try (Connection conn = dataSource.getConnection()) {
            return isLedgerRowSettled(conn, FARMER_LEDGER_SETTLED_CHECK, groupId, farmerId, date);
        } catch (SQLException e) {
            logger.error("isFarmerLedgerSettled: SQL exception", e);
            throw new RuntimeException("Failed to check settled ledger period", e);
        }
    }

    @Override
    public boolean isBuyerLedgerSettled(Long groupId, String buyerId, LocalDate date) {
        logger.info("isBuyerLedgerSettled: groupId={}, buyerId={}, date={}", groupId, buyerId, date);
        try (Connection conn = dataSource.getConnection()) {
            return isLedgerRowSettled(conn, BUYER_LEDGER_SETTLED_CHECK, groupId, buyerId, date);
        } catch (SQLException e) {
            logger.error("isBuyerLedgerSettled: SQL exception", e);
            throw new RuntimeException("Failed to check settled ledger period", e);
        }
    }

    @Override
    public boolean isFarmerLedgerSettled(Connection conn, Long groupId, String farmerId, LocalDate date) {
        logger.info("isFarmerLedgerSettled(conn): groupId={}, farmerId={}, date={}", groupId, farmerId, date);
        return isLedgerRowSettled(conn, FARMER_LEDGER_SETTLED_CHECK, groupId, farmerId, date);
    }

    @Override
    public boolean isBuyerLedgerSettled(Connection conn, Long groupId, String buyerId, LocalDate date) {
        logger.info("isBuyerLedgerSettled(conn): groupId={}, buyerId={}, date={}", groupId, buyerId, date);
        return isLedgerRowSettled(conn, BUYER_LEDGER_SETTLED_CHECK, groupId, buyerId, date);
    }

    @Override
    public void upsertFarmerOpeningBalance(Long groupId, Long clientId, String clientUsername, String farmerId, BigDecimal openingBalance, LocalDate openingBalanceDate) {
        logger.info("upsertFarmerOpeningBalance: groupId={}, clientId={}, farmerId={}, openingBalance={}, openingBalanceDate={}", groupId, clientId, farmerId, openingBalance, openingBalanceDate);
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(UPSERT_FARMER_OB)) {
            setUpsertParams(ps, groupId, clientId, clientUsername, farmerId, openingBalance, openingBalanceDate);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.error("upsertFarmerOpeningBalance: SQL exception", e);
            throw new RuntimeException("Failed to save farmer opening balance", e);
        }
    }

    @Override
    public void upsertBuyerOpeningBalance(Long groupId, Long clientId, String clientUsername, String buyerId, BigDecimal openingBalance, LocalDate openingBalanceDate) {
        logger.info("upsertBuyerOpeningBalance: groupId={}, clientId={}, buyerId={}, openingBalance={}, openingBalanceDate={}", groupId, clientId, buyerId, openingBalance, openingBalanceDate);
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(UPSERT_BUYER_OB)) {
            setUpsertParams(ps, groupId, clientId, clientUsername, buyerId, openingBalance, openingBalanceDate);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.error("upsertBuyerOpeningBalance: SQL exception", e);
            throw new RuntimeException("Failed to save buyer opening balance", e);
        }
    }

    @Override
    public void upsertFarmerOpeningBalance(Connection conn, Long groupId, Long clientId, String clientUsername, String farmerId,
                                           BigDecimal openingBalance, LocalDate openingBalanceDate) {
        logger.info("upsertFarmerOpeningBalance(conn): groupId={}, clientId={}, farmerId={}, openingBalance={}, openingBalanceDate={}", groupId, clientId, farmerId, openingBalance, openingBalanceDate);
        try (PreparedStatement ps = conn.prepareStatement(UPSERT_FARMER_OB)) {
            setUpsertParams(ps, groupId, clientId, clientUsername, farmerId, openingBalance, openingBalanceDate);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.error("upsertFarmerOpeningBalance(conn): SQL exception", e);
            throw new RuntimeException("Failed to save farmer opening balance", e);
        }
    }

    @Override
    public void upsertBuyerOpeningBalance(Connection conn, Long groupId, Long clientId, String clientUsername, String buyerId,
                                          BigDecimal openingBalance, LocalDate openingBalanceDate) {
        logger.info("upsertBuyerOpeningBalance(conn): groupId={}, clientId={}, buyerId={}, openingBalance={}, openingBalanceDate={}", groupId, clientId, buyerId, openingBalance, openingBalanceDate);
        try (PreparedStatement ps = conn.prepareStatement(UPSERT_BUYER_OB)) {
            setUpsertParams(ps, groupId, clientId, clientUsername, buyerId, openingBalance, openingBalanceDate);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.error("upsertBuyerOpeningBalance(conn): SQL exception", e);
            throw new RuntimeException("Failed to save buyer opening balance", e);
        }
    }

    @Override
    public void clearFarmerOpeningBalance(Long groupId, String farmerId, Connection conn) {
        logger.info("clearFarmerOpeningBalance: groupId={}, farmerId={}", groupId, farmerId);
        try (PreparedStatement ps = conn.prepareStatement(CLEAR_FARMER_OB)) {
            ps.setLong(1, groupId);
            ps.setString(2, farmerId);
            int updated = ps.executeUpdate();
            logger.info("clearFarmerOpeningBalance: updated rows={}", updated);
        } catch (SQLException e) {
            logger.error("clearFarmerOpeningBalance: SQL exception", e);
            throw new RuntimeException("Failed to clear farmer opening balance", e);
        }
    }

    @Override
    public void clearBuyerOpeningBalance(Long groupId, String buyerId, Connection conn) {
        logger.info("clearBuyerOpeningBalance: groupId={}, buyerId={}", groupId, buyerId);
        try (PreparedStatement ps = conn.prepareStatement(CLEAR_BUYER_OB)) {
            ps.setLong(1, groupId);
            ps.setString(2, buyerId);
            int updated = ps.executeUpdate();
            logger.info("clearBuyerOpeningBalance: updated rows={}", updated);
        } catch (SQLException e) {
            logger.error("clearBuyerOpeningBalance: SQL exception", e);
            throw new RuntimeException("Failed to clear buyer opening balance", e);
        }
    }

    private void setUpsertParams(PreparedStatement ps, Long groupId, Long clientId, String clientUsername,
                                 String entityId, BigDecimal openingBalance, LocalDate openingBalanceDate) throws SQLException {
        ps.setLong(1, clientId);
        ps.setLong(2, groupId);
        ps.setString(3, clientUsername);
        ps.setString(4, entityId);
        ps.setBigDecimal(5, openingBalance);
        ps.setDate(6, toSqlDate(openingBalanceDate));
        ps.setLong(7, groupId);
        ps.setString(8, entityId);
    }

    private boolean isLedgerRowSettled(Connection conn, String sql, Long groupId, String entityId, LocalDate date) {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, groupId);
            ps.setString(2, entityId);
            ps.setDate(3, java.sql.Date.valueOf(date));
            ps.setDate(4, java.sql.Date.valueOf(date));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            logger.error("isLedgerRowSettled: SQL exception", e);
            throw new RuntimeException("Failed to check settled ledger period", e);
        }
    }

    private BigDecimal queryOpeningBalance(Connection conn, String sql, Long groupId, String entityId) {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, groupId);
            ps.setString(2, entityId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getBigDecimal("OPENING_BALANCE");
                }
            }
        } catch (SQLException e) {
            logger.error("queryOpeningBalance: SQL exception", e);
            throw new RuntimeException("Failed to fetch opening balance", e);
        }
        return null;
    }

    private LocalDate queryOpeningBalanceDate(Connection conn, String sql, Long groupId, String entityId) {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, groupId);
            ps.setString(2, entityId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    java.sql.Date date = rs.getDate("OPENING_BALANCE_DATE");
                    return date == null ? null : date.toLocalDate();
                }
            }
        } catch (SQLException e) {
            logger.error("queryOpeningBalanceDate: SQL exception", e);
            throw new RuntimeException("Failed to fetch opening balance date", e);
        }
        return null;
    }

    private java.sql.Date toSqlDate(LocalDate date) {
        return date == null ? null : java.sql.Date.valueOf(date);
    }
}
