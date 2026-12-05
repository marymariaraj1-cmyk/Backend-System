package com.billing.controller;

import com.billing.config.GroupContext;
import com.billing.config.SessionConfig;
import com.billing.dto.ApiResponse;
import com.billing.dto.FarmerTransactionRequestDto;
import com.billing.entity.FarmerTransaction;
import com.billing.service.FarmerTransactionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/farmer-transaction")
public class FarmerTransactionController {

    private static final Logger logger = LoggerFactory.getLogger(FarmerTransactionController.class);

    private final FarmerTransactionService farmerTransactionService;

    public FarmerTransactionController(FarmerTransactionService farmerTransactionService) {
        this.farmerTransactionService = farmerTransactionService;
    }

    @GetMapping("/master-data")
    public ResponseEntity<ApiResponse<Map<String, List<String>>>> getMasterData() {
        Long groupId = GroupContext.getGroupId();
        Map<String, List<String>> data = new HashMap<>();
        data.put("farmers", farmerTransactionService.getFarmerNames(groupId));
        return ResponseEntity.ok(ApiResponse.success("OK", data));
    }

    @PostMapping("/save")
    public ResponseEntity<ApiResponse<FarmerTransaction>> save(@RequestBody FarmerTransactionRequestDto request) {
        Long groupId = GroupContext.getGroupId();
        Long clientId = GroupContext.getClientId();
        String clientUsername = GroupContext.getUsername();
        logger.info("save: received farmer transaction for farmer={}, date={}, groupId={}, clientId={}",
                request.getFarmerName(), request.getTransactionDate(), groupId, clientId);
        FarmerTransaction saved = farmerTransactionService.saveTransaction(
                request.getFarmerName(), request.getTransactionDate(),
                request.getExcessDebitAmt(), request.getDebitAmt(), request.getPaymentMode(),
                groupId, clientId, clientUsername);
        return ResponseEntity.ok(ApiResponse.success("Transaction saved successfully", saved));
    }

    @GetMapping("/history")
    public ResponseEntity<ApiResponse<List<FarmerTransaction>>> history(@RequestParam String farmerName,
                                                                        @RequestParam String fromDate,
                                                                        @RequestParam String toDate) {
        Long groupId = GroupContext.getGroupId();
        Long clientId = GroupContext.getClientId();
        String clientUsername = GroupContext.getUsername();
        logger.info("history: farmer={}, from={}, to={}, groupId={}, clientId={}", farmerName, fromDate, toDate, groupId, clientId);
        List<FarmerTransaction> history = farmerTransactionService.getTransactionHistory(farmerName, fromDate, toDate, groupId, clientId);
        return ResponseEntity.ok(ApiResponse.success("OK", history));
    }

    @PutMapping("/update")
    public ResponseEntity<ApiResponse<FarmerTransaction>> update(@RequestBody FarmerTransactionRequestDto request) {
        Long groupId = GroupContext.getGroupId();
        Long clientId = GroupContext.getClientId();
        String clientUsername = GroupContext.getUsername();
        logger.info("update: farmerTransactionId={}, groupId={}, clientId={}", request.getFarmerTransactionId(), groupId, clientId);
        FarmerTransaction updated = farmerTransactionService.updateTransaction(
                request.getFarmerTransactionId(), request.getExcessDebitAmt(), request.getDebitAmt(),
                request.getPaymentMode(), groupId, clientId);
        return ResponseEntity.ok(ApiResponse.success("Transaction updated successfully", updated));
    }

    @DeleteMapping("/delete")
    public ResponseEntity<ApiResponse<Void>> delete(@RequestParam Long farmerTransactionId) {
        Long groupId = GroupContext.getGroupId();
        Long clientId = GroupContext.getClientId();
        String clientUsername = GroupContext.getUsername();
        logger.info("delete: farmerTransactionId={}, groupId={}, clientId={}", farmerTransactionId, groupId, clientId);
        farmerTransactionService.deleteTransaction(farmerTransactionId, groupId, clientId);
        return ResponseEntity.ok(ApiResponse.success("Transaction deleted successfully", null));
    }
}
