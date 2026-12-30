package com.billing.dao;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface BagCountConfigDao {

    List<Map<String, Object>> findAllFlowers(Long groupId);

    List<Map<String, Object>> findAllFarmers(Long groupId);

    List<Map<String, Object>> findAll(Long groupId);

    Map<String, Object> findByFarmerFlowerAndDate(Long groupId, String farmerId, String flowerId, LocalDate salesDate);

    List<Map<String, Object>> findForReport(Long groupId, String farmerId, LocalDate fromDate, LocalDate toDate);

    void upsert(Long groupId, Long clientId, String clientUsername, String farmerId, String farmerName,
                String flowerId, String flowerName, LocalDate salesDate, Integer bagCount);

    void delete(Long groupId, String farmerId, String flowerId, LocalDate salesDate);

    Integer sumBagCountForFarmerFlowerAndDate(Long groupId, String farmerId, String flowerId, LocalDate salesDate);
}
