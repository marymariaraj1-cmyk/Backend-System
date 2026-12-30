package com.billing.dao.impl;

import com.billing.entity.ClientMaster;
import com.billing.dao.ClientMasterDao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

@Repository
public class ClientMasterDaoImpl implements ClientMasterDao {

    private static final Logger logger = LoggerFactory.getLogger(ClientMasterDaoImpl.class);

    private final DataSource dataSource;

    @Autowired
    public ClientMasterDaoImpl(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    private static final String SELECT_COLUMNS =
            "c.CLIENT_ID, c.GROUP_ID, c.CLIENT_USERNAME, c.CLIENT_PASSWORD, c.CLIENT_SHOP_NAME, "
            + "c.CLIENT_SHOP_ADDRESS, c.CLIENT_CONTACT_NO, c.CLIENT_MAIL_ID, g.GROUP_NAME";

    private static final String INSERT_SQL =
            "INSERT INTO BLOOMBUDDY_CLIENT_MASTER "
            + "(GROUP_ID, CLIENT_USERNAME, CLIENT_PASSWORD, CLIENT_SHOP_NAME, CLIENT_SHOP_ADDRESS, "
            + "CLIENT_CONTACT_NO, CLIENT_MAIL_ID, CREATED_BY, UPDATED_BY) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String SELECT_BY_ID_SQL =
            "SELECT " + SELECT_COLUMNS + " FROM BLOOMBUDDY_CLIENT_MASTER c "
            + "LEFT JOIN BLOOMBUDDY_GROUP_MASTER g ON g.GROUP_ID = c.GROUP_ID WHERE c.CLIENT_ID = ?";

    private static final String SELECT_BY_USERNAME_SQL =
            "SELECT " + SELECT_COLUMNS + " FROM BLOOMBUDDY_CLIENT_MASTER c "
            + "LEFT JOIN BLOOMBUDDY_GROUP_MASTER g ON g.GROUP_ID = c.GROUP_ID WHERE c.CLIENT_USERNAME = ?";

    private static final String SELECT_ALL_SQL =
            "SELECT " + SELECT_COLUMNS + " FROM BLOOMBUDDY_CLIENT_MASTER c "
            + "LEFT JOIN BLOOMBUDDY_GROUP_MASTER g ON g.GROUP_ID = c.GROUP_ID ORDER BY c.CLIENT_SHOP_NAME";

    private static final String UPDATE_SQL =
            "UPDATE BLOOMBUDDY_CLIENT_MASTER SET GROUP_ID = ?, CLIENT_USERNAME = ?, CLIENT_PASSWORD = ?, "
            + "CLIENT_SHOP_NAME = ?, CLIENT_SHOP_ADDRESS = ?, CLIENT_CONTACT_NO = ?, CLIENT_MAIL_ID = ?, "
            + "UPDATED_BY = ?, CREATED_DATE = CREATED_DATE WHERE CLIENT_ID = ?";

    private static final String DELETE_SQL =
            "DELETE FROM BLOOMBUDDY_CLIENT_MASTER WHERE CLIENT_ID=?";

    /**
     * Username rename cascade (R8). Every update also stamps UPDATED_BY and keeps
     * CREATED_DATE pinned, because the audit column has ON UPDATE CURRENT_TIMESTAMP.
     */
    private static final String[] CASCADING_UPDATE_SQL = {
            "UPDATE BLOOMBUDDY_FARMER_MASTER SET CLIENT_USERNAME = ?, UPDATED_BY = ?, CREATED_DATE = CREATED_DATE WHERE CLIENT_ID = ?",
            "UPDATE BLOOMBUDDY_BUYER_MASTER SET CLIENT_USERNAME = ?, UPDATED_BY = ?, CREATED_DATE = CREATED_DATE WHERE CLIENT_ID = ?",
            "UPDATE BLOOMBUDDY_FLOWER_MASTER SET CLIENT_USERNAME = ?, UPDATED_BY = ?, CREATED_DATE = CREATED_DATE WHERE CLIENT_ID = ?",
            "UPDATE BLOOMBUDDY_SALES SET CLIENT_USERNAME = ?, UPDATED_BY = ?, CREATED_DATE = CREATED_DATE WHERE CLIENT_ID = ?",
            "UPDATE BLOOMBUDDY_FARMER_LEDGER SET CLIENT_USERNAME = ?, UPDATED_BY = ?, CREATED_DATE = CREATED_DATE WHERE CLIENT_ID = ?",
            "UPDATE BLOOMBUDDY_BUYER_LEDGER SET CLIENT_USERNAME = ?, UPDATED_BY = ?, CREATED_DATE = CREATED_DATE WHERE CLIENT_ID = ?",
            "UPDATE BLOOMBUDDY_FARMER_TRANSACTION SET CLIENT_USERNAME = ?, UPDATED_BY = ?, CREATED_DATE = CREATED_DATE WHERE CLIENT_ID = ?",
            "UPDATE BLOOMBUDDY_BUYER_TRANSACTION SET CLIENT_USERNAME = ?, UPDATED_BY = ?, CREATED_DATE = CREATED_DATE WHERE CLIENT_ID = ?",
            "UPDATE BLOOMBUDDY_CLIENT_SLOT_SEQUENCE SET CLIENT_USERNAME = ?, UPDATED_BY = ?, CREATED_DATE = CREATED_DATE WHERE CLIENT_ID = ?",
            "UPDATE BLOOMBUDDY_CLIENT_REPORT SET CLIENT_USERNAME = ?, UPDATED_BY = ?, CREATED_DATE = CREATED_DATE WHERE CLIENT_ID = ?",
            "UPDATE BLOOMBUDDY_PRINT_CUSTOMIZATION SET CLIENT_USERNAME = ?, UPDATED_BY = ?, CREATED_DATE = CREATED_DATE WHERE CLIENT_ID = ?"
    };

    /**
     * Every group-scoped table except CLIENT_MASTER, keyed by the creator.
     */
    private static final String[] GROUP_SCOPED_TABLES = {
            "BLOOMBUDDY_BAG_COUNT_CONFIG",
            "BLOOMBUDDY_BUYER_LEDGER",
            "BLOOMBUDDY_BUYER_MASTER",
            "BLOOMBUDDY_BUYER_OPENING_BALANCE",
            "BLOOMBUDDY_BUYER_TRANSACTION",
            "BLOOMBUDDY_CLIENT_ENTITY_SEQUENCE",
            "BLOOMBUDDY_CLIENT_REPORT",
            "BLOOMBUDDY_CLIENT_SLOT_SEQUENCE",
            "BLOOMBUDDY_DAILY_CASH_BOOK",
            "BLOOMBUDDY_DAILY_CASH_BOOK_DETAIL",
            "BLOOMBUDDY_DAILY_CASH_BOOK_FIELD_CONFIG",
            "BLOOMBUDDY_FARMER_COMMISSION_PERCENTAGE",
            "BLOOMBUDDY_FARMER_LEDGER",
            "BLOOMBUDDY_FARMER_MASTER",
            "BLOOMBUDDY_FARMER_OPENING_BALANCE",
            "BLOOMBUDDY_FARMER_TRANSACTION",
            "BLOOMBUDDY_FLOWER_MASTER",
            "BLOOMBUDDY_FLOWER_PRICE_CONFIG",
            "BLOOMBUDDY_PRINT_CUSTOMIZATION",
            "BLOOMBUDDY_SALES",
            "BLOOMBUDDY_SALES_TOTALSUMMARY"
    };

    private static final String HAS_GROUP_SCOPED_DATA_SQL = buildHasDataSql();

    private static String buildHasDataSql() {
        StringBuilder sql = new StringBuilder("SELECT (");
        for (int i = 0; i < GROUP_SCOPED_TABLES.length; i++) {
            if (i > 0) {
                sql.append(" OR ");
            }
            sql.append("EXISTS(SELECT 1 FROM ").append(GROUP_SCOPED_TABLES[i]).append(" WHERE CLIENT_ID = ?)");
        }
        sql.append(") AS HAS_DATA");
        return sql.toString();
    }

    @Override
    public ClientMaster save(ClientMaster clientMaster, String actorUsername) {
        logger.info("save: clientUsername={}", clientMaster.getClientUsername());
        if (clientMaster.getClientId() == null) {
            return insert(clientMaster, actorUsername);
        } else {
            return updateWithCascade(clientMaster, actorUsername);
        }
    }

    private ClientMaster insert(ClientMaster clientMaster, String actorUsername) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(INSERT_SQL, new String[]{"CLIENT_ID"})) {
            ps.setLong(1, clientMaster.getGroupId());
            ps.setString(2, clientMaster.getClientUsername());
            ps.setString(3, clientMaster.getClientPassword());
            ps.setString(4, clientMaster.getClientShopName());
            ps.setString(5, clientMaster.getClientShopAddress());
            ps.setString(6, clientMaster.getClientContactNo());
            ps.setString(7, clientMaster.getClientMailId());
            ps.setString(8, actorUsername);
            ps.setString(9, actorUsername);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    clientMaster.setClientId(keys.getLong(1));
                }
            }
            logger.info("insert: clientId={}, groupId={}", clientMaster.getClientId(), clientMaster.getGroupId());
        } catch (SQLException e) {
            logger.error("insert: SQL exception", e);
            throw new RuntimeException("Failed to save client", e);
        }
        return clientMaster;
    }

    private ClientMaster updateWithCascade(ClientMaster clientMaster, String actorUsername) {
        Connection conn = null;
        try {
            conn = dataSource.getConnection();
            conn.setAutoCommit(false);

            String oldUsername = null;
            try (PreparedStatement ps = conn.prepareStatement(SELECT_BY_ID_SQL)) {
                ps.setLong(1, clientMaster.getClientId());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        oldUsername = rs.getString("CLIENT_USERNAME");
                    }
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(UPDATE_SQL)) {
                ps.setLong(1, clientMaster.getGroupId());
                ps.setString(2, clientMaster.getClientUsername());
                ps.setString(3, clientMaster.getClientPassword());
                ps.setString(4, clientMaster.getClientShopName());
                ps.setString(5, clientMaster.getClientShopAddress());
                ps.setString(6, clientMaster.getClientContactNo());
                ps.setString(7, clientMaster.getClientMailId());
                ps.setString(8, actorUsername);
                ps.setLong(9, clientMaster.getClientId());
                int rows = ps.executeUpdate();
                if (rows == 0) {
                    throw new IllegalStateException("Client not found");
                }
            }

            if (oldUsername != null && !oldUsername.equals(clientMaster.getClientUsername())) {
                logger.info("updateWithCascade: username changed from '{}' to '{}', cascading to dependent tables",
                        oldUsername, clientMaster.getClientUsername());
                String newUsername = clientMaster.getClientUsername();
                Long clientId = clientMaster.getClientId();
                for (String sql : CASCADING_UPDATE_SQL) {
                    try (PreparedStatement ps = conn.prepareStatement(sql)) {
                        ps.setString(1, newUsername);
                        ps.setString(2, actorUsername);
                        ps.setLong(3, clientId);
                        int rows = ps.executeUpdate();
                        logger.debug("updateWithCascade: {} rows updated in {}", rows,
                                sql.substring(sql.indexOf("UPDATE ") + 7, sql.indexOf(" SET ")));
                    }
                }
            }

            conn.commit();
            logger.info("updateWithCascade: committed for clientId={}", clientMaster.getClientId());
        } catch (SQLException e) {
            logger.error("updateWithCascade: SQL exception, rolling back", e);
            if (conn != null) {
                try { conn.rollback(); } catch (Exception ex) { logger.error("updateWithCascade: rollback failed", ex); }
            }
            throw new RuntimeException("Failed to update client", e);
        } finally {
            if (conn != null) {
                try { conn.close(); } catch (Exception ex) { logger.error("updateWithCascade: close failed", ex); }
            }
        }
        return clientMaster;
    }

    @Override
    public ClientMaster findById(Long clientId) {
        logger.info("findById: clientId={}", clientId);
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_BY_ID_SQL)) {
            ps.setLong(1, clientId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        } catch (SQLException e) {
            logger.error("findById: SQL exception", e);
            throw new RuntimeException("Failed to find client", e);
        }
        return null;
    }

    @Override
    public ClientMaster findByUsername(String username) {
        logger.info("findByUsername: username={}", username);
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_BY_USERNAME_SQL)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        } catch (SQLException e) {
            logger.error("findByUsername: SQL exception", e);
            throw new RuntimeException("Failed to find client by username", e);
        }
        return null;
    }

    @Override
    public List<ClientMaster> findAll() {
        logger.info("findAll");
        List<ClientMaster> list = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_ALL_SQL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            logger.error("findAll: SQL exception", e);
            throw new RuntimeException("Failed to find all clients", e);
        }
        logger.info("findAll: count={}", list.size());
        return list;
    }

    @Override
    public void deleteById(Long clientId) {
        logger.info("deleteById: clientId={}", clientId);
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(DELETE_SQL)) {
            ps.setLong(1, clientId);
            int rows = ps.executeUpdate();
            logger.info("deleteById: rowsAffected={}", rows);
        } catch (SQLException e) {
            logger.error("deleteById: SQL exception", e);
            throw new RuntimeException("Failed to delete client", e);
        }
    }

    @Override
    public boolean existsByUsername(String username) {
        return findByUsername(username) != null;
    }

    @Override
    public boolean hasGroupScopedData(Long clientId) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(HAS_GROUP_SCOPED_DATA_SQL)) {
            for (int i = 0; i < GROUP_SCOPED_TABLES.length; i++) {
                ps.setLong(i + 1, clientId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getBoolean("HAS_DATA");
            }
        } catch (SQLException e) {
            logger.error("hasGroupScopedData: SQL exception", e);
            throw new RuntimeException("Failed to check client data", e);
        }
    }

    private ClientMaster mapRow(ResultSet rs) throws SQLException {
        ClientMaster c = new ClientMaster();
        c.setClientId(rs.getLong("CLIENT_ID"));
        c.setGroupId(rs.getLong("GROUP_ID"));
        c.setGroupName(rs.getString("GROUP_NAME"));
        c.setClientUsername(rs.getString("CLIENT_USERNAME"));
        c.setClientPassword(rs.getString("CLIENT_PASSWORD"));
        c.setClientShopName(rs.getString("CLIENT_SHOP_NAME"));
        c.setClientShopAddress(rs.getString("CLIENT_SHOP_ADDRESS"));
        c.setClientContactNo(rs.getString("CLIENT_CONTACT_NO"));
        c.setClientMailId(rs.getString("CLIENT_MAIL_ID"));
        return c;
    }
}
