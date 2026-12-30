package com.billing.dao.impl;

import com.billing.dto.report.BuyerSalesDetailItemDto;
import com.billing.dto.report.BuyerSalesReportRowDto;
import com.billing.dto.report.FarmerSalesDetailItemDto;
import com.billing.dto.report.FarmerSalesDetailResult;
import com.billing.dto.report.FarmerSalesReportRowDto;
import com.billing.dto.report.ReportPageResult;
import com.billing.dto.report.ReportQuery;
import com.billing.dto.report.SalesDetailRowDto;
import com.billing.dto.report.TotalCommissionRowDto;
import com.billing.util.RoundOffUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Single-pass aggregating SQL for the three Scope A report grids and their detail popups.
 *
 * <p>All queries scope by GROUP_ID supplied from server-side session context, never from
 * the request. Sort fields and column keys are whitelisted; request text is only ever
 * bound as a parameter.</p>
 */
@Repository
public class ReportPagingDaoImpl {

    private static final Logger logger = LoggerFactory.getLogger(ReportPagingDaoImpl.class);

    private static final DateTimeFormatter SALES_DATE_FMT = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    // Mirror of BuyerSalesReportServiceImpl.isDirectPayment — used only to build a fixed,
    // parameterized SQL predicate (no user input is concatenated).
    private static final Set<String> DIRECT_PAYMENT_NAMES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "cash", "cash payment", "cash sale",
            "upi", "upi payment",
            "google pay", "gpay",
            "phonepe", "phone pe",
            "paytm",
            "online", "online payment",
            "card", "card payment",
            "neft", "rtgs", "imps"
    )));
    private static final List<String> DIRECT_PAYMENT_CONTAINS = Collections.unmodifiableList(Arrays.asList(
            "cash", "upi", "google pay", "gpay", "phonepe", "paytm",
            "online", "card payment", "neft", "rtgs", "imps"
    ));

    private static final String FARMER_SALES_CTE =
            "WITH AGG AS (" +
            "SELECT FARMER_ID AS ID, MAX(FARMER_NAME) AS NAME, " +
            "SUM(TOTAL_SALES_AMT) AS TOTAL, SUM(COMMISSION_AMT) AS COMMISSION, " +
            "SUM(DEBIT_AMT) AS DEBIT, SUM(TOTAL_NET_AMT) AS TOTAL_NET_AMT, " +
            "SUM(FINAL_AMT) AS FINAL_AMT " +
            "FROM BLOOMBUDDY_SALES_TOTALSUMMARY " +
            "WHERE GROUP_ID = ? AND SALES_DATE BETWEEN ? AND ? " +
            "GROUP BY FARMER_ID)";

    private static final String BUYER_SALES_CTE =
            "WITH AGG AS (" +
            "SELECT s.BUYER_ID AS ID, MAX(s.CUST_NAME) AS NAME, " +
            "SUM(s.TOTAL_WEIGHT) AS TOTAL_WEIGHT, SUM(s.PRICE) AS TOTAL_AMOUNT, " +
            "COALESCE(MAX(d.DISCOUNT), 0) AS DISCOUNT " +
            "FROM BLOOMBUDDY_SALES s " +
            "LEFT JOIN (" +
            "SELECT BUYER_ID, SUM(DIS_AMT) AS DISCOUNT FROM BLOOMBUDDY_BUYER_LEDGER " +
            "WHERE GROUP_ID = ? AND SALES_DATE BETWEEN ? AND ? GROUP BY BUYER_ID" +
            ") d ON d.BUYER_ID = s.BUYER_ID " +
            "WHERE s.GROUP_ID = ? AND s.BUYER_ID IS NOT NULL AND s.SALES_DATE BETWEEN ? AND ? " +
            "GROUP BY s.BUYER_ID)";

    private static final String TOTAL_COMMISSION_CTE =
            "WITH AGG AS (" +
            "SELECT FARMER_ID AS ID, MAX(FARMER_NAME) AS NAME, " +
            "SUM(TOTAL_SALES_AMT) AS TOTAL_SALES_AMT, SUM(TOTAL_NET_AMT) AS TOTAL_NET_AMT, " +
            "SUM(DEBIT_AMT) AS DEBIT_AMT, SUM(FINAL_AMT) AS FINAL_AMT, " +
            "SUM(COMMISSION_AMT) AS COMMISSION_AMT " +
            "FROM BLOOMBUDDY_SALES_TOTALSUMMARY " +
            "WHERE GROUP_ID = ? AND SALES_DATE BETWEEN ? AND ? " +
            "GROUP BY FARMER_ID)";

    private static final Map<String, String> FARMER_FILTERS = mapOf(
            "farmerName", "NAME", "total", "TOTAL", "commission", "COMMISSION",
            "debit", "DEBIT", "totalNetAmt", "TOTAL_NET_AMT");
    private static final Map<String, String> FARMER_SORTS = mapOf(
            "farmerName", "LOWER(COALESCE(NAME, ''))", "total", "COALESCE(TOTAL, 0)",
            "commission", "COALESCE(COMMISSION, 0)", "debit", "COALESCE(DEBIT, 0)",
            "totalNetAmt", "COALESCE(TOTAL_NET_AMT, 0)");

    private static final Map<String, String> BUYER_FILTERS = mapOf(
            "buyerName", "NAME", "totalWeight", "TOTAL_WEIGHT",
            "discount", "DISCOUNT", "totalAmount", "TOTAL_AMOUNT");
    private static final Map<String, String> BUYER_SORTS = mapOf(
            "buyerName", "LOWER(COALESCE(NAME, ''))", "totalWeight", "COALESCE(TOTAL_WEIGHT, 0)",
            "discount", "COALESCE(DISCOUNT, 0)", "totalAmount", "COALESCE(TOTAL_AMOUNT, 0)");

    private static final Map<String, String> COMMISSION_FILTERS = mapOf(
            "farmerName", "NAME", "totalSalesAmt", "TOTAL_SALES_AMT",
            "totalNetAmt", "TOTAL_NET_AMT", "debitAmt", "DEBIT_AMT",
            "finalAmt", "FINAL_AMT", "commissionAmt", "COMMISSION_AMT");
    private static final Map<String, String> COMMISSION_SORTS = mapOf(
            "farmerName", "LOWER(COALESCE(NAME, ''))", "totalSalesAmt", "COALESCE(TOTAL_SALES_AMT, 0)",
            "totalNetAmt", "COALESCE(TOTAL_NET_AMT, 0)", "debitAmt", "COALESCE(DEBIT_AMT, 0)",
            "finalAmt", "COALESCE(FINAL_AMT, 0)", "commissionAmt", "COALESCE(COMMISSION_AMT, 0)");

    private static final Map<String, String> DETAIL_SORTS = mapOf(
            "salesDate", "SALES_DATE", "farmerName", "LOWER(COALESCE(FARMER_NAME, ''))",
            "custName", "LOWER(COALESCE(CUST_NAME, ''))", "flowerType", "LOWER(COALESCE(FLOWER_TYPE, ''))",
            "totalWeight", "COALESCE(TOTAL_WEIGHT, 0)", "perKgRate", "COALESCE(PERKG_RATE, 0)",
            "price", "COALESCE(PRICE, 0)");

    private static final Map<String, Map<String, String>> SORT_WHITELISTS = Map.of(
            "farmerSales", FARMER_SORTS, "buyerSales", BUYER_SORTS,
            "totalCommission", COMMISSION_SORTS, "salesDetails", DETAIL_SORTS);

    private static final Map<String, String> FARMER_TOTALS = linkedMapOf(
            "total", "TOTAL", "commission", "COMMISSION", "debit", "DEBIT",
            "netAmount", "TOTAL_NET_AMT", "totalNetAmt", "FINAL_AMT", "finalTotal", "FINAL_AMT");
    private static final Map<String, String> BUYER_TOTALS = linkedMapOf(
            "totalWeight", "TOTAL_WEIGHT", "discount", "DISCOUNT", "totalAmount", "TOTAL_AMOUNT");
    private static final Map<String, String> COMMISSION_TOTALS = linkedMapOf(
            "totalSalesAmt", "TOTAL_SALES_AMT", "totalNetAmt", "TOTAL_NET_AMT",
            "debitAmt", "DEBIT_AMT", "finalAmt", "FINAL_AMT", "commissionAmt", "COMMISSION_AMT");

    private static final RowMapper<FarmerSalesReportRowDto> FARMER_MAPPER = (rs, i) ->
            new FarmerSalesReportRowDto(
                    rs.getString("ID"), rs.getString("NAME"),
                    RoundOffUtil.round(rs.getBigDecimal("TOTAL")),
                    RoundOffUtil.round(rs.getBigDecimal("COMMISSION")),
                    RoundOffUtil.round(rs.getBigDecimal("DEBIT")),
                    RoundOffUtil.round(rs.getBigDecimal("TOTAL_NET_AMT")),
                    RoundOffUtil.round(rs.getBigDecimal("FINAL_AMT")),
                    RoundOffUtil.round(rs.getBigDecimal("FINAL_AMT")));

    private static final RowMapper<BuyerSalesReportRowDto> BUYER_MAPPER = (rs, i) ->
            new BuyerSalesReportRowDto(
                    rs.getString("ID"), rs.getString("NAME"),
                    rs.getBigDecimal("TOTAL_WEIGHT"),
                    RoundOffUtil.round(rs.getBigDecimal("DISCOUNT")),
                    RoundOffUtil.round(rs.getBigDecimal("TOTAL_AMOUNT")));

    private static final RowMapper<TotalCommissionRowDto> COMMISSION_MAPPER = (rs, i) ->
            new TotalCommissionRowDto(
                    rs.getString("ID"), rs.getString("NAME"),
                    RoundOffUtil.round(rs.getBigDecimal("TOTAL_SALES_AMT")),
                    RoundOffUtil.round(rs.getBigDecimal("TOTAL_NET_AMT")),
                    RoundOffUtil.round(rs.getBigDecimal("DEBIT_AMT")),
                    RoundOffUtil.round(rs.getBigDecimal("FINAL_AMT")),
                    RoundOffUtil.round(rs.getBigDecimal("COMMISSION_AMT")));

    private static final RowMapper<FarmerSalesDetailItemDto> FARMER_ITEM_MAPPER = (rs, i) ->
            new FarmerSalesDetailItemDto(
                    formatSalesDate(rs.getDate("SALES_DATE")),
                    rs.getString("FLOWER_TYPE"), rs.getString("CUST_NAME"),
                    rs.getBigDecimal("TOTAL_WEIGHT"),
                    RoundOffUtil.round(rs.getBigDecimal("PERKG_RATE")),
                    rs.getBigDecimal("PRICE"));

    private static final RowMapper<BuyerSalesDetailItemDto> BUYER_ITEM_MAPPER = (rs, i) ->
            new BuyerSalesDetailItemDto(
                    formatSalesDate(rs.getDate("SALES_DATE")),
                    rs.getString("FLOWER_TYPE"), rs.getString("FARMER_NAME"),
                    rs.getBigDecimal("TOTAL_WEIGHT"),
                    RoundOffUtil.round(rs.getBigDecimal("PERKG_RATE")),
                    rs.getBigDecimal("PRICE"));

    private static final RowMapper<SalesDetailRowDto> SALES_DETAIL_MAPPER = (rs, i) ->
            new SalesDetailRowDto(
                    rs.getString("SALES_DATE"), rs.getString("FARMER_ID"),
                    rs.getString("FARMER_NAME"), rs.getString("CUST_NAME"),
                    rs.getString("FLOWER_TYPE"), rs.getBigDecimal("TOTAL_WEIGHT"),
                    RoundOffUtil.round(rs.getBigDecimal("PERKG_RATE")),
                    rs.getBigDecimal("PRICE"));

    private final JdbcTemplate jdbc;

    public ReportPagingDaoImpl(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
    }

    public static Map<String, String> sortWhitelist(String report) {
        return SORT_WHITELISTS.getOrDefault(report, Map.of());
    }

    public ReportPageResult<FarmerSalesReportRowDto> findFarmerSalesPage(Long groupId, ReportQuery query) {
        return findPage(FARMER_SALES_CTE, null, FARMER_FILTERS, FARMER_SORTS, FARMER_TOTALS,
                FARMER_MAPPER, groupId, query, false);
    }

    public ReportPageResult<BuyerSalesReportRowDto> findBuyerSalesPage(Long groupId, ReportQuery query) {
        return findPage(BUYER_SALES_CTE, directPaymentExclusion(), BUYER_FILTERS, BUYER_SORTS,
                BUYER_TOTALS, BUYER_MAPPER, groupId, query, false);
    }

    public ReportPageResult<TotalCommissionRowDto> findTotalCommissionPage(Long groupId, ReportQuery query) {
        return findPage(TOTAL_COMMISSION_CTE, null, COMMISSION_FILTERS, COMMISSION_SORTS,
                COMMISSION_TOTALS, COMMISSION_MAPPER, groupId, query, true);
    }

    private <T> ReportPageResult<T> findPage(String cte, String extraWhere,
                                             Map<String, String> filterColumns,
                                             Map<String, String> sortColumns,
                                             Map<String, String> totalColumns,
                                             RowMapper<T> mapper,
                                             Long groupId, ReportQuery query, boolean roundTotals) {
        List<Object> baseParams = baseParams(groupId, query, extraWhere != null ? 6 : 3);
        List<Object> whereParams = new ArrayList<>(baseParams);
        String extra = extraWhere == null ? "" : " AND " + extraWhere;
        if (extraWhere != null) {
            whereParams.addAll(directPaymentExclusionParams());
        }
        String predicate = buildPredicate(query, filterColumns, whereParams);

        String orderExpr = query.getSortField() == null
                ? "LOWER(COALESCE(NAME, ''))"
                : sortColumns.get(query.getSortField());
        String direction = query.isDesc() ? " DESC" : " ASC";
        long offset = (long) query.getPage() * query.getSize();
        String pageSql = cte + " SELECT ID, NAME, " + selectExpressions(totalColumns)
                + " FROM AGG WHERE 1=1" + extra + predicate
                + " ORDER BY " + orderExpr + direction + ", ID ASC"
                + " LIMIT ? OFFSET ?";
        List<Object> pageParams = new ArrayList<>(whereParams);
        pageParams.add(query.getSize());
        pageParams.add(Math.min(offset, Integer.MAX_VALUE));

        String totalsFrom = " FROM AGG WHERE 1=1" + extra + predicate;

        List<T> rows = jdbc.query(pageSql, mapper, pageParams.toArray());
        Map<String, Object> totalsRow = queryTotals(cte, totalsFrom, totalColumns, whereParams, roundTotals);
        long totalElements = ((Number) totalsRow.remove("TOTAL_ELEMENTS")).longValue();
        Map<String, Object> totals = totalsRow;
        logger.info("findPage: groupId={}, rows={}, totalElements={}", groupId, rows.size(), totalElements);
        return new ReportPageResult<>(rows, totalElements, query.getPage(), query.getSize(), totals);
    }

    /** Single combined COUNT + SUM query over the same filtered aggregate set as the report grid. */
    private Map<String, Object> queryTotals(String cte, String fromClause,
                                            Map<String, String> totalColumns,
                                            List<Object> params, boolean roundTotals) {
        StringBuilder totalsSql = new StringBuilder(cte)
                .append(" SELECT COUNT(*) AS TOTAL_ELEMENTS");
        for (Map.Entry<String, String> entry : totalColumns.entrySet()) {
            totalsSql.append(", COALESCE(SUM(").append(entry.getValue()).append("), 0) AS ")
                    .append(entry.getKey());
        }
        totalsSql.append(fromClause);
        Map<String, Object> totalsRow = jdbc.queryForMap(totalsSql.toString(), params.toArray());
        Map<String, Object> totals = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : totalColumns.entrySet()) {
            BigDecimal value = (BigDecimal) totalsRow.get(entry.getKey());
            if (roundTotals || !"totalWeight".equals(entry.getKey())) {
                value = RoundOffUtil.round(value);
            }
            totals.put(entry.getKey(), value);
        }
        totals.put("TOTAL_ELEMENTS", totalsRow.get("TOTAL_ELEMENTS"));
        return totals;
    }

    private static String selectExpressions(Map<String, String> columns) {
        return columns.values().stream().distinct().collect(Collectors.joining(", "));
    }

    private static List<Object> baseParams(Long groupId, ReportQuery query, int expectedCount) {
        List<Object> params = new ArrayList<>(expectedCount);
        if (expectedCount == 6) {
            params.add(groupId);
            params.add(java.sql.Date.valueOf(query.getFromDate()));
            params.add(java.sql.Date.valueOf(query.getToDate()));
        }
        params.add(groupId);
        params.add(java.sql.Date.valueOf(query.getFromDate()));
        params.add(java.sql.Date.valueOf(query.getToDate()));
        return params;
    }

    private static String directPaymentExclusion() {
        List<String> clauses = new ArrayList<>();
        clauses.add("LOWER(COALESCE(NAME, '')) NOT IN ("
                + DIRECT_PAYMENT_NAMES.stream().map(n -> "?").collect(Collectors.joining(", ")) + ")");
        for (int i = 0; i < DIRECT_PAYMENT_CONTAINS.size(); i++) {
            clauses.add("LOWER(COALESCE(NAME, '')) NOT LIKE ? ESCAPE '!'");
        }
        return String.join(" AND ", clauses);
    }

    private static List<Object> directPaymentExclusionParams() {
        List<Object> params = new ArrayList<>();
        params.addAll(DIRECT_PAYMENT_NAMES);
        for (String term : DIRECT_PAYMENT_CONTAINS) {
            params.add("%" + term + "%");
        }
        return params;
    }

    /**
     * Reproduces data-table.component.ts#matchesFilter for column and name search boxes.
     * A query whose alphanumeric-normalized form is empty matches every row (JS:
     * stripSymbols(v).includes('') is always true, e.g. a Tamil-only filter string).
     */
    private static String buildPredicate(ReportQuery query,
                                         Map<String, String> filterColumns,
                                         List<Object> params) {
        StringBuilder sql = new StringBuilder();
        if (query.getNameSearch() != null) {
            String q = query.getNameSearch().toLowerCase(Locale.ROOT);
            sql.append(" AND LOWER(COALESCE(NAME, '')) LIKE ? ESCAPE '!'");
            params.add("%" + escapeLike(q) + "%");
        }
        for (Map.Entry<String, String> entry : query.getColumnFilters().entrySet()) {
            String expr = filterColumns.get(entry.getKey());
            if (expr == null) {
                continue;
            }
            String q = entry.getValue().toLowerCase(Locale.ROOT).trim();
            String qNorm = stripSymbols(q);
            if (q.isEmpty() || qNorm.isEmpty()) {
                continue;
            }
            String textExpr = "LOWER(CAST(" + expr + " AS CHAR))";
            sql.append(" AND (").append(textExpr).append(" LIKE ? ESCAPE '!'")
                    .append(" OR REGEXP_REPLACE(").append(textExpr)
                    .append(", '[^0-9a-z]', '') LIKE ? ESCAPE '!')");
            params.add("%" + escapeLike(q) + "%");
            params.add("%" + escapeLike(qNorm) + "%");
        }
        return sql.toString();
    }

    private static String stripSymbols(String value) {
        return value.replaceAll("[^0-9a-z]", "");
    }

    private static String escapeLike(String value) {
        return value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    private static String formatSalesDate(java.sql.Date date) {
        return date == null ? "" : SALES_DATE_FMT.format(date.toLocalDate());
    }

    private static Map<String, String> mapOf(String... pairs) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put(pairs[i], pairs[i + 1]);
        }
        return Collections.unmodifiableMap(map);
    }

    private static Map<String, String> linkedMapOf(String... pairs) {
        return mapOf(pairs);
    }

    // ------------------------------------------------------------------
    // Popup detail queries (loaded on click, not embedded in the grid)
    // ------------------------------------------------------------------

    public FarmerSalesDetailResult findFarmerSalesDetails(Long groupId, String farmerId,
                                                          LocalDate from, LocalDate to) {
        String itemsSql =
                "SELECT SALES_DATE, FLOWER_TYPE, CUST_NAME, TOTAL_WEIGHT, PERKG_RATE, PRICE " +
                "FROM BLOOMBUDDY_SALES " +
                "WHERE GROUP_ID = ? AND FARMER_ID = ? AND SALES_DATE BETWEEN ? AND ? " +
                "ORDER BY SALES_DATE ASC, SALES_ID ASC";
        List<FarmerSalesDetailItemDto> items = jdbc.query(itemsSql, FARMER_ITEM_MAPPER,
                groupId, farmerId, java.sql.Date.valueOf(from), java.sql.Date.valueOf(to));

        String summarySql =
                "SELECT SUM(TOTAL_SALES_AMT) AS TOTAL, SUM(COMMISSION_AMT) AS COMMISSION, " +
                "SUM(TOTAL_NET_AMT) AS TOTAL_NET_AMT, SUM(DEBIT_AMT) AS DEBIT, " +
                "SUM(FINAL_AMT) AS FINAL_AMT " +
                "FROM BLOOMBUDDY_SALES_TOTALSUMMARY " +
                "WHERE GROUP_ID = ? AND FARMER_ID = ? AND SALES_DATE BETWEEN ? AND ?";
        Map<String, Object> summary = jdbc.queryForMap(summarySql,
                groupId, farmerId, java.sql.Date.valueOf(from), java.sql.Date.valueOf(to));

        List<BigDecimal> debAmts = jdbc.queryForList(
                "SELECT DEB_AMT FROM BLOOMBUDDY_FARMER_TRANSACTION " +
                "WHERE GROUP_ID = ? AND FARMER_ID = ? AND TRANSACTION_DATE BETWEEN ? AND ? AND DEB_AMT > 0 " +
                "ORDER BY TRANSACTION_DATE DESC, FARMER_TRANSACTION_ID DESC",
                BigDecimal.class, groupId, farmerId, java.sql.Date.valueOf(from), java.sql.Date.valueOf(to)
        ).stream().map(RoundOffUtil::round).filter(d -> d.compareTo(BigDecimal.ZERO) > 0)
                .collect(Collectors.toList());
        String debitBreakdown = debAmts.stream()
                .map(d -> d.stripTrailingZeros().toPlainString())
                .collect(Collectors.joining(" + "));

        return new FarmerSalesDetailResult(
                items,
                RoundOffUtil.round((BigDecimal) summary.get("TOTAL")),
                RoundOffUtil.round((BigDecimal) summary.get("COMMISSION")),
                RoundOffUtil.round((BigDecimal) summary.get("TOTAL_NET_AMT")),
                RoundOffUtil.round((BigDecimal) summary.get("DEBIT")),
                RoundOffUtil.round((BigDecimal) summary.get("FINAL_AMT")),
                debitBreakdown,
                debAmts);
    }

    public List<BuyerSalesDetailItemDto> findBuyerSalesDetails(Long groupId, String buyerId,
                                                               LocalDate from, LocalDate to) {
        String sql =
                "SELECT SALES_DATE, FLOWER_TYPE, FARMER_NAME, TOTAL_WEIGHT, PERKG_RATE, PRICE " +
                "FROM BLOOMBUDDY_SALES " +
                "WHERE GROUP_ID = ? AND BUYER_ID = ? AND SALES_DATE BETWEEN ? AND ? " +
                "ORDER BY SALES_DATE ASC, SALES_ID ASC";
        return jdbc.query(sql, BUYER_ITEM_MAPPER,
                groupId, buyerId, java.sql.Date.valueOf(from), java.sql.Date.valueOf(to));
    }

    public ReportPageResult<SalesDetailRowDto> findSalesDetailsPage(Long groupId, String farmerId,
                                                                    ReportQuery query) {
        boolean filterFarmer = farmerId != null && !farmerId.trim().isEmpty();
        java.sql.Date from = java.sql.Date.valueOf(query.getFromDate());
        java.sql.Date to = java.sql.Date.valueOf(query.getToDate());
        List<Object> cteParams = new ArrayList<>(Arrays.asList(groupId, from, to));
        List<Object> filterParams = new ArrayList<>();
        String predicate = buildPredicate(query, COMMISSION_FILTERS, filterParams);
        String cte = TOTAL_COMMISSION_CTE + ", F AS (SELECT ID FROM AGG WHERE 1=1" + predicate + ")";
        List<Object> scopedParams = new ArrayList<>(cteParams);
        scopedParams.addAll(filterParams);

        String salesWhere = "WHERE s.GROUP_ID = ? AND s.SALES_DATE BETWEEN ? AND ? AND s.FARMER_ID IS NOT NULL"
                + (filterFarmer ? " AND s.FARMER_ID = ?" : "");
        List<Object> detailParams = new ArrayList<>(scopedParams);
        detailParams.add(groupId);
        detailParams.add(from);
        detailParams.add(to);
        if (filterFarmer) {
            detailParams.add(farmerId.trim());
        }

        String orderExpr = query.getSortField() == null
                ? "s.FARMER_NAME, s.SALES_DATE"
                : DETAIL_SORTS.get(query.getSortField()) + (query.isDesc() ? " DESC" : " ASC");
        long offset = (long) query.getPage() * query.getSize();
        String pageSql = cte +
                " SELECT s.SALES_DATE, s.FARMER_ID, s.FARMER_NAME, s.CUST_NAME, s.FLOWER_TYPE, " +
                "s.TOTAL_WEIGHT, s.PERKG_RATE, s.PRICE " +
                "FROM BLOOMBUDDY_SALES s JOIN F ON F.ID = s.FARMER_ID " + salesWhere +
                " ORDER BY " + orderExpr + ", s.SALES_ID ASC LIMIT ? OFFSET ?";
        List<Object> pageParams = new ArrayList<>(detailParams);
        pageParams.add(query.getSize());
        pageParams.add(Math.min(offset, Integer.MAX_VALUE));

        String summaryWhere = "WHERE t.GROUP_ID = ? AND t.SALES_DATE BETWEEN ? AND ?"
                + (filterFarmer ? " AND t.FARMER_ID = ?" : "");
        String totalsSql = cte +
                " SELECT COUNT(*) AS TOTAL_ELEMENTS, COALESCE(SUM(s.PRICE), 0) AS PRICE, " +
                "(SELECT COALESCE(SUM(t.COMMISSION_AMT), 0) FROM BLOOMBUDDY_SALES_TOTALSUMMARY t " +
                "JOIN F ON F.ID = t.FARMER_ID " + summaryWhere + ") AS COMMISSION_AMT " +
                "FROM BLOOMBUDDY_SALES s JOIN F ON F.ID = s.FARMER_ID " + salesWhere;
        List<Object> detailOnlyParams = detailParams.subList(scopedParams.size(), detailParams.size());
        List<Object> totalsParams = new ArrayList<>(scopedParams);
        totalsParams.addAll(detailOnlyParams);
        totalsParams.addAll(detailOnlyParams);

        List<SalesDetailRowDto> rows = jdbc.query(pageSql, SALES_DETAIL_MAPPER, pageParams.toArray());
        Map<String, Object> totalsRow = jdbc.queryForMap(totalsSql, totalsParams.toArray());
        long totalElements = ((Number) totalsRow.get("TOTAL_ELEMENTS")).longValue();
        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("price", RoundOffUtil.round((BigDecimal) totalsRow.get("PRICE")));
        totals.put("commissionAmt", RoundOffUtil.round((BigDecimal) totalsRow.get("COMMISSION_AMT")));
        return new ReportPageResult<>(rows, totalElements, query.getPage(), query.getSize(), totals);
    }

    /**
     * Server-paged detail rows for the Farmer Sales Report Total-row popup.
     * The filtered farmer set (F) is derived from the exact same CTE, name search and
     * column filters as the grid, so the detail rows and footer totals always match
     * what the Total row shows.
     */
    public ReportPageResult<FarmerSalesDetailItemDto> findFarmerSalesAllDetailsPage(Long groupId,
                                                                                     ReportQuery query) {
        java.sql.Date from = java.sql.Date.valueOf(query.getFromDate());
        java.sql.Date to = java.sql.Date.valueOf(query.getToDate());
        List<Object> filterParams = new ArrayList<>();
        String predicate = buildPredicate(query, FARMER_FILTERS, filterParams);
        List<Object> cteParams = new ArrayList<>(Arrays.asList(groupId, from, to));
        cteParams.addAll(filterParams);
        String cte = FARMER_SALES_CTE + ", F AS (SELECT ID FROM AGG WHERE 1=1" + predicate + ")";
        String detailWhere = "WHERE s.GROUP_ID = ? AND s.SALES_DATE BETWEEN ? AND ?";
        List<Object> detailParams = new ArrayList<>(cteParams);
        detailParams.add(groupId);
        detailParams.add(from);
        detailParams.add(to);

        String orderExpr = query.getSortField() == null
                ? "s.SALES_DATE, s.FARMER_NAME"
                : DETAIL_SORTS.get(query.getSortField()) + (query.isDesc() ? " DESC" : " ASC");
        long offset = (long) query.getPage() * query.getSize();
        String pageSql = cte +
                " SELECT s.SALES_DATE, s.FLOWER_TYPE, s.CUST_NAME, s.TOTAL_WEIGHT, s.PERKG_RATE, s.PRICE " +
                "FROM BLOOMBUDDY_SALES s JOIN F ON F.ID = s.FARMER_ID " + detailWhere +
                " ORDER BY " + orderExpr + ", s.SALES_ID ASC LIMIT ? OFFSET ?";
        List<Object> pageParams = new ArrayList<>(detailParams);
        pageParams.add(query.getSize());
        pageParams.add(Math.min(offset, Integer.MAX_VALUE));

        String countSql = cte + " SELECT COUNT(*) AS TOTAL_ELEMENTS FROM BLOOMBUDDY_SALES s " +
                "JOIN F ON F.ID = s.FARMER_ID " + detailWhere;
        List<FarmerSalesDetailItemDto> rows = jdbc.query(pageSql, FARMER_ITEM_MAPPER, pageParams.toArray());
        long totalElements = ((Number) jdbc.queryForMap(countSql, detailParams.toArray())
                .get("TOTAL_ELEMENTS")).longValue();
        Map<String, Object> totals = queryTotals(cte, " FROM AGG A JOIN F ON F.ID = A.ID",
                FARMER_TOTALS, cteParams, false);
        totals.remove("TOTAL_ELEMENTS");
        return new ReportPageResult<>(rows, totalElements, query.getPage(), query.getSize(), totals);
    }

    /**
     * Server-paged detail rows for the Buyer Purchase Report Total-row popup.
     * Reuses the buyer grid's CTE, direct-payment exclusion and column filters.
     */
    public ReportPageResult<BuyerSalesDetailItemDto> findBuyerSalesAllDetailsPage(Long groupId,
                                                                                  ReportQuery query) {
        java.sql.Date from = java.sql.Date.valueOf(query.getFromDate());
        java.sql.Date to = java.sql.Date.valueOf(query.getToDate());
        List<Object> cteParams = baseParams(groupId, query, 6);
        String extra = " AND " + directPaymentExclusion();
        cteParams.addAll(directPaymentExclusionParams());
        List<Object> filterParams = new ArrayList<>();
        String predicate = buildPredicate(query, BUYER_FILTERS, filterParams);
        cteParams.addAll(filterParams);
        String cte = BUYER_SALES_CTE + ", F AS (SELECT ID FROM AGG WHERE 1=1" + extra + predicate + ")";
        String detailWhere = "WHERE s.GROUP_ID = ? AND s.SALES_DATE BETWEEN ? AND ?";
        List<Object> detailParams = new ArrayList<>(cteParams);
        detailParams.add(groupId);
        detailParams.add(from);
        detailParams.add(to);

        String orderExpr = query.getSortField() == null
                ? "s.SALES_DATE, s.FARMER_NAME"
                : DETAIL_SORTS.get(query.getSortField()) + (query.isDesc() ? " DESC" : " ASC");
        long offset = (long) query.getPage() * query.getSize();
        String pageSql = cte +
                " SELECT s.SALES_DATE, s.FLOWER_TYPE, s.FARMER_NAME, s.TOTAL_WEIGHT, s.PERKG_RATE, s.PRICE " +
                "FROM BLOOMBUDDY_SALES s JOIN F ON F.ID = s.BUYER_ID " + detailWhere +
                " ORDER BY " + orderExpr + ", s.SALES_ID ASC LIMIT ? OFFSET ?";
        List<Object> pageParams = new ArrayList<>(detailParams);
        pageParams.add(query.getSize());
        pageParams.add(Math.min(offset, Integer.MAX_VALUE));

        String countSql = cte + " SELECT COUNT(*) AS TOTAL_ELEMENTS FROM BLOOMBUDDY_SALES s " +
                "JOIN F ON F.ID = s.BUYER_ID " + detailWhere;
        List<BuyerSalesDetailItemDto> rows = jdbc.query(pageSql, BUYER_ITEM_MAPPER, pageParams.toArray());
        long totalElements = ((Number) jdbc.queryForMap(countSql, detailParams.toArray())
                .get("TOTAL_ELEMENTS")).longValue();
        Map<String, Object> totals = queryTotals(cte, " FROM AGG A JOIN F ON F.ID = A.ID",
                BUYER_TOTALS, cteParams, false);
        totals.remove("TOTAL_ELEMENTS");
        return new ReportPageResult<>(rows, totalElements, query.getPage(), query.getSize(), totals);
    }
}
