package com.billing.service;

import com.billing.entity.FarmerCommissionConfig;

import java.math.BigDecimal;
import java.util.List;

public interface FarmerCommissionConfigService {
    BigDecimal getCommissionPercent(Long groupId);

    List<FarmerCommissionConfig> getAllConfigs(Long groupId);

    FarmerCommissionConfig saveOrUpdate(Long groupId, Long clientId, String clientUsername, BigDecimal commissionPercent, String description);
}
