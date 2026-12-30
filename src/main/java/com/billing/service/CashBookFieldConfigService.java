package com.billing.service;

import com.billing.dto.CashBookFieldConfigRequest;

import java.util.List;
import java.util.Map;

public interface CashBookFieldConfigService {

    List<Map<String, Object>> listFields(Long groupId);

    Map<String, Object> create(Long groupId, Long clientId, String clientUsername, CashBookFieldConfigRequest request);

    Map<String, Object> update(Long groupId, String clientUsername, CashBookFieldConfigRequest request);

    void delete(Long groupId, Long fieldConfigId);

    void reorder(Long groupId, String fieldType, List<Long> orderedIds);
}
