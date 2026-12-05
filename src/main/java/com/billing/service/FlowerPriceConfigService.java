package com.billing.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface FlowerPriceConfigService {

    List<Map<String, Object>> getFlowers(Long groupId);

    List<Map<String, Object>> getPrices(Long groupId, LocalDate priceDate);

    Map<String, Object> savePrices(Long groupId, Long clientId, String clientUsername, LocalDate priceDate,
                                   List<Map<String, Object>> items);

    void updatePrice(Long groupId, String updatedBy, Long priceConfigId, BigDecimal price);

    void deletePrice(Long groupId, Long priceConfigId);

    List<Map<String, Object>> getTickerData(Long groupId);

    List<Map<String, Object>> getPriceHistory(Long groupId, String flowerId, LocalDate fromDate, LocalDate toDate);
}
