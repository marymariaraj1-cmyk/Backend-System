package com.billing.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface BagCountConfigService {

    List<Map<String, Object>> getFlowers(Long groupId);

    List<Map<String, Object>> getFarmers(Long groupId);

    List<Map<String, Object>> getConfigs(Long groupId);

    Map<String, Object> getConfig(Long groupId, String farmerId, String flowerId, LocalDate salesDate);

    List<Map<String, Object>> getConfigReport(Long groupId, String farmerId, LocalDate fromDate, LocalDate toDate);

    void saveConfig(Long groupId, Long clientId, String clientUsername, String farmerId, String farmerName,
                    String flowerId, String flowerName, LocalDate salesDate, Integer bagCount);

    void deleteConfig(Long groupId, String farmerId, String flowerId, LocalDate salesDate);

    int getSavedBagTotal(Long groupId, String farmerId, String flowerId, LocalDate salesDate);
}
