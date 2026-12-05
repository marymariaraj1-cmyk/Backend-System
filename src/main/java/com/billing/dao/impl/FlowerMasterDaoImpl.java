package com.billing.dao.impl;

import com.billing.dao.ClientEntitySequenceDao;
import com.billing.dao.FlowerMasterDao;
import com.billing.entity.FlowerMaster;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

@Repository
public class FlowerMasterDaoImpl implements FlowerMasterDao {

    private static final Logger logger = LoggerFactory.getLogger(FlowerMasterDaoImpl.class);

    private final DataSource dataSource;
    private final ClientEntitySequenceDao clientEntitySequenceDao;

    @Autowired
    public FlowerMasterDaoImpl(DataSource dataSource, ClientEntitySequenceDao clientEntitySequenceDao) {
        this.dataSource = dataSource;
        this.clientEntitySequenceDao = clientEntitySequenceDao;
    }

    private static final String INSERT_SQL =
            "INSERT INTO BLOOMBUDDY_FLOWER_MASTER (FLOWER_ID, CLIENT_ID, CLIENT_USERNAME, GROUP_ID, FLOWER_NAME) VALUES (?, ?, ?, ?, ?)";

    private static final String UPDATE_SQL =
            "UPDATE BLOOMBUDDY_FLOWER_MASTER SET FLOWER_NAME = ? WHERE FLOWER_ID = ? AND GROUP_ID = ?";

    private static final String SELECT_BY_ID_SQL =
            "SELECT FLOWER_ID, CLIENT_ID, CLIENT_USERNAME, GROUP_ID, FLOWER_NAME FROM BLOOMBUDDY_FLOWER_MASTER WHERE FLOWER_ID = ?";

    private static final String SELECT_BY_GROUP_SQL =
            "SELECT FLOWER_ID, CLIENT_ID, CLIENT_USERNAME, GROUP_ID, FLOWER_NAME FROM BLOOMBUDDY_FLOWER_MASTER WHERE GROUP_ID = ? ORDER BY FLOWER_NAME";

    private static final String CHECK_DUPLICATE_SQL =
            "SELECT COUNT(*) FROM BLOOMBUDDY_FLOWER_MASTER WHERE GROUP_ID = ? AND FLOWER_NAME = ?";

    private static final String CHECK_DUPLICATE_EXCLUDE_ID_SQL =
            "SELECT COUNT(*) FROM BLOOMBUDDY_FLOWER_MASTER WHERE GROUP_ID = ? AND FLOWER_NAME = ? AND FLOWER_ID != ?";

    private static final String DELETE_SQL =
            "DELETE FROM BLOOMBUDDY_FLOWER_MASTER WHERE FLOWER_ID = ? AND GROUP_ID = ?";

    private static final String SELECT_NAME_BY_ID_SQL =
            "SELECT FLOWER_NAME FROM BLOOMBUDDY_FLOWER_MASTER WHERE FLOWER_ID = ? AND GROUP_ID = ?";

    private static final String CASCADE_FLOWER_NAME_SALES_SQL =
            "UPDATE BLOOMBUDDY_SALES SET FLOWER_TYPE = ? WHERE FLOWER_TYPE = ? AND GROUP_ID = ?";

    @Override
    public FlowerMaster save(FlowerMaster flowerMaster) {
        logger.info("save: flowerName={}, clientId={}, groupId={}, flowerId={}", flowerMaster.getFlowerName(), flowerMaster.getClientId(), flowerMaster.getGroupId(), flowerMaster.getFlowerId());
        Connection conn = null;
        try {
            conn = dataSource.getConnection();
            conn.setAutoCommit(false);

            if (flowerMaster.getFlowerId() != null && !flowerMaster.getFlowerId().isEmpty()) {
                String oldName = null;
                try (PreparedStatement ps = conn.prepareStatement(SELECT_NAME_BY_ID_SQL)) {
                    ps.setString(1, flowerMaster.getFlowerId());
                    ps.setLong(2, flowerMaster.getGroupId());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            oldName = rs.getString("FLOWER_NAME");
                        }
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(UPDATE_SQL)) {
                    ps.setString(1, flowerMaster.getFlowerName());
                    ps.setString(2, flowerMaster.getFlowerId());
                    ps.setLong(3, flowerMaster.getGroupId());
                    ps.executeUpdate();
                }

                if (oldName != null && !oldName.equals(flowerMaster.getFlowerName())) {
                    logger.info("save: flower name changed from '{}' to '{}', cascading", oldName, flowerMaster.getFlowerName());
                    try (PreparedStatement ps = conn.prepareStatement(CASCADE_FLOWER_NAME_SALES_SQL)) {
                        ps.setString(1, flowerMaster.getFlowerName());
                        ps.setString(2, oldName);
                        ps.setLong(3, flowerMaster.getGroupId());
                        int rows = ps.executeUpdate();
                        logger.debug("save: cascaded flower name to {} rows in SALES", rows);
                    }
                }

                logger.info("save: flower updated, flowerId={}", flowerMaster.getFlowerId());
            } else {
                String newFlowerId = generateNextFlowerId(conn, flowerMaster.getClientId(), flowerMaster.getClientUsername(), flowerMaster.getGroupId());
                flowerMaster.setFlowerId(newFlowerId);
                try (PreparedStatement ps = conn.prepareStatement(INSERT_SQL)) {
                    ps.setString(1, newFlowerId);
                    ps.setLong(2, flowerMaster.getClientId());
                    ps.setString(3, flowerMaster.getClientUsername());
                    ps.setLong(4, flowerMaster.getGroupId());
                    ps.setString(5, flowerMaster.getFlowerName());
                    ps.executeUpdate();
                    logger.info("save: flower inserted, flowerId={}", newFlowerId);
                }
            }

            conn.commit();
        } catch (SQLException e) {
            logger.error("save: SQL exception, rolling back", e);
            if (conn != null) {
                try { conn.rollback(); } catch (Exception ex) { logger.error("save: rollback failed", ex); }
            }
            throw new RuntimeException("Failed to save flower", e);
        } finally {
            if (conn != null) {
                try { conn.close(); } catch (Exception ex) { logger.error("save: close failed", ex); }
            }
        }
        return flowerMaster;
    }

    private String generateNextFlowerId(Connection conn, Long clientId, String clientUsername, Long groupId) throws SQLException {
        int seqNo = clientEntitySequenceDao.nextSeqNumber(clientId, clientUsername, groupId, "Flower", conn);
        return clientUsername + "Flower" + seqNo;
    }

    @Override
    public FlowerMaster findById(String flowerId) {
        logger.info("findById: flowerId={}", flowerId);
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_BY_ID_SQL)) {
            ps.setString(1, flowerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        } catch (SQLException e) {
            logger.error("findById: SQL exception", e);
            throw new RuntimeException("Failed to find flower", e);
        }
        return null;
    }

    @Override
    public List<FlowerMaster> findByGroupId(Long groupId) {
        logger.info("findByGroupId: groupId={}", groupId);
        List<FlowerMaster> list = new ArrayList<>();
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
            throw new RuntimeException("Failed to find flowers by group", e);
        }
        logger.info("findByGroupId: count={}", list.size());
        return list;
    }

    @Override
    public boolean existsByGroupIdAndFlowerName(Long groupId, String flowerName) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(CHECK_DUPLICATE_SQL)) {
            ps.setLong(1, groupId);
            ps.setString(2, flowerName);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
            }
        } catch (SQLException e) {
            logger.error("existsByGroupIdAndFlowerName: SQL exception", e);
            throw new RuntimeException("Failed to check flower duplicate", e);
        }
        return false;
    }

    @Override
    public boolean existsByGroupIdAndFlowerNameExcludingId(Long groupId, String flowerName, String flowerId) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(CHECK_DUPLICATE_EXCLUDE_ID_SQL)) {
            ps.setLong(1, groupId);
            ps.setString(2, flowerName);
            ps.setString(3, flowerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
            }
        } catch (SQLException e) {
            logger.error("existsByGroupIdAndFlowerNameExcludingId: SQL exception", e);
            throw new RuntimeException("Failed to check flower duplicate excluding id", e);
        }
        return false;
    }

    @Override
    public void deleteById(String flowerId, Long groupId) {
        logger.info("deleteById: flowerId={}, groupId={}", flowerId, groupId);
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(DELETE_SQL)) {
            ps.setString(1, flowerId);
            ps.setLong(2, groupId);
            int rows = ps.executeUpdate();
            logger.info("deleteById: rowsAffected={}", rows);
        } catch (SQLException e) {
            logger.error("deleteById: SQL exception", e);
            throw new RuntimeException("Failed to delete flower", e);
        }
    }

    @Override
    public List<String> findNamesByGroupId(Long groupId) {
        List<String> names = new ArrayList<>();
        String sql = "SELECT FLOWER_NAME FROM BLOOMBUDDY_FLOWER_MASTER WHERE GROUP_ID = ? ORDER BY FLOWER_NAME";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, groupId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    names.add(rs.getString("FLOWER_NAME"));
                }
            }
        } catch (SQLException e) {
            logger.error("findNamesByGroupId: SQL exception", e);
            throw new RuntimeException("Failed to fetch flower names", e);
        }
        return names;
    }

    @Override
    public String findIdByNameAndGroupId(Long groupId, String flowerName) {
        String sql = "SELECT FLOWER_ID FROM BLOOMBUDDY_FLOWER_MASTER WHERE GROUP_ID = ? AND FLOWER_NAME = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, groupId);
            ps.setString(2, flowerName);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("FLOWER_ID");
                }
            }
        } catch (SQLException e) {
            logger.error("findIdByNameAndGroupId: SQL exception", e);
            throw new RuntimeException("Failed to fetch flower ID by name", e);
        }
        return null;
    }

    private FlowerMaster mapRow(ResultSet rs) throws SQLException {
        FlowerMaster f = new FlowerMaster();
        f.setFlowerId(rs.getString("FLOWER_ID"));
        f.setClientId(rs.getLong("CLIENT_ID"));
        f.setClientUsername(rs.getString("CLIENT_USERNAME"));
        f.setGroupId(rs.getLong("GROUP_ID"));
        f.setFlowerName(rs.getString("FLOWER_NAME"));
        return f;
    }
}
