package com.billing.service.impl;

import com.billing.dao.FlowerMasterDao;
import com.billing.entity.FlowerMaster;
import com.billing.service.FlowerMasterService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class FlowerMasterServiceImpl implements FlowerMasterService {

    private static final Logger logger = LoggerFactory.getLogger(FlowerMasterServiceImpl.class);
    private final FlowerMasterDao flowerMasterDao;

    @Autowired
    public FlowerMasterServiceImpl(FlowerMasterDao flowerMasterDao) {
        this.flowerMasterDao = flowerMasterDao;
    }

    @Override
    public FlowerMaster saveFlower(FlowerMaster flowerMaster) {
        return flowerMasterDao.save(flowerMaster);
    }

    @Override
    public FlowerMaster getFlowerById(String flowerId) {
        return flowerMasterDao.findById(flowerId);
    }

    @Override
    public List<FlowerMaster> getFlowersByGroupId(Long groupId) {
        return flowerMasterDao.findByGroupId(groupId);
    }

    @Override
    public boolean existsByGroupIdAndFlowerName(Long groupId, String flowerName) {
        return flowerMasterDao.existsByGroupIdAndFlowerName(groupId, flowerName);
    }

    @Override
    public boolean existsByGroupIdAndFlowerNameExcludingId(Long groupId, String flowerName, String flowerId) {
        return flowerMasterDao.existsByGroupIdAndFlowerNameExcludingId(groupId, flowerName, flowerId);
    }

    @Override
    public void deleteFlower(String flowerId, Long groupId) {
        flowerMasterDao.deleteById(flowerId, groupId);
    }
}
