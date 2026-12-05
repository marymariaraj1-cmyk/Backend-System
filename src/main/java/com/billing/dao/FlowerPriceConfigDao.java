package com.billing.dao;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface FlowerPriceConfigDao {

    List<Map<String, Object>> findAllFlowers(Long groupId);

    List<Map<String, Object>> findByGroupAndDate(Long groupId, LocalDate priceDate);

    Long findIdByGroupFlowerDate(Long groupId, String flowerId, LocalDate priceDate);

    void insert(Long groupId, Long clientId, String clientUsername, String flowerId, String flowerName,
                LocalDate priceDate, BigDecimal price, String createdBy);

    void updateByGroupFlowerDate(Long groupId, Long clientId, String clientUsername, String flowerName, LocalDate priceDate,
                                 BigDecimal price, String updatedBy, String flowerId);

    void updatePrice(Long groupId, Long priceConfigId, BigDecimal price, String updatedBy);

    void delete(Long groupId, Long priceConfigId);

    List<Map<String, Object>> findTickerData(Long groupId, LocalDate today);

    List<Map<String, Object>> findPriceHistory(Long groupId, String flowerId, LocalDate fromDate, LocalDate toDate);
}
