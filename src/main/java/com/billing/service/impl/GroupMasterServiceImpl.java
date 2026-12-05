package com.billing.service.impl;

import com.billing.dao.GroupMasterDao;
import com.billing.entity.GroupMaster;
import com.billing.service.GroupMasterService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class GroupMasterServiceImpl implements GroupMasterService {

    private static final Logger logger = LoggerFactory.getLogger(GroupMasterServiceImpl.class);
    private static final int MAX_NAME_LENGTH = 100;

    private final GroupMasterDao groupMasterDao;

    @Autowired
    public GroupMasterServiceImpl(GroupMasterDao groupMasterDao) {
        this.groupMasterDao = groupMasterDao;
    }

    @Override
    public List<GroupMaster> getAllGroups() {
        return groupMasterDao.findAll();
    }

    @Override
    public GroupMaster getGroupById(Long groupId) {
        return groupMasterDao.findById(groupId);
    }

    @Override
    public GroupMaster saveGroup(GroupMaster groupMaster) {
        String name = groupMaster.getGroupName() != null ? groupMaster.getGroupName().trim() : null;
        if (name == null || name.isEmpty()) {
            throw new IllegalArgumentException("Group name is required");
        }
        if (name.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("Group name must be 100 characters or fewer");
        }

        Long groupId = groupMaster.getGroupId();
        if (groupId != null && groupMasterDao.findById(groupId) == null) {
            throw new IllegalArgumentException("Group not found");
        }
        if (groupMasterDao.existsByNameIgnoreCase(name, groupId)) {
            throw new IllegalArgumentException("Group name already exists");
        }

        groupMaster.setGroupName(name);
        logger.info("saveGroup: groupId={}, groupName={}", groupId, name);
        return groupMasterDao.save(groupMaster);
    }

    @Override
    public boolean existsByNameIgnoreCase(String groupName, Long excludeGroupId) {
        return groupMasterDao.existsByNameIgnoreCase(groupName, excludeGroupId);
    }
}
