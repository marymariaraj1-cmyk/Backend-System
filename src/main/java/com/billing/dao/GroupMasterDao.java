package com.billing.dao;

import com.billing.entity.GroupMaster;

import java.util.List;

public interface GroupMasterDao {

    List<GroupMaster> findAll();

    GroupMaster findById(Long groupId);

    GroupMaster findByNameIgnoreCase(String groupName);

    boolean existsByNameIgnoreCase(String groupName, Long excludeGroupId);

    GroupMaster save(GroupMaster groupMaster);
}
