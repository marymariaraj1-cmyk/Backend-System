package com.billing.controller;

import com.billing.config.GroupContext;
import com.billing.dto.ApiResponse;
import com.billing.dto.report.ReportPageResult;
import com.billing.dto.report.ReportQuery;
import com.billing.dto.report.SalesDetailRowDto;
import com.billing.dto.report.TotalCommissionRowDto;
import com.billing.service.CurrentDayProfitService;
import com.billing.service.impl.ReportPagingServiceImpl;
import com.billing.util.SalesUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class CurrentDayProfitController {

    private static final Logger logger = LoggerFactory.getLogger(CurrentDayProfitController.class);

    private final CurrentDayProfitService currentDayProfitService;
    private final ReportPagingServiceImpl reportPagingService;

    public CurrentDayProfitController(CurrentDayProfitService currentDayProfitService,
                                      ReportPagingServiceImpl reportPagingService) {
        this.currentDayProfitService = currentDayProfitService;
        this.reportPagingService = reportPagingService;
    }

    @GetMapping("/current-day-profit/data")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getSummary(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        Long groupId = GroupContext.requireGroupId();
        try {
            LocalDate fromDate = resolveDate(from, "from");
            LocalDate toDate = resolveDate(to, "to");
            validateRange(fromDate, toDate);
            List<Map<String, Object>> report = currentDayProfitService.getSummary(groupId, fromDate, toDate);
            return ResponseEntity.ok(ApiResponse.success("OK", report));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            logger.error("getSummary: error", e);
            return ResponseEntity.status(500).body(ApiResponse.error("Failed to fetch total commission report"));
        }
    }

    @PostMapping("/current-day-profit/sales-details")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getSalesDetails(@RequestBody Map<String, String> request) {
        Long groupId = GroupContext.requireGroupId();
        try {
            String farmerId = request == null ? null : request.get("farmerId");
            LocalDate fromDate = resolveDate(request == null ? null : request.get("from"), "from");
            LocalDate toDate = resolveDate(request == null ? null : request.get("to"), "to");
            validateRange(fromDate, toDate);
            List<Map<String, Object>> details = currentDayProfitService.getSalesDetails(groupId, farmerId, fromDate, toDate);
            return ResponseEntity.ok(ApiResponse.success("OK", details));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            logger.error("getSalesDetails: error", e);
            return ResponseEntity.status(500).body(ApiResponse.error("Failed to fetch sales details"));
        }
    }

    @PostMapping("/current-day-profit/page")
    public ResponseEntity<ApiResponse<ReportPageResult<TotalCommissionRowDto>>> getSummaryPage(
            @RequestBody Map<String, Object> request) {
        Long groupId = GroupContext.requireGroupId();
        try {
            ReportQuery query = ReportQuery.fromRequest(request, ReportPagingServiceImpl.sortWhitelist("totalCommission"));
            return ResponseEntity.ok(ApiResponse.success("OK",
                    reportPagingService.getTotalCommissionPage(groupId, query)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            logger.error("getSummaryPage: error", e);
            return ResponseEntity.status(500).body(ApiResponse.error("Failed to fetch total commission report"));
        }
    }

    @PostMapping("/current-day-profit/sales-details/page")
    public ResponseEntity<ApiResponse<ReportPageResult<SalesDetailRowDto>>> getSalesDetailsPage(
            @RequestBody Map<String, Object> request) {
        Long groupId = GroupContext.requireGroupId();
        try {
            ReportQuery query = ReportQuery.fromRequest(request, ReportPagingServiceImpl.sortWhitelist("salesDetails"));
            String farmerId = request == null ? null : String.valueOf(request.get("farmerId") == null ? "" : request.get("farmerId"));
            return ResponseEntity.ok(ApiResponse.success("OK",
                    reportPagingService.getSalesDetailsPage(groupId, farmerId, query)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            logger.error("getSalesDetailsPage: error", e);
            return ResponseEntity.status(500).body(ApiResponse.error("Failed to fetch sales details"));
        }
    }

    private static LocalDate resolveDate(String value, String field) {
        if (value == null || value.isBlank()) {
            // Use the same business "today" as the rest of the app (Asia/Kolkata by default).
            return SalesUtil.today();
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid " + field + " date. Use yyyy-MM-dd.");
        }
    }

    private static void validateRange(LocalDate from, LocalDate to) {
        LocalDate today = SalesUtil.today();
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("From date must not be after To date.");
        }
        if (from.isAfter(today) || to.isAfter(today)) {
            throw new IllegalArgumentException("Future dates are not allowed.");
        }
    }
}
