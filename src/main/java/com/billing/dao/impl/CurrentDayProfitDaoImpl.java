package com.billing.dao.impl;

import com.billing.dao.CurrentDayProfitDao;
import com.billing.util.RoundOffUtil;
import com.billing.util.SalesUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class CurrentDayProfitDaoImpl implements CurrentDayProfitDao {

    private static final Logger logger = LoggerFactory.getLogger(CurrentDayProfitDaoImpl.class);

    // Sum stored per-day values (never recompute commission/net/final) and group per farmer.
    private static final String SELECT_SUMMARY_SQL =
            "SELECT FARMER_ID, MAX(FARMER_NAME) AS FARMER_NAME, " +
            "SUM(TOTAL_SALES_AMT) AS TOTAL_SALES_AMT, " +
            "SUM(TOTAL_NET_AMT) AS TOTAL_NET_AMT, " +
            "SUM(DEBIT_AMT) AS DEBIT_AMT, " +
            "SUM(FINAL_AMT) AS FINAL_AMT, " +
            "SUM(COMMISSION_AMT) AS COMMISSION_AMT " +
            "FROM BLOOMBUDDY_SALES_TOTALSUMMARY " +
            "WHERE GROUP_ID = ? AND SALES_DATE BETWEEN ? AND ? " +
            "GROUP BY FARMER_ID " +
            "ORDER BY MAX(FARMER_NAME)";

    private static final String SELECT_SALES_SQL =
            "SELECT SALES_DATE, FARMER_ID, FARMER_NAME, CUST_NAME, FLOWER_TYPE, TOTAL_WEIGHT, PERKG_RATE, PRICE " +
            "FROM BLOOMBUDDY_SALES " +
            "WHERE GROUP_ID = ? AND SALES_DATE BETWEEN ? AND ?" + SalesUtil.FARMER_SIDE_FILTER;

    private static final String ORDER_BY_FARMER_DATE = " ORDER BY FARMER_NAME, SALES_DATE";

    private final DataSource dataSource;

    public CurrentDayProfitDaoImpl(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<Map<String, Object>> findSummary(Long groupId, LocalDate from, LocalDate to) {
        logger.info("findSummary: groupId={}, from={}, to={}", groupId, from, to);
        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_SUMMARY_SQL)) {
            ps.setLong(1, groupId);
            ps.setDate(2, Date.valueOf(from));
            ps.setDate(3, Date.valueOf(to));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("farmerId", rs.getString("FARMER_ID"));
                    row.put("farmerName", rs.getString("FARMER_NAME"));
                    row.put("totalSalesAmt", RoundOffUtil.round(rs.getBigDecimal("TOTAL_SALES_AMT")));
                    row.put("totalNetAmt", RoundOffUtil.round(rs.getBigDecimal("TOTAL_NET_AMT")));
                    row.put("debitAmt", RoundOffUtil.round(rs.getBigDecimal("DEBIT_AMT")));
                    row.put("finalAmt", RoundOffUtil.round(rs.getBigDecimal("FINAL_AMT")));
                    row.put("commissionAmt", RoundOffUtil.round(rs.getBigDecimal("COMMISSION_AMT")));
                    rows.add(row);
                }
            }
        } catch (SQLException e) {
            logger.error("findSummary: SQL exception", e);
            throw new RuntimeException("Failed to fetch total commission report", e);
        }
        logger.info("findSummary: rows={}", rows.size());
        return rows;
    }

    @Override
    public List<Map<String, Object>> findSalesDetails(Long groupId, String farmerId, LocalDate from, LocalDate to) {
        logger.info("findSalesDetails: groupId={}, farmerId={}, from={}, to={}", groupId, farmerId, from, to);
        boolean filterFarmer = farmerId != null && !farmerId.trim().isEmpty();
        String sql = SELECT_SALES_SQL + (filterFarmer ? " AND FARMER_ID = ?" : "") + ORDER_BY_FARMER_DATE;
        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, groupId);
            ps.setDate(2, Date.valueOf(from));
            ps.setDate(3, Date.valueOf(to));
            if (filterFarmer) {
                ps.setString(4, farmerId.trim());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("salesDate", rs.getString("SALES_DATE"));
                    row.put("farmerId", rs.getString("FARMER_ID"));
                    row.put("farmerName", rs.getString("FARMER_NAME"));
                    row.put("custName", rs.getString("CUST_NAME"));
                    row.put("flowerType", rs.getString("FLOWER_TYPE"));
                    row.put("totalWeight", rs.getBigDecimal("TOTAL_WEIGHT"));
                    row.put("perKgRate", RoundOffUtil.round(rs.getBigDecimal("PERKG_RATE")));
                    row.put("price", rs.getBigDecimal("PRICE"));
                    rows.add(row);
                }
            }
        } catch (SQLException e) {
            logger.error("findSalesDetails: SQL exception", e);
            throw new RuntimeException("Failed to fetch sales details", e);
        }
        logger.info("findSalesDetails: rows={}", rows.size());
        return rows;
    }
}
