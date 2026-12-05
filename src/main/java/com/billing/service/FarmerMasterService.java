package com.billing.service;

import com.billing.entity.FarmerMaster;

import java.util.List;

public interface FarmerMasterService {
    FarmerMaster saveFarmer(FarmerMaster farmerMaster);
    FarmerMaster getFarmerById(String farmerId);
    List<FarmerMaster> getFarmersByGroupId(Long groupId);
    boolean existsByGroupIdAndFarmerName(Long groupId, String farmerName);
    boolean existsByGroupIdAndFarmerNameExcludingId(Long groupId, String farmerName, String farmerId);
    void deleteFarmer(String farmerId, Long groupId);
}
