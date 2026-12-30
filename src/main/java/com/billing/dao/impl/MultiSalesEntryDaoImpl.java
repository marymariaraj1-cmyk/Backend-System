package com.billing.dao.impl;

import com.billing.dao.MultiSalesEntryDao;
import com.billing.entity.Sales;
import com.billing.util.SalesRecordType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Repository
public class MultiSalesEntryDaoImpl implements MultiSalesEntryDao {

    private static final Logger logger = LoggerFactory.getLogger(MultiSalesEntryDaoImpl.class);

    private static final String SELECT_BY_DATE_SQL =
            "SELECT SALES_ID, CLIENT_ID, CLIENT_USERNAME, GROUP_ID, FARMER_ID, FARMER_NAME, SALES_DATE, "
                    + "FLOWER_TYPE, TOTAL_WEIGHT, PRICE, BUYER_ID, PERKG_RATE, CUST_NAME, DEBIT_CREDIT_FLAG, SALE_SLOT_ID, FLOWER_ID, BAG_COUNT "
                    + "FROM BLOOMBUDDY_SALES WHERE GROUP_ID = ? AND SALES_DATE = ? "
                    + "AND (CUST_NAME IS NULL OR CUST_NAME <> '" + SalesRecordType.FLOWER_INTAKE_SALE_MARKER + "') "
                    + "AND (FARMER_NAME IS NULL OR FARMER_NAME <> '" + SalesRecordType.BUYER_DIRECT_SALE_MARKER + "') "
                    + "ORDER BY SALES_ID ASC";

    private static final String INSERT_SQL =
            "INSERT INTO BLOOMBUDDY_SALES (CLIENT_ID, CLIENT_USERNAME, GROUP_ID, FARMER_ID, FARMER_NAME, SALES_DATE, "
                    + "FLOWER_TYPE, TOTAL_WEIGHT, PRICE, BUYER_ID, PERKG_RATE, CUST_NAME, DEBIT_CREDIT_FLAG, SALE_SLOT_ID, FLOWER_ID, BAG_COUNT) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private final DataSource dataSource;

    @Autowired
    public MultiSalesEntryDaoImpl(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<Sales> findByGroupIdAndDate(Long groupId, LocalDate salesDate) {
        Long resolvedGroupId = groupId != null ? groupId : com.billing.config.GroupContext.getGroupId();
        logger.info("findByGroupIdAndDate: groupId={}, date={}", resolvedGroupId, salesDate);
        List<Sales> result = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_BY_DATE_SQL)) {
            ps.setLong(1, resolvedGroupId != null ? resolvedGroupId : 0L);
            ps.setDate(2, Date.valueOf(salesDate));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            logger.error("findByGroupIdAndDate: SQL exception", e);
            throw new RuntimeException("Failed to fetch today's sales entries", e);
        }
        logger.info("findByGroupIdAndDate: found {} rows", result.size());
        return result;
    }

    @Override
    public List<Sales> saveBatch(List<Sales> salesList, Connection conn) {
        logger.info("saveBatch: entering, rows={}", salesList == null ? 0 : salesList.size());
        if (salesList == null || salesList.isEmpty()) {
            return new ArrayList<>();
        }
        Long contextGroupId = com.billing.config.GroupContext.getGroupId();
        List<Long> generatedIds = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(INSERT_SQL, new String[]{"SALES_ID"})) {
            for (Sales sales : salesList) {
                Long groupId = sales.getGroupId() != null ? sales.getGroupId() : contextGroupId;
                if (groupId != null) {
                    sales.setGroupId(groupId);
                }
                ps.setLong(1, sales.getClientId());
                ps.setString(2, sales.getClientUsername());
                ps.setLong(3, groupId != null ? groupId : 0L);
                ps.setString(4, sales.getFarmerId());
                ps.setString(5, sales.getFarmerName());
                ps.setDate(6, Date.valueOf(sales.getSalesDate()));
                ps.setString(7, sales.getFlowerType());
                ps.setBigDecimal(8, sales.getTotalWeight());
                ps.setBigDecimal(9, sales.getPrice());
                ps.setString(10, sales.getBuyerId());
                ps.setBigDecimal(11, sales.getPerKgRate());
                ps.setString(12, sales.getCustName());
                ps.setString(13, sales.getDebitCreditFlag());
                ps.setString(14, sales.getSaleSlotId());
                ps.setString(15, sales.getFlowerId());
                if (sales.getBagCount() != null) {
                    ps.setInt(16, sales.getBagCount());
                } else {
                    ps.setNull(16, java.sql.Types.INTEGER);
                }
                ps.addBatch();
            }
            ps.executeBatch();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                while (keys.next()) {
                    generatedIds.add(keys.getLong(1));
                }
            }
        } catch (SQLException e) {
            logger.error("saveBatch: SQL exception", e);
            throw new RuntimeException("Failed to save multiple sales records", e);
        }
        List<Sales> saved = new ArrayList<>();
        for (int i = 0; i < generatedIds.size(); i++) {
            Sales original = salesList.get(i);
            original.setSalesId(generatedIds.get(i));
            saved.add(original);
        }
        return saved;
    }

    private Sales mapRow(ResultSet rs) throws SQLException {
        Sales sales = new Sales();
        sales.setSalesId(rs.getLong("SALES_ID"));
        sales.setClientId(rs.getLong("CLIENT_ID"));
        sales.setClientUsername(rs.getString("CLIENT_USERNAME"));
        long gid = rs.getLong("GROUP_ID");
        sales.setGroupId(rs.wasNull() ? null : gid);
        sales.setFarmerId(rs.getString("FARMER_ID"));
        sales.setFarmerName(rs.getString("FARMER_NAME"));
        sales.setSalesDate(rs.getDate("SALES_DATE").toLocalDate());
        sales.setFlowerType(rs.getString("FLOWER_TYPE"));
        sales.setTotalWeight(rs.getBigDecimal("TOTAL_WEIGHT"));
        sales.setPrice(rs.getBigDecimal("PRICE"));
        sales.setBuyerId(rs.getString("BUYER_ID"));
        sales.setPerKgRate(rs.getBigDecimal("PERKG_RATE"));
        sales.setCustName(rs.getString("CUST_NAME"));
        sales.setDebitCreditFlag(rs.getString("DEBIT_CREDIT_FLAG"));
        sales.setSaleSlotId(rs.getString("SALE_SLOT_ID"));
        sales.setFlowerId(rs.getString("FLOWER_ID"));
        int bagCount = rs.getInt("BAG_COUNT");
        sales.setBagCount(rs.wasNull() ? null : bagCount);
        return sales;
    }
}
