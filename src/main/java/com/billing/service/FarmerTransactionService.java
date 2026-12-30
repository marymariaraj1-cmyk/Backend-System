package com.billing.service;

import com.billing.entity.FarmerTransaction;

import java.util.List;

public interface FarmerTransactionService {

    List<String> getFarmerNames(Long groupId);

    FarmerTransaction saveTransaction(String farmerName, String transactionDate,
                                      String excessDebitAmt, String debitAmt, String paymentMode,
                                      Long groupId, Long clientId, String clientUsername);

    List<FarmerTransaction> getTransactionHistory(String farmerName, String fromDate, String toDate, Long groupId, Long clientId);

    FarmerTransaction updateTransaction(Long farmerTransactionId, String excessDebitAmt,
                                        String debitAmt, String paymentMode, Long groupId, Long clientId);

    void deleteTransaction(Long farmerTransactionId, Long groupId, Long clientId);
}
