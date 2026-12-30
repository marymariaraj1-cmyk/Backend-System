package com.billing.service;

import com.billing.entity.FlowerMaster;

import java.util.List;

public interface FlowerMasterService {
    FlowerMaster saveFlower(FlowerMaster flowerMaster);
    FlowerMaster getFlowerById(String flowerId);
    List<FlowerMaster> getFlowersByGroupId(Long groupId);
    boolean existsByGroupIdAndFlowerName(Long groupId, String flowerName);
    boolean existsByGroupIdAndFlowerNameExcludingId(Long groupId, String flowerName, String flowerId);
    void deleteFlower(String flowerId, Long groupId);
}
