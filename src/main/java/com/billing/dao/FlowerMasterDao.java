package com.billing.dao;

import com.billing.entity.FlowerMaster;

import java.util.List;

public interface FlowerMasterDao {

    FlowerMaster save(FlowerMaster flowerMaster);

    FlowerMaster findById(String flowerId);

    List<FlowerMaster> findByGroupId(Long groupId);

    boolean existsByGroupIdAndFlowerName(Long groupId, String flowerName);

    boolean existsByGroupIdAndFlowerNameExcludingId(Long groupId, String flowerName, String flowerId);

    List<String> findNamesByGroupId(Long groupId);

    String findIdByNameAndGroupId(Long groupId, String flowerName);

    void deleteById(String flowerId, Long groupId);
}
