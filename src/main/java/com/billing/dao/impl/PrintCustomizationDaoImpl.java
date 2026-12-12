package com.billing.dao.impl;

import com.billing.dao.PrintCustomizationDao;
import com.billing.entity.PrintCustomization;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;

@Repository
public class PrintCustomizationDaoImpl implements PrintCustomizationDao {

    private static final Logger logger = LoggerFactory.getLogger(PrintCustomizationDaoImpl.class);

    /**
     * PAPER_SIZE is added by db/V11__print_customization_paper_size.sql. Until
     * that script has run on a database, the DAO keeps working against the old
     * column set (and simply reports a null paper size) instead of failing every
     * print-customization request.
     */
    private static final String BASE_COLUMNS =
            "PRINTCUSTOMIZATION_ID, CLIENT_ID, GROUP_ID, UPDATED_BY, UPDATED_DATE, " +
            "CREATED_BY, CREATED_DATE, CLIENT_USERNAME, RELIGION_LOGO, RELIGION_SENTENCE, " +
            "SHOP_LOGO_TEXT, SHOP_LOGO_COLOR, SHOP_NAME, SHOP_ADDRESS, SHOP_DISTRICT, " +
            "SHOP_STATE, MOBILE_NUMBERS";

    private static final String ALL_COLUMNS = BASE_COLUMNS + ", PAPER_SIZE";

    // Group-specific: one configuration shared by every client in the group.
    private static final String FIND_BY_GROUP_SQL =
            "SELECT %s FROM BLOOMBUDDY_PRINT_CUSTOMIZATION " +
            "WHERE GROUP_ID = ? ORDER BY UPDATED_DATE DESC, CREATED_DATE DESC LIMIT 1";

    private static final String INSERT_SQL_BASE =
            "INSERT INTO BLOOMBUDDY_PRINT_CUSTOMIZATION (" + BASE_COLUMNS + ") " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String INSERT_SQL_ALL =
            "INSERT INTO BLOOMBUDDY_PRINT_CUSTOMIZATION (" + ALL_COLUMNS + ") " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String UPDATE_SQL_BASE =
            "UPDATE BLOOMBUDDY_PRINT_CUSTOMIZATION SET " +
            "CLIENT_USERNAME = ?, RELIGION_LOGO = ?, RELIGION_SENTENCE = ?, " +
            "SHOP_LOGO_TEXT = ?, SHOP_LOGO_COLOR = ?, SHOP_NAME = ?, SHOP_ADDRESS = ?, " +
            "SHOP_DISTRICT = ?, SHOP_STATE = ?, MOBILE_NUMBERS = ?, " +
            "UPDATED_BY = ?, UPDATED_DATE = ? " +
            "WHERE PRINTCUSTOMIZATION_ID = ?";

    private static final String UPDATE_SQL_ALL =
            "UPDATE BLOOMBUDDY_PRINT_CUSTOMIZATION SET " +
            "CLIENT_USERNAME = ?, RELIGION_LOGO = ?, RELIGION_SENTENCE = ?, " +
            "SHOP_LOGO_TEXT = ?, SHOP_LOGO_COLOR = ?, SHOP_NAME = ?, SHOP_ADDRESS = ?, " +
            "SHOP_DISTRICT = ?, SHOP_STATE = ?, MOBILE_NUMBERS = ?, PAPER_SIZE = ?, " +
            "UPDATED_BY = ?, UPDATED_DATE = ? " +
            "WHERE PRINTCUSTOMIZATION_ID = ?";

    /** Cached column-existence check; null until the first database round-trip. */
    private volatile Boolean paperSizeColumnPresent;

    private final DataSource dataSource;

    @Autowired
    public PrintCustomizationDaoImpl(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public PrintCustomization findByGroupId(Long groupId) {
        try (Connection conn = dataSource.getConnection()) {
            return findByGroupId(groupId, conn);
        } catch (SQLException e) {
            logger.error("findByGroupId: SQL exception", e);
            throw new RuntimeException("Failed to load print customization", e);
        }
    }

    @Override
    public PrintCustomization findByGroupId(Long groupId, Connection conn) {
        boolean withPaperSize = hasPaperSizeColumn(conn);
        String sql = String.format(FIND_BY_GROUP_SQL, withPaperSize ? ALL_COLUMNS : BASE_COLUMNS);
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, groupId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs, withPaperSize);
                }
            }
        } catch (SQLException e) {
            logger.error("findByGroupId: SQL exception", e);
            throw new RuntimeException("Failed to load print customization", e);
        }
        return null;
    }

    /**
     * True when the deployment has run V11 and the PAPER_SIZE column exists.
     * The result is cached for the lifetime of the instance.
     */
    private boolean hasPaperSizeColumn(Connection conn) {
        Boolean cached = paperSizeColumnPresent;
        if (cached != null) {
            return cached;
        }
        boolean present = false;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT COUNT(*) FROM information_schema.COLUMNS " +
                        "WHERE TABLE_SCHEMA = DATABASE() " +
                        "AND UPPER(TABLE_NAME) = 'BLOOMBUDDY_PRINT_CUSTOMIZATION' " +
                        "AND UPPER(COLUMN_NAME) = 'PAPER_SIZE'")) {
            try (ResultSet rs = ps.executeQuery()) {
                present = rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            logger.warn("Could not check for the PAPER_SIZE column; assuming it is absent", e);
        }
        paperSizeColumnPresent = present;
        return present;
    }

    @Override
    public PrintCustomization saveOrUpdate(PrintCustomization config) {
        try (Connection conn = dataSource.getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                PrintCustomization existing = findByGroupId(config.getGroupId(), conn);
                if (existing != null) {
                    // Group-wide row: preserve the original PK, owner and created audit.
                    config.setPrintCustomizationId(existing.getPrintCustomizationId());
                    config.setClientId(existing.getClientId());
                    config.setCreatedBy(existing.getCreatedBy());
                    config.setCreatedDate(existing.getCreatedDate());
                    update(config, conn);
                } else {
                    insert(config, conn);
                }
                conn.commit();
                return findByGroupId(config.getGroupId(), conn);
            } catch (SQLException | RuntimeException e) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    logger.warn("saveOrUpdate: rollback failed", rollbackError);
                }
                if (e instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                logger.error("saveOrUpdate: SQL exception", e);
                throw new RuntimeException("Failed to save print customization", e);
            } finally {
                try {
                    conn.setAutoCommit(previousAutoCommit);
                } catch (SQLException ignored) {
                    // connection is about to be closed
                }
            }
        } catch (SQLException e) {
            logger.error("saveOrUpdate: SQL exception", e);
            throw new RuntimeException("Failed to save print customization", e);
        }
    }

    private void insert(PrintCustomization config, Connection conn) throws SQLException {
        boolean withPaperSize = hasPaperSizeColumn(conn);
        try (PreparedStatement ps = conn.prepareStatement(
                withPaperSize ? INSERT_SQL_ALL : INSERT_SQL_BASE)) {
            ps.setString(1, config.getPrintCustomizationId());
            ps.setLong(2, config.getClientId());
            ps.setLong(3, config.getGroupId());
            ps.setString(4, config.getUpdatedBy());
            ps.setTimestamp(5, toTimestamp(config.getUpdatedDate()));
            ps.setString(6, config.getCreatedBy());
            ps.setTimestamp(7, toTimestamp(config.getCreatedDate()));
            ps.setString(8, config.getClientUsername());
            ps.setString(9, config.getReligionLogo());
            ps.setString(10, config.getReligionSentence());
            ps.setString(11, config.getShopLogoText());
            ps.setString(12, config.getShopLogoColor());
            ps.setString(13, config.getShopName());
            ps.setString(14, config.getShopAddress());
            ps.setString(15, config.getShopDistrict());
            ps.setString(16, config.getShopState());
            ps.setString(17, config.getMobileNumbers());
            if (withPaperSize) {
                ps.setString(18, config.getPaperSize());
            }
            ps.executeUpdate();
        }
    }

    private void update(PrintCustomization config, Connection conn) throws SQLException {
        boolean withPaperSize = hasPaperSizeColumn(conn);
        try (PreparedStatement ps = conn.prepareStatement(
                withPaperSize ? UPDATE_SQL_ALL : UPDATE_SQL_BASE)) {
            ps.setString(1, config.getClientUsername());
            ps.setString(2, config.getReligionLogo());
            ps.setString(3, config.getReligionSentence());
            ps.setString(4, config.getShopLogoText());
            ps.setString(5, config.getShopLogoColor());
            ps.setString(6, config.getShopName());
            ps.setString(7, config.getShopAddress());
            ps.setString(8, config.getShopDistrict());
            ps.setString(9, config.getShopState());
            ps.setString(10, config.getMobileNumbers());
            if (withPaperSize) {
                ps.setString(11, config.getPaperSize());
                ps.setString(12, config.getUpdatedBy());
                ps.setTimestamp(13, toTimestamp(config.getUpdatedDate()));
                ps.setString(14, config.getPrintCustomizationId());
            } else {
                ps.setString(11, config.getUpdatedBy());
                ps.setTimestamp(12, toTimestamp(config.getUpdatedDate()));
                ps.setString(13, config.getPrintCustomizationId());
            }
            ps.executeUpdate();
        }
    }

    private static Timestamp toTimestamp(java.time.LocalDateTime value) {
        return value != null ? Timestamp.valueOf(value) : null;
    }

    private PrintCustomization mapRow(ResultSet rs, boolean withPaperSize) throws SQLException {
        PrintCustomization c = new PrintCustomization();
        c.setPrintCustomizationId(rs.getString("PRINTCUSTOMIZATION_ID"));
        c.setClientId(rs.getLong("CLIENT_ID"));
        c.setGroupId(rs.getLong("GROUP_ID"));
        c.setUpdatedBy(rs.getString("UPDATED_BY"));
        if (rs.getTimestamp("UPDATED_DATE") != null) {
            c.setUpdatedDate(rs.getTimestamp("UPDATED_DATE").toLocalDateTime());
        }
        c.setCreatedBy(rs.getString("CREATED_BY"));
        if (rs.getTimestamp("CREATED_DATE") != null) {
            c.setCreatedDate(rs.getTimestamp("CREATED_DATE").toLocalDateTime());
        }
        c.setClientUsername(rs.getString("CLIENT_USERNAME"));
        c.setReligionLogo(rs.getString("RELIGION_LOGO"));
        c.setReligionSentence(rs.getString("RELIGION_SENTENCE"));
        c.setShopLogoText(rs.getString("SHOP_LOGO_TEXT"));
        c.setShopLogoColor(rs.getString("SHOP_LOGO_COLOR"));
        c.setShopName(rs.getString("SHOP_NAME"));
        c.setShopAddress(rs.getString("SHOP_ADDRESS"));
        c.setShopDistrict(rs.getString("SHOP_DISTRICT"));
        c.setShopState(rs.getString("SHOP_STATE"));
        c.setMobileNumbers(rs.getString("MOBILE_NUMBERS"));
        if (withPaperSize) {
            c.setPaperSize(rs.getString("PAPER_SIZE"));
        }
        return c;
    }
}
