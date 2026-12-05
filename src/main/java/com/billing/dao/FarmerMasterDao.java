package com.billing.dao;

import com.billing.entity.FarmerMaster;

import java.util.List;

public interface FarmerMasterDao {

    FarmerMaster save(FarmerMaster farmerMaster);

    FarmerMaster findById(String farmerId);

    List<FarmerMaster> findByGroupId(Long groupId);

    boolean existsByGroupIdAndFarmerName(Long groupId, String farmerName);

    boolean existsByGroupIdAndFarmerNameExcludingId(Long groupId, String farmerName, String farmerId);

    List<String> findNamesByGroupId(Long groupId);

    String findIdByNameAndGroupId(Long groupId, String farmerName);

    void deleteById(String farmerId, Long groupId);
}
