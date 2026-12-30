package com.billing.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface OpeningBalanceConfigDao {

    List<Map<String, Object>> findAllFarmers(Long groupId);

    List<Map<String, Object>> findAllBuyers(Long groupId);

    Map<String, BigDecimal> findFarmerOpeningBalances(Long groupId);

    Map<String, BigDecimal> findBuyerOpeningBalances(Long groupId);

    Map<String, LocalDate> findFarmerOpeningBalanceDates(Long groupId);

    Map<String, LocalDate> findBuyerOpeningBalanceDates(Long groupId);

    BigDecimal findFarmerOpeningBalance(Long groupId, String farmerId);

    BigDecimal findBuyerOpeningBalance(Long groupId, String buyerId);

    LocalDate findFarmerOpeningBalanceDate(Long groupId, String farmerId);

    LocalDate findBuyerOpeningBalanceDate(Long groupId, String buyerId);

    BigDecimal findFarmerOpeningBalance(Long groupId, String farmerId, Connection conn);

    BigDecimal findBuyerOpeningBalance(Long groupId, String buyerId, Connection conn);

    LocalDate findFarmerOpeningBalanceDate(Long groupId, String farmerId, Connection conn);

    LocalDate findBuyerOpeningBalanceDate(Long groupId, String buyerId, Connection conn);

    boolean isFarmerLedgerSettled(Long groupId, String farmerId, LocalDate date);

    boolean isBuyerLedgerSettled(Long groupId, String buyerId, LocalDate date);

    boolean isFarmerLedgerSettled(Connection conn, Long groupId, String farmerId, LocalDate date);

    boolean isBuyerLedgerSettled(Connection conn, Long groupId, String buyerId, LocalDate date);

    void upsertFarmerOpeningBalance(Long groupId, Long clientId, String clientUsername, String farmerId, BigDecimal openingBalance, LocalDate openingBalanceDate);

    void upsertBuyerOpeningBalance(Long groupId, Long clientId, String clientUsername, String buyerId, BigDecimal openingBalance, LocalDate openingBalanceDate);

    void upsertFarmerOpeningBalance(Connection conn, Long groupId, Long clientId, String clientUsername, String farmerId, BigDecimal openingBalance, LocalDate openingBalanceDate);

    void upsertBuyerOpeningBalance(Connection conn, Long groupId, Long clientId, String clientUsername, String buyerId, BigDecimal openingBalance, LocalDate openingBalanceDate);

    void clearFarmerOpeningBalance(Long groupId, String farmerId, Connection conn);

    void clearBuyerOpeningBalance(Long groupId, String buyerId, Connection conn);
}
