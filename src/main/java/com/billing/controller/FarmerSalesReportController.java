package com.billing.controller;

import com.billing.config.GroupContext;
import com.billing.dto.ApiResponse;
import com.billing.dto.report.FarmerSalesDetailItemDto;
import com.billing.dto.report.FarmerSalesDetailResult;
import com.billing.dto.report.FarmerSalesReportRowDto;
import com.billing.dto.report.ReportPageResult;
import com.billing.dto.report.ReportQuery;
import com.billing.service.FarmerSalesReportService;
import com.billing.service.impl.ReportPagingServiceImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class FarmerSalesReportController {

    private static final Logger logger = LoggerFactory.getLogger(FarmerSalesReportController.class);

    private final FarmerSalesReportService farmerSalesReportService;
    private final ReportPagingServiceImpl reportPagingService;

    public FarmerSalesReportController(FarmerSalesReportService farmerSalesReportService,
                                       ReportPagingServiceImpl reportPagingService) {
        this.farmerSalesReportService = farmerSalesReportService;
        this.reportPagingService = reportPagingService;
    }

    @PostMapping("/farmer-sales-report/data")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getReportData(@RequestBody Map<String, String> request) {
        Long groupId = GroupContext.requireGroupId();
        try {
            String fromDateStr = request.get("fromDate");
            String toDateStr = request.get("toDate");

            if (fromDateStr == null || fromDateStr.trim().isEmpty()) {
                return ResponseEntity.badRequest().body(ApiResponse.error("From date is required"));
            }
            if (toDateStr == null || toDateStr.trim().isEmpty()) {
                return ResponseEntity.badRequest().body(ApiResponse.error("To date is required"));
            }

            LocalDate fromDate = LocalDate.parse(fromDateStr.trim());
            LocalDate toDate = LocalDate.parse(toDateStr.trim());
            if (fromDate.isAfter(toDate)) {
                return ResponseEntity.badRequest().body(ApiResponse.error("From date must not be after To date"));
            }

            List<Map<String, Object>> report = farmerSalesReportService.getFarmerSalesReport(groupId, fromDate, toDate);
            return ResponseEntity.ok(ApiResponse.success("OK", report));
        } catch (Exception e) {
            logger.error("getReportData: error", e);
            return ResponseEntity.status(500).body(ApiResponse.error("Failed to fetch report"));
        }
    }

    @PostMapping("/farmer-sales-report/page")
    public ResponseEntity<ApiResponse<ReportPageResult<FarmerSalesReportRowDto>>> getReportPage(
            @RequestBody Map<String, Object> request) {
        Long groupId = GroupContext.requireGroupId();
        try {
            ReportQuery query = ReportQuery.fromRequest(request, ReportPagingServiceImpl.sortWhitelist("farmerSales"));
            return ResponseEntity.ok(ApiResponse.success("OK",
                    reportPagingService.getFarmerSalesPage(groupId, query)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            logger.error("getReportPage: error", e);
            return ResponseEntity.status(500).body(ApiResponse.error("Failed to fetch report"));
        }
    }

    @GetMapping("/farmer-sales-report/details")
    public ResponseEntity<ApiResponse<FarmerSalesDetailResult>> getDetails(
            @RequestParam String farmerId,
            @RequestParam String from,
            @RequestParam String to) {
        Long groupId = GroupContext.requireGroupId();
        try {
            if (farmerId == null || farmerId.trim().isEmpty()) {
                return ResponseEntity.badRequest().body(ApiResponse.error("Farmer ID is required"));
            }
            LocalDate fromDate = LocalDate.parse(from.trim());
            LocalDate toDate = LocalDate.parse(to.trim());
            if (fromDate.isAfter(toDate)) {
                return ResponseEntity.badRequest().body(ApiResponse.error("From date must not be after To date"));
            }
            return ResponseEntity.ok(ApiResponse.success("OK",
                    reportPagingService.getFarmerSalesDetails(groupId, farmerId.trim(), fromDate, toDate)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            logger.error("getDetails: error", e);
            return ResponseEntity.status(500).body(ApiResponse.error("Failed to fetch farmer sales details"));
        }
    }

    @PostMapping("/farmer-sales-report/details/page")
    public ResponseEntity<ApiResponse<ReportPageResult<FarmerSalesDetailItemDto>>> getDetailsPage(
            @RequestBody Map<String, Object> request) {
        Long groupId = GroupContext.requireGroupId();
        try {
            ReportQuery query = ReportQuery.fromRequest(request, ReportPagingServiceImpl.sortWhitelist("salesDetails"));
            return ResponseEntity.ok(ApiResponse.success("OK",
                    reportPagingService.getFarmerSalesAllDetailsPage(groupId, query)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            logger.error("getDetailsPage: error", e);
            return ResponseEntity.status(500).body(ApiResponse.error("Failed to fetch farmer sales details"));
        }
    }
}
