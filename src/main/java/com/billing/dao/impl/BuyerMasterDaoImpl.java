package com.billing.dao.impl;

import com.billing.dao.BuyerMasterDao;
import com.billing.dao.ClientEntitySequenceDao;
import com.billing.entity.BuyerMaster;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

@Repository
public class BuyerMasterDaoImpl implements BuyerMasterDao {

    private static final Logger logger = LoggerFactory.getLogger(BuyerMasterDaoImpl.class);

    private final DataSource dataSource;
    private final ClientEntitySequenceDao clientEntitySequenceDao;

    @Autowired
    public BuyerMasterDaoImpl(DataSource dataSource, ClientEntitySequenceDao clientEntitySequenceDao) {
        this.dataSource = dataSource;
        this.clientEntitySequenceDao = clientEntitySequenceDao;
    }

    private static final String INSERT_SQL =
            "INSERT INTO BLOOMBUDDY_BUYER_MASTER (BUYER_ID, CLIENT_ID, CLIENT_USERNAME, GROUP_ID, BUYER_NAME, BUYER_CONTACT_NO, BUYER_ADDRESS) VALUES (?, ?, ?, ?, ?, ?, ?)";

    private static final String UPDATE_SQL =
            "UPDATE BLOOMBUDDY_BUYER_MASTER SET BUYER_NAME = ?, BUYER_CONTACT_NO = ?, BUYER_ADDRESS = ? WHERE BUYER_ID = ? AND GROUP_ID = ?";

    private static final String SELECT_BY_ID_SQL =
            "SELECT BUYER_ID, CLIENT_ID, CLIENT_USERNAME, GROUP_ID, BUYER_NAME, BUYER_CONTACT_NO, BUYER_ADDRESS FROM BLOOMBUDDY_BUYER_MASTER WHERE BUYER_ID = ?";

    private static final String SELECT_BY_GROUP_SQL =
            "SELECT BUYER_ID, CLIENT_ID, CLIENT_USERNAME, GROUP_ID, BUYER_NAME, BUYER_CONTACT_NO, BUYER_ADDRESS FROM BLOOMBUDDY_BUYER_MASTER WHERE GROUP_ID = ? ORDER BY BUYER_NAME";

    private static final String CHECK_DUPLICATE_SQL =
            "SELECT COUNT(*) FROM BLOOMBUDDY_BUYER_MASTER WHERE GROUP_ID = ? AND BUYER_NAME = ?";

    private static final String CHECK_DUPLICATE_EXCLUDE_ID_SQL =
            "SELECT COUNT(*) FROM BLOOMBUDDY_BUYER_MASTER WHERE GROUP_ID = ? AND BUYER_NAME = ? AND BUYER_ID != ?";

    private static final String DELETE_SQL =
            "DELETE FROM BLOOMBUDDY_BUYER_MASTER WHERE BUYER_ID = ? AND GROUP_ID = ?";

    private static final String SELECT_NAME_BY_ID_SQL =
            "SELECT BUYER_NAME FROM BLOOMBUDDY_BUYER_MASTER WHERE BUYER_ID = ? AND GROUP_ID = ?";

    private static final String CASCADE_BUYER_NAME_LEDGER_SQL =
            "UPDATE BLOOMBUDDY_BUYER_LEDGER SET BUYER_NAME = ? WHERE BUYER_ID = ? AND GROUP_ID = ?";

    private static final String CASCADE_BUYER_NAME_TXN_SQL =
            "UPDATE BLOOMBUDDY_BUYER_TRANSACTION SET BUYER_NAME = ? WHERE BUYER_ID = ? AND GROUP_ID = ?";

    @Override
    public BuyerMaster save(BuyerMaster buyerMaster) {
        logger.info("save: buyerName={}, clientId={}, groupId={}, buyerId={}", buyerMaster.getBuyerName(), buyerMaster.getClientId(), buyerMaster.getGroupId(), buyerMaster.getBuyerId());
        Connection conn = null;
        try {
            conn = dataSource.getConnection();
            conn.setAutoCommit(false);

            if (buyerMaster.getBuyerId() != null && !buyerMaster.getBuyerId().isEmpty()) {
                String oldName = null;
                try (PreparedStatement ps = conn.prepareStatement(SELECT_NAME_BY_ID_SQL)) {
                    ps.setString(1, buyerMaster.getBuyerId());
                    ps.setLong(2, buyerMaster.getGroupId());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            oldName = rs.getString("BUYER_NAME");
                        }
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(UPDATE_SQL)) {
                    ps.setString(1, buyerMaster.getBuyerName());
                    ps.setString(2, buyerMaster.getBuyerContactNo());
                    ps.setString(3, buyerMaster.getBuyerAddress());
                    ps.setString(4, buyerMaster.getBuyerId());
                    ps.setLong(5, buyerMaster.getGroupId());
                    ps.executeUpdate();
                }

                if (oldName != null && !oldName.equals(buyerMaster.getBuyerName())) {
                    logger.info("save: buyer name changed from '{}' to '{}', cascading", oldName, buyerMaster.getBuyerName());
                    String newName = buyerMaster.getBuyerName();
                    String buyerId = buyerMaster.getBuyerId();
                    Long groupId = buyerMaster.getGroupId();

                    String[] cascadeSqls = {CASCADE_BUYER_NAME_LEDGER_SQL, CASCADE_BUYER_NAME_TXN_SQL};
                    for (String sql : cascadeSqls) {
                        try (PreparedStatement ps = conn.prepareStatement(sql)) {
                            ps.setString(1, newName);
                            ps.setString(2, buyerId);
                            ps.setLong(3, groupId);
                            int rows = ps.executeUpdate();
                            logger.debug("save: cascaded buyer name to {} rows", rows);
                        }
                    }
                }

                logger.info("save: buyer updated, buyerId={}", buyerMaster.getBuyerId());
            } else {
                String newBuyerId = generateNextBuyerId(conn, buyerMaster.getClientId(), buyerMaster.getClientUsername(), buyerMaster.getGroupId());
                buyerMaster.setBuyerId(newBuyerId);
                try (PreparedStatement ps = conn.prepareStatement(INSERT_SQL)) {
                    ps.setString(1, newBuyerId);
                    ps.setLong(2, buyerMaster.getClientId());
                    ps.setString(3, buyerMaster.getClientUsername());
                    ps.setLong(4, buyerMaster.getGroupId());
                    ps.setString(5, buyerMaster.getBuyerName());
                    ps.setString(6, buyerMaster.getBuyerContactNo());
                    ps.setString(7, buyerMaster.getBuyerAddress());
                    ps.executeUpdate();
                    logger.info("save: buyer inserted successfully, buyerId={}", newBuyerId);
                }
            }

            conn.commit();
        } catch (SQLException e) {
            logger.error("save: SQL exception, rolling back", e);
            if (conn != null) {
                try { conn.rollback(); } catch (Exception ex) { logger.error("save: rollback failed", ex); }
            }
            throw new RuntimeException("Failed to save buyer", e);
        } finally {
            if (conn != null) {
                try { conn.close(); } catch (Exception ex) { logger.error("save: close failed", ex); }
            }
        }
        return buyerMaster;
    }

    private String generateNextBuyerId(Connection conn, Long clientId, String clientUsername, Long groupId) throws SQLException {
        int seqNo = clientEntitySequenceDao.nextSeqNumber(clientId, clientUsername, groupId, "Buyer", conn);
        return clientUsername + "Buyer" + seqNo;
    }

    @Override
    public BuyerMaster findById(String buyerId) {
        logger.info("findById: buyerId={}", buyerId);
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_BY_ID_SQL)) {
            ps.setString(1, buyerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        } catch (SQLException e) {
            logger.error("findById: SQL exception", e);
            throw new RuntimeException("Failed to find buyer", e);
        }
        return null;
    }

    @Override
    public List<BuyerMaster> findByGroupId(Long groupId) {
        logger.info("findByGroupId: groupId={}", groupId);
        List<BuyerMaster> list = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_BY_GROUP_SQL)) {
            ps.setLong(1, groupId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            logger.error("findByGroupId: SQL exception", e);
            throw new RuntimeException("Failed to find buyers by group", e);
        }
        logger.info("findByGroupId: count={}", list.size());
        return list;
    }

    @Override
    public boolean existsByGroupIdAndBuyerName(Long groupId, String buyerName) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(CHECK_DUPLICATE_SQL)) {
            ps.setLong(1, groupId);
            ps.setString(2, buyerName);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
            }
        } catch (SQLException e) {
            logger.error("existsByGroupIdAndBuyerName: SQL exception", e);
            throw new RuntimeException("Failed to check buyer duplicate", e);
        }
        return false;
    }

    @Override
    public boolean existsByGroupIdAndBuyerNameExcludingId(Long groupId, String buyerName, String buyerId) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(CHECK_DUPLICATE_EXCLUDE_ID_SQL)) {
            ps.setLong(1, groupId);
            ps.setString(2, buyerName);
            ps.setString(3, buyerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
            }
        } catch (SQLException e) {
            logger.error("existsByGroupIdAndBuyerNameExcludingId: SQL exception", e);
            throw new RuntimeException("Failed to check buyer duplicate excluding id", e);
        }
        return false;
    }

    @Override
    public void deleteById(String buyerId, Long groupId) {
        logger.info("deleteById: buyerId={}, groupId={}", buyerId, groupId);
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(DELETE_SQL)) {
            ps.setString(1, buyerId);
            ps.setLong(2, groupId);
            int rows = ps.executeUpdate();
            logger.info("deleteById: rowsAffected={}", rows);
        } catch (SQLException e) {
            logger.error("deleteById: SQL exception", e);
            throw new RuntimeException("Failed to delete buyer", e);
        }
    }

    @Override
    public List<String> findNamesByGroupId(Long groupId) {
        List<String> names = new ArrayList<>();
        String sql = "SELECT BUYER_NAME FROM BLOOMBUDDY_BUYER_MASTER WHERE GROUP_ID = ? ORDER BY BUYER_NAME";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, groupId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    names.add(rs.getString("BUYER_NAME"));
                }
            }
        } catch (SQLException e) {
            logger.error("findNamesByGroupId: SQL exception", e);
            throw new RuntimeException("Failed to fetch buyer names", e);
        }
        return names;
    }

    @Override
    public String findIdByNameAndGroupId(Long groupId, String buyerName) {
        String sql = "SELECT BUYER_ID FROM BLOOMBUDDY_BUYER_MASTER WHERE GROUP_ID = ? AND BUYER_NAME = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, groupId);
            ps.setString(2, buyerName);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("BUYER_ID");
                }
            }
        } catch (SQLException e) {
            logger.error("findIdByNameAndGroupId: SQL exception", e);
            throw new RuntimeException("Failed to fetch buyer ID by name", e);
        }
        return null;
    }

    private BuyerMaster mapRow(ResultSet rs) throws SQLException {
        BuyerMaster b = new BuyerMaster();
        b.setBuyerId(rs.getString("BUYER_ID"));
        b.setClientId(rs.getLong("CLIENT_ID"));
        b.setClientUsername(rs.getString("CLIENT_USERNAME"));
        b.setGroupId(rs.getLong("GROUP_ID"));
        b.setBuyerName(rs.getString("BUYER_NAME"));
        b.setBuyerContactNo(rs.getString("BUYER_CONTACT_NO"));
        b.setBuyerAddress(rs.getString("BUYER_ADDRESS"));
        return b;
    }
}
