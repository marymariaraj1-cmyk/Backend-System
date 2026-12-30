package com.billing.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface CurrentDayProfitService {

    List<Map<String, Object>> getSummary(Long groupId, LocalDate from, LocalDate to);

    List<Map<String, Object>> getSalesDetails(Long groupId, String farmerId, LocalDate from, LocalDate to);
}
