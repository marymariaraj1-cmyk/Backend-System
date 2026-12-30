package com.billing.dao.impl;

import com.billing.dao.CashBookFieldConfigDao;
import com.billing.entity.CashBookFieldConfig;
import com.billing.util.SalesUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class CashBookFieldConfigDaoImpl implements CashBookFieldConfigDao {

    private static final Logger logger = LoggerFactory.getLogger(CashBookFieldConfigDaoImpl.class);

    private static final String FIND_BY_GROUP_SQL =
            "SELECT FIELD_CONFIG_ID, CLIENT_ID, GROUP_ID, CLIENT_USERNAME, FIELD_LABEL, FIELD_LABEL_TA, " +
            "FIELD_TYPE, DISPLAY_ORDER, CREATED_BY, CREATED_DATE, UPDATED_BY, UPDATED_DATE " +
            "FROM BLOOMBUDDY_DAILY_CASH_BOOK_FIELD_CONFIG " +
            "WHERE GROUP_ID = ? ORDER BY FIELD_TYPE ASC, DISPLAY_ORDER ASC";

    private static final String FIND_BY_GROUP_AND_TYPE_SQL =
            "SELECT FIELD_CONFIG_ID, CLIENT_ID, GROUP_ID, CLIENT_USERNAME, FIELD_LABEL, FIELD_LABEL_TA, " +
            "FIELD_TYPE, DISPLAY_ORDER, CREATED_BY, CREATED_DATE, UPDATED_BY, UPDATED_DATE " +
            "FROM BLOOMBUDDY_DAILY_CASH_BOOK_FIELD_CONFIG " +
            "WHERE GROUP_ID = ? AND FIELD_TYPE = ? ORDER BY DISPLAY_ORDER ASC";

    private static final String FIND_BY_ID_AND_GROUP_SQL =
            "SELECT FIELD_CONFIG_ID, CLIENT_ID, GROUP_ID, CLIENT_USERNAME, FIELD_LABEL, FIELD_LABEL_TA, " +
            "FIELD_TYPE, DISPLAY_ORDER, CREATED_BY, CREATED_DATE, UPDATED_BY, UPDATED_DATE " +
            "FROM BLOOMBUDDY_DAILY_CASH_BOOK_FIELD_CONFIG " +
            "WHERE FIELD_CONFIG_ID = ? AND GROUP_ID = ?";

    private static final String FIND_IDS_BY_GROUP_AND_TYPE_SQL =
            "SELECT FIELD_CONFIG_ID FROM BLOOMBUDDY_DAILY_CASH_BOOK_FIELD_CONFIG " +
            "WHERE GROUP_ID = ? AND FIELD_TYPE = ?";

    private static final String COUNT_BY_GROUP_AND_TYPE_SQL =
            "SELECT COUNT(*) FROM BLOOMBUDDY_DAILY_CASH_BOOK_FIELD_CONFIG " +
            "WHERE GROUP_ID = ? AND FIELD_TYPE = ?";

    private static final String COUNT_BY_GROUP_AND_TYPE_AND_LABEL_SQL =
            "SELECT COUNT(*) FROM BLOOMBUDDY_DAILY_CASH_BOOK_FIELD_CONFIG " +
            "WHERE GROUP_ID = ? AND FIELD_TYPE = ? AND LOWER(FIELD_LABEL) = LOWER(?)";

    private static final String MAX_DISPLAY_ORDER_SQL =
            "SELECT COALESCE(MAX(DISPLAY_ORDER), 0) FROM BLOOMBUDDY_DAILY_CASH_BOOK_FIELD_CONFIG " +
            "WHERE GROUP_ID = ? AND FIELD_TYPE = ?";

    private static final String MANUAL_VALUE_ROWS_SQL =
            "SELECT BOOK_DATE, MANUAL_DEBIT_VALUES, MANUAL_CREDIT_VALUES " +
            "FROM BLOOMBUDDY_DAILY_CASH_BOOK " +
            "WHERE GROUP_ID = ? AND (MANUAL_DEBIT_VALUES IS NOT NULL OR MANUAL_CREDIT_VALUES IS NOT NULL)";

    private static final String INSERT_SQL =
            "INSERT INTO BLOOMBUDDY_DAILY_CASH_BOOK_FIELD_CONFIG " +
            "(CLIENT_ID, GROUP_ID, CLIENT_USERNAME, FIELD_LABEL, FIELD_LABEL_TA, FIELD_TYPE, DISPLAY_ORDER, " +
            "CREATED_BY, CREATED_DATE, UPDATED_BY, UPDATED_DATE) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String UPDATE_SQL =
            "UPDATE BLOOMBUDDY_DAILY_CASH_BOOK_FIELD_CONFIG " +
            "SET FIELD_LABEL = ?, FIELD_LABEL_TA = ?, UPDATED_BY = ?, UPDATED_DATE = ? " +
            "WHERE FIELD_CONFIG_ID = ? AND GROUP_ID = ?";

    private static final String DELETE_SQL =
            "DELETE FROM BLOOMBUDDY_DAILY_CASH_BOOK_FIELD_CONFIG " +
            "WHERE FIELD_CONFIG_ID = ? AND GROUP_ID = ?";

    private static final String UPDATE_DISPLAY_ORDER_SQL =
            "UPDATE BLOOMBUDDY_DAILY_CASH_BOOK_FIELD_CONFIG SET DISPLAY_ORDER = ? " +
            "WHERE FIELD_CONFIG_ID = ? AND GROUP_ID = ?";

    private final DataSource dataSource;

    public CashBookFieldConfigDaoImpl(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<CashBookFieldConfig> findByGroupId(Long groupId) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(FIND_BY_GROUP_SQL)) {
            ps.setLong(1, groupId);
            try (ResultSet rs = ps.executeQuery()) {
                List<CashBookFieldConfig> rows = new ArrayList<>();
                while (rs.next()) {
                    rows.add(mapRow(rs));
                }
                return rows;
            }
        } catch (SQLException e) {
            logger.error("CashBookFieldConfig findByGroupId: SQL exception", e);
            throw new RuntimeException("Failed to load field configuration", e);
        }
    }

    @Override
    public List<CashBookFieldConfig> findByGroupIdAndType(Long groupId, String fieldType) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(FIND_BY_GROUP_AND_TYPE_SQL)) {
            ps.setLong(1, groupId);
            ps.setString(2, fieldType);
            try (ResultSet rs = ps.executeQuery()) {
                List<CashBookFieldConfig> rows = new ArrayList<>();
                while (rs.next()) {
                    rows.add(mapRow(rs));
                }
                return rows;
            }
        } catch (SQLException e) {
            logger.error("CashBookFieldConfig findByGroupIdAndType: SQL exception", e);
            throw new RuntimeException("Failed to load field configuration", e);
        }
    }

    @Override
    public CashBookFieldConfig findByIdAndGroupId(Long fieldConfigId, Long groupId) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(FIND_BY_ID_AND_GROUP_SQL)) {
            ps.setLong(1, fieldConfigId);
            ps.setLong(2, groupId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        } catch (SQLException e) {
            logger.error("CashBookFieldConfig findByIdAndGroupId: SQL exception", e);
            throw new RuntimeException("Failed to load field configuration", e);
        }
        return null;
    }

    @Override
    public CashBookFieldConfig findByIdAndGroupId(Long fieldConfigId, Long groupId, Connection conn) {
        try (PreparedStatement ps = conn.prepareStatement(FIND_BY_ID_AND_GROUP_SQL)) {
            ps.setLong(1, fieldConfigId);
            ps.setLong(2, groupId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        } catch (SQLException e) {
            logger.error("CashBookFieldConfig findByIdAndGroupId (conn): SQL exception", e);
            throw new RuntimeException("Failed to load field configuration", e);
        }
        return null;
    }

    @Override
    public List<Long> findIdsByGroupIdAndType(Long groupId, String fieldType) {
        List<Long> ids = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(FIND_IDS_BY_GROUP_AND_TYPE_SQL)) {
            ps.setLong(1, groupId);
            ps.setString(2, fieldType);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getLong("FIELD_CONFIG_ID"));
                }
            }
        } catch (SQLException e) {
            logger.error("CashBookFieldConfig findIdsByGroupIdAndType: SQL exception", e);
            throw new RuntimeException("Failed to load field configuration", e);
        }
        return ids;
    }

    @Override
    public int countByGroupIdAndType(Long groupId, String fieldType) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(COUNT_BY_GROUP_AND_TYPE_SQL)) {
            ps.setLong(1, groupId);
            ps.setString(2, fieldType);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        } catch (SQLException e) {
            logger.error("CashBookFieldConfig countByGroupIdAndType: SQL exception", e);
            throw new RuntimeException("Failed to load field configuration", e);
        }
        return 0;
    }

    @Override
    public int countByGroupIdAndTypeAndLabel(Long groupId, String fieldType, String label) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(COUNT_BY_GROUP_AND_TYPE_AND_LABEL_SQL)) {
            ps.setLong(1, groupId);
            ps.setString(2, fieldType);
            ps.setString(3, label);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        } catch (SQLException e) {
            logger.error("CashBookFieldConfig countByGroupIdAndTypeAndLabel: SQL exception", e);
            throw new RuntimeException("Failed to load field configuration", e);
        }
        return 0;
    }

    @Override
    public Integer maxDisplayOrder(Long groupId, String fieldType) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(MAX_DISPLAY_ORDER_SQL)) {
            ps.setLong(1, groupId);
            ps.setString(2, fieldType);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        } catch (SQLException e) {
            logger.error("CashBookFieldConfig maxDisplayOrder: SQL exception", e);
            throw new RuntimeException("Failed to load field configuration", e);
        }
        return null;
    }

    @Override
    public List<Map<String, Object>> findManualValueRowsByGroup(Long groupId) {
        try (Connection conn = dataSource.getConnection()) {
            return findManualValueRowsByGroup(groupId, conn);
        } catch (SQLException e) {
            logger.error("CashBookFieldConfig findManualValueRowsByGroup: SQL exception", e);
            throw new RuntimeException("Failed to scan saved cash book values", e);
        }
    }

    @Override
    public List<Map<String, Object>> findManualValueRowsByGroup(Long groupId, Connection conn) {
        List<Map<String, Object>> rows = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(MANUAL_VALUE_ROWS_SQL)) {
            ps.setLong(1, groupId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("bookDate", rs.getDate("BOOK_DATE").toLocalDate());
                    row.put("manualDebitValues", rs.getString("MANUAL_DEBIT_VALUES"));
                    row.put("manualCreditValues", rs.getString("MANUAL_CREDIT_VALUES"));
                    rows.add(row);
                }
            }
        } catch (SQLException e) {
            logger.error("CashBookFieldConfig findManualValueRowsByGroup (conn): SQL exception", e);
            throw new RuntimeException("Failed to scan saved cash book values", e);
        }
        return rows;
    }

    @Override
    public Long insert(CashBookFieldConfig config, Connection conn) {
        try (PreparedStatement ps = conn.prepareStatement(INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, config.getClientId());
            ps.setLong(2, config.getGroupId());
            ps.setString(3, config.getClientUsername());
            ps.setString(4, config.getFieldLabel());
            ps.setString(5, config.getFieldLabelTa());
            ps.setString(6, config.getFieldType());
            ps.setInt(7, config.getDisplayOrder());
            ps.setString(8, config.getCreatedBy());
            ps.setTimestamp(9, java.sql.Timestamp.valueOf(config.getCreatedDate()));
            ps.setString(10, config.getUpdatedBy() != null ? config.getUpdatedBy() : config.getCreatedBy());
            ps.setTimestamp(11, java.sql.Timestamp.valueOf(config.getUpdatedDate() != null ? config.getUpdatedDate() : config.getCreatedDate()));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        } catch (SQLException e) {
            logger.error("CashBookFieldConfig insert: SQL exception", e);
            throw new RuntimeException("Failed to save field configuration", e);
        }
        throw new RuntimeException("Failed to save field configuration");
    }

    @Override
    public int update(CashBookFieldConfig config, Connection conn) {
        try (PreparedStatement ps = conn.prepareStatement(UPDATE_SQL)) {
            ps.setString(1, config.getFieldLabel());
            ps.setString(2, config.getFieldLabelTa());
            ps.setString(3, config.getUpdatedBy());
            ps.setTimestamp(4, java.sql.Timestamp.valueOf(config.getUpdatedDate()));
            ps.setLong(5, config.getFieldConfigId());
            ps.setLong(6, config.getGroupId());
            return ps.executeUpdate();
        } catch (SQLException e) {
            logger.error("CashBookFieldConfig update: SQL exception", e);
            throw new RuntimeException("Failed to update field configuration", e);
        }
    }

    @Override
    public int deleteByIdAndGroupId(Long fieldConfigId, Long groupId, Connection conn) {
        try (PreparedStatement ps = conn.prepareStatement(DELETE_SQL)) {
            ps.setLong(1, fieldConfigId);
            ps.setLong(2, groupId);
            return ps.executeUpdate();
        } catch (SQLException e) {
            logger.error("CashBookFieldConfig deleteByIdAndGroupId: SQL exception", e);
            throw new RuntimeException("Failed to delete field configuration", e);
        }
    }

    @Override
    public void updateDisplayOrder(Long fieldConfigId, Long groupId, int displayOrder, Connection conn) {
        try (PreparedStatement ps = conn.prepareStatement(UPDATE_DISPLAY_ORDER_SQL)) {
            ps.setInt(1, displayOrder);
            ps.setLong(2, fieldConfigId);
            ps.setLong(3, groupId);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.error("CashBookFieldConfig updateDisplayOrder: SQL exception", e);
            throw new RuntimeException("Failed to reorder field configuration", e);
        }
    }

    private CashBookFieldConfig mapRow(ResultSet rs) throws SQLException {
        CashBookFieldConfig config = new CashBookFieldConfig();
        config.setFieldConfigId(rs.getLong("FIELD_CONFIG_ID"));
        config.setClientId(rs.getLong("CLIENT_ID"));
        config.setGroupId(rs.getLong("GROUP_ID"));
        config.setClientUsername(rs.getString("CLIENT_USERNAME"));
        config.setFieldLabel(rs.getString("FIELD_LABEL"));
        config.setFieldLabelTa(rs.getString("FIELD_LABEL_TA"));
        config.setFieldType(rs.getString("FIELD_TYPE"));
        config.setDisplayOrder(rs.getInt("DISPLAY_ORDER"));
        config.setCreatedBy(rs.getString("CREATED_BY"));
        java.sql.Timestamp created = rs.getTimestamp("CREATED_DATE");
        config.setCreatedDate(created != null ? created.toLocalDateTime() : null);
        config.setUpdatedBy(rs.getString("UPDATED_BY"));
        java.sql.Timestamp updated = rs.getTimestamp("UPDATED_DATE");
        config.setUpdatedDate(updated != null ? updated.toLocalDateTime() : SalesUtil.now());
        return config;
    }
}
