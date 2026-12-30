package com.billing.service.impl;

import com.billing.dao.impl.ReportPagingDaoImpl;
import com.billing.dto.report.BuyerSalesDetailItemDto;
import com.billing.dto.report.BuyerSalesReportRowDto;
import com.billing.dto.report.FarmerSalesDetailItemDto;
import com.billing.dto.report.FarmerSalesDetailResult;
import com.billing.dto.report.FarmerSalesReportRowDto;
import com.billing.dto.report.ReportPageResult;
import com.billing.dto.report.ReportQuery;
import com.billing.dto.report.SalesDetailRowDto;
import com.billing.dto.report.TotalCommissionRowDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Read-only service for the server-side paged report grids and on-demand detail popups.
 * The group scope always comes from GroupContext at the controller boundary.
 */
@Service
public class ReportPagingServiceImpl {

    private static final Logger logger = LoggerFactory.getLogger(ReportPagingServiceImpl.class);

    private final ReportPagingDaoImpl dao;

    public ReportPagingServiceImpl(ReportPagingDaoImpl dao) {
        this.dao = dao;
    }

    public static Map<String, String> sortWhitelist(String report) {
        return ReportPagingDaoImpl.sortWhitelist(report);
    }

    @Transactional(readOnly = true)
    public ReportPageResult<FarmerSalesReportRowDto> getFarmerSalesPage(Long groupId, ReportQuery query) {
        logger.info("getFarmerSalesPage: groupId={}, page={}, size={}", groupId, query.getPage(), query.getSize());
        return dao.findFarmerSalesPage(groupId, query);
    }

    @Transactional(readOnly = true)
    public ReportPageResult<BuyerSalesReportRowDto> getBuyerSalesPage(Long groupId, ReportQuery query) {
        logger.info("getBuyerSalesPage: groupId={}, page={}, size={}", groupId, query.getPage(), query.getSize());
        return dao.findBuyerSalesPage(groupId, query);
    }

    @Transactional(readOnly = true)
    public ReportPageResult<TotalCommissionRowDto> getTotalCommissionPage(Long groupId, ReportQuery query) {
        logger.info("getTotalCommissionPage: groupId={}, page={}, size={}", groupId, query.getPage(), query.getSize());
        return dao.findTotalCommissionPage(groupId, query);
    }

    @Transactional(readOnly = true)
    public FarmerSalesDetailResult getFarmerSalesDetails(Long groupId, String farmerId,
                                                         LocalDate from, LocalDate to) {
        return dao.findFarmerSalesDetails(groupId, farmerId, from, to);
    }

    @Transactional(readOnly = true)
    public List<BuyerSalesDetailItemDto> getBuyerSalesDetails(Long groupId, String buyerId,
                                                              LocalDate from, LocalDate to) {
        return dao.findBuyerSalesDetails(groupId, buyerId, from, to);
    }

    @Transactional(readOnly = true)
    public ReportPageResult<SalesDetailRowDto> getSalesDetailsPage(Long groupId, String farmerId,
                                                                   ReportQuery query) {
        return dao.findSalesDetailsPage(groupId, farmerId, query);
    }

    @Transactional(readOnly = true)
    public ReportPageResult<FarmerSalesDetailItemDto> getFarmerSalesAllDetailsPage(Long groupId,
                                                                                   ReportQuery query) {
        return dao.findFarmerSalesAllDetailsPage(groupId, query);
    }

    @Transactional(readOnly = true)
    public ReportPageResult<BuyerSalesDetailItemDto> getBuyerSalesAllDetailsPage(Long groupId,
                                                                                 ReportQuery query) {
        return dao.findBuyerSalesAllDetailsPage(groupId, query);
    }
}
