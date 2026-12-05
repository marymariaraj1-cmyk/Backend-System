package com.billing.service;

import java.util.List;
import java.util.Map;

public interface CurrentDayProfitService {

    List<Map<String, Object>> getTodaySummary(Long groupId);

    List<Map<String, Object>> getTodaySales(Long groupId, String farmerId);
}
