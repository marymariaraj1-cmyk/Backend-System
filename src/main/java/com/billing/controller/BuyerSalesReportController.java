package com.billing.controller;

import com.billing.config.GroupContext;
import com.billing.dto.ApiResponse;
import com.billing.dto.report.BuyerSalesDetailItemDto;
import com.billing.dto.report.BuyerSalesReportRowDto;
import com.billing.dto.report.ReportPageResult;
import com.billing.dto.report.ReportQuery;
import com.billing.service.BuyerSalesReportService;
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
public class BuyerSalesReportController {

    private static final Logger logger = LoggerFactory.getLogger(BuyerSalesReportController.class);

    private final BuyerSalesReportService buyerSalesReportService;
    private final ReportPagingServiceImpl reportPagingService;

    public BuyerSalesReportController(BuyerSalesReportService buyerSalesReportService,
                                      ReportPagingServiceImpl reportPagingService) {
        this.buyerSalesReportService = buyerSalesReportService;
        this.reportPagingService = reportPagingService;
    }

    @PostMapping("/buyer-sales-report/data")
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

            List<Map<String, Object>> report = buyerSalesReportService.getBuyerSalesReport(groupId, fromDate, toDate);
            return ResponseEntity.ok(ApiResponse.success("OK", report));
        } catch (Exception e) {
            logger.error("getReportData: error", e);
            return ResponseEntity.status(500).body(ApiResponse.error("Failed to fetch report"));
        }
    }

    @PostMapping("/buyer-sales-report/page")
    public ResponseEntity<ApiResponse<ReportPageResult<BuyerSalesReportRowDto>>> getReportPage(
            @RequestBody Map<String, Object> request) {
        Long groupId = GroupContext.requireGroupId();
        try {
            ReportQuery query = ReportQuery.fromRequest(request, ReportPagingServiceImpl.sortWhitelist("buyerSales"));
            return ResponseEntity.ok(ApiResponse.success("OK",
                    reportPagingService.getBuyerSalesPage(groupId, query)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            logger.error("getReportPage: error", e);
            return ResponseEntity.status(500).body(ApiResponse.error("Failed to fetch report"));
        }
    }

    @GetMapping("/buyer-sales-report/details")
    public ResponseEntity<ApiResponse<List<BuyerSalesDetailItemDto>>> getDetails(
            @RequestParam String buyerId,
            @RequestParam String from,
            @RequestParam String to) {
        Long groupId = GroupContext.requireGroupId();
        try {
            if (buyerId == null || buyerId.trim().isEmpty()) {
                return ResponseEntity.badRequest().body(ApiResponse.error("Buyer ID is required"));
            }
            LocalDate fromDate = LocalDate.parse(from.trim());
            LocalDate toDate = LocalDate.parse(to.trim());
            if (fromDate.isAfter(toDate)) {
                return ResponseEntity.badRequest().body(ApiResponse.error("From date must not be after To date"));
            }
            return ResponseEntity.ok(ApiResponse.success("OK",
                    reportPagingService.getBuyerSalesDetails(groupId, buyerId.trim(), fromDate, toDate)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            logger.error("getDetails: error", e);
            return ResponseEntity.status(500).body(ApiResponse.error("Failed to fetch buyer sales details"));
        }
    }

    @PostMapping("/buyer-sales-report/details/page")
    public ResponseEntity<ApiResponse<ReportPageResult<BuyerSalesDetailItemDto>>> getDetailsPage(
            @RequestBody Map<String, Object> request) {
        Long groupId = GroupContext.requireGroupId();
        try {
            ReportQuery query = ReportQuery.fromRequest(request, ReportPagingServiceImpl.sortWhitelist("salesDetails"));
            return ResponseEntity.ok(ApiResponse.success("OK",
                    reportPagingService.getBuyerSalesAllDetailsPage(groupId, query)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            logger.error("getDetailsPage: error", e);
            return ResponseEntity.status(500).body(ApiResponse.error("Failed to fetch buyer sales details"));
        }
    }
}
