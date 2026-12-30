package com.billing.dao.impl;

import com.billing.dao.GroupMasterDao;
import com.billing.entity.GroupMaster;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

@Repository
public class GroupMasterDaoImpl implements GroupMasterDao {

    private static final Logger logger = LoggerFactory.getLogger(GroupMasterDaoImpl.class);

    private final DataSource dataSource;

    @Autowired
    public GroupMasterDaoImpl(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    private static final String SELECT_COLUMNS =
            "GROUP_ID, GROUP_NAME, CREATED_DATE, UPDATED_DATE";

    private static final String SELECT_ALL_SQL =
            "SELECT " + SELECT_COLUMNS + " FROM BLOOMBUDDY_GROUP_MASTER ORDER BY GROUP_NAME";

    private static final String SELECT_BY_ID_SQL =
            "SELECT " + SELECT_COLUMNS + " FROM BLOOMBUDDY_GROUP_MASTER WHERE GROUP_ID = ?";

    private static final String SELECT_BY_NAME_SQL =
            "SELECT " + SELECT_COLUMNS + " FROM BLOOMBUDDY_GROUP_MASTER WHERE LOWER(GROUP_NAME) = LOWER(?)";

    private static final String EXISTS_BY_NAME_SQL =
            "SELECT 1 FROM BLOOMBUDDY_GROUP_MASTER WHERE LOWER(GROUP_NAME) = LOWER(?) AND GROUP_ID <> ? LIMIT 1";

    private static final String INSERT_SQL =
            "INSERT INTO BLOOMBUDDY_GROUP_MASTER (GROUP_NAME) VALUES (?)";

    private static final String UPDATE_SQL =
            "UPDATE BLOOMBUDDY_GROUP_MASTER SET GROUP_NAME = ? WHERE GROUP_ID = ?";

    @Override
    public List<GroupMaster> findAll() {
        List<GroupMaster> groups = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_ALL_SQL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                groups.add(mapRow(rs));
            }
        } catch (SQLException e) {
            logger.error("findAll: SQL exception", e);
            throw new RuntimeException("Failed to find all groups", e);
        }
        return groups;
    }

    @Override
    public GroupMaster findById(Long groupId) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_BY_ID_SQL)) {
            ps.setLong(1, groupId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        } catch (SQLException e) {
            logger.error("findById: SQL exception", e);
            throw new RuntimeException("Failed to find group", e);
        }
        return null;
    }

    @Override
    public GroupMaster findByNameIgnoreCase(String groupName) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_BY_NAME_SQL)) {
            ps.setString(1, groupName);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        } catch (SQLException e) {
            logger.error("findByNameIgnoreCase: SQL exception", e);
            throw new RuntimeException("Failed to find group by name", e);
        }
        return null;
    }

    @Override
    public boolean existsByNameIgnoreCase(String groupName, Long excludeGroupId) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(EXISTS_BY_NAME_SQL)) {
            ps.setString(1, groupName);
            ps.setLong(2, excludeGroupId != null ? excludeGroupId : 0L);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            logger.error("existsByNameIgnoreCase: SQL exception", e);
            throw new RuntimeException("Failed to check group name", e);
        }
    }

    @Override
    public GroupMaster save(GroupMaster groupMaster) {
        if (groupMaster.getGroupId() == null) {
            return insert(groupMaster);
        }
        return update(groupMaster);
    }

    private GroupMaster insert(GroupMaster groupMaster) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(INSERT_SQL, new String[]{"GROUP_ID"})) {
            ps.setString(1, groupMaster.getGroupName());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    groupMaster.setGroupId(keys.getLong(1));
                }
            }
            logger.info("insert: groupId={}, groupName={}", groupMaster.getGroupId(), groupMaster.getGroupName());
        } catch (SQLException e) {
            logger.error("insert: SQL exception", e);
            throw new RuntimeException("Failed to save group", e);
        }
        return groupMaster;
    }

    private GroupMaster update(GroupMaster groupMaster) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(UPDATE_SQL)) {
            ps.setString(1, groupMaster.getGroupName());
            ps.setLong(2, groupMaster.getGroupId());
            int rows = ps.executeUpdate();
            if (rows == 0) {
                throw new IllegalArgumentException("Group not found");
            }
            logger.info("update: groupId={}, groupName={}", groupMaster.getGroupId(), groupMaster.getGroupName());
        } catch (SQLException e) {
            logger.error("update: SQL exception", e);
            throw new RuntimeException("Failed to update group", e);
        }
        return groupMaster;
    }

    private GroupMaster mapRow(ResultSet rs) throws SQLException {
        GroupMaster group = new GroupMaster();
        group.setGroupId(rs.getLong("GROUP_ID"));
        group.setGroupName(rs.getString("GROUP_NAME"));
        Timestamp created = rs.getTimestamp("CREATED_DATE");
        if (created != null) {
            group.setCreatedDate(created.toLocalDateTime());
        }
        Timestamp updated = rs.getTimestamp("UPDATED_DATE");
        if (updated != null) {
            group.setUpdatedDate(updated.toLocalDateTime());
        }
        return group;
    }
}
