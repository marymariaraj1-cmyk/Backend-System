package com.billing.service;

import com.billing.entity.GroupMaster;

import java.util.List;

public interface GroupMasterService {

    List<GroupMaster> getAllGroups();

    GroupMaster getGroupById(Long groupId);

    GroupMaster saveGroup(GroupMaster groupMaster);

    boolean existsByNameIgnoreCase(String groupName, Long excludeGroupId);
}
