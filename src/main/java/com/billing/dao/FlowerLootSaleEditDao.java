package com.billing.dao;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface FlowerLootSaleEditDao {

    List<Map<String, Object>> fetchFlowerLootSaleRows(Long groupId, String flowerType, LocalDate salesDate, String saleSlotId);

    List<String> findFlowerLootSaleSlotIds(Long groupId, String flowerType, LocalDate salesDate);

    List<Map<String, Object>> findFarmerDayRows(Long groupId, String farmerId, LocalDate salesDate, Connection conn);

    void updateSalesRowFarmerName(Long salesId, Long groupId, String farmerName, String farmerId, Connection conn);
}
