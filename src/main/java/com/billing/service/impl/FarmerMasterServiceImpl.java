package com.billing.service.impl;

import com.billing.dao.FarmerMasterDao;
import com.billing.entity.FarmerMaster;
import com.billing.service.FarmerMasterService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class FarmerMasterServiceImpl implements FarmerMasterService {

    private static final Logger logger = LoggerFactory.getLogger(FarmerMasterServiceImpl.class);
    private final FarmerMasterDao farmerMasterDao;

    @Autowired
    public FarmerMasterServiceImpl(FarmerMasterDao farmerMasterDao) {
        this.farmerMasterDao = farmerMasterDao;
    }

    @Override
    public FarmerMaster saveFarmer(FarmerMaster farmerMaster) {
        return farmerMasterDao.save(farmerMaster);
    }

    @Override
    public FarmerMaster getFarmerById(String farmerId) {
        return farmerMasterDao.findById(farmerId);
    }

    @Override
    public List<FarmerMaster> getFarmersByGroupId(Long groupId) {
        return farmerMasterDao.findByGroupId(groupId);
    }

    @Override
    public boolean existsByGroupIdAndFarmerName(Long groupId, String farmerName) {
        return farmerMasterDao.existsByGroupIdAndFarmerName(groupId, farmerName);
    }

    @Override
    public boolean existsByGroupIdAndFarmerNameExcludingId(Long groupId, String farmerName, String farmerId) {
        return farmerMasterDao.existsByGroupIdAndFarmerNameExcludingId(groupId, farmerName, farmerId);
    }

    @Override
    public void deleteFarmer(String farmerId, Long groupId) {
        farmerMasterDao.deleteById(farmerId, groupId);
    }
}
