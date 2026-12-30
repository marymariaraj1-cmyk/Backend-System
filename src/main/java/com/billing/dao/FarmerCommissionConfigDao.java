package com.billing.dao;

import com.billing.entity.FarmerCommissionConfig;

import java.sql.Connection;
import java.util.List;

public interface FarmerCommissionConfigDao {
    FarmerCommissionConfig findByGroupId(Long groupId, Connection conn);

    FarmerCommissionConfig findByGroupId(Long groupId);

    List<FarmerCommissionConfig> findAllByGroupId(Long groupId);

    void saveOrUpdate(FarmerCommissionConfig config, Connection conn);

    void saveOrUpdate(FarmerCommissionConfig config);
}
