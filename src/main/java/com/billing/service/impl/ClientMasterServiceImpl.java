package com.billing.service.impl;

import com.billing.config.GroupContext;
import com.billing.dao.ClientMasterDao;
import com.billing.dao.GroupMasterDao;
import com.billing.entity.ClientMaster;
import com.billing.entity.GroupMaster;
import com.billing.service.ClientMasterService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ClientMasterServiceImpl implements ClientMasterService {

    private static final Logger logger = LoggerFactory.getLogger(ClientMasterServiceImpl.class);

    private final ClientMasterDao clientMasterDao;
    private final GroupMasterDao groupMasterDao;

    @Autowired
    public ClientMasterServiceImpl(ClientMasterDao clientMasterDao, GroupMasterDao groupMasterDao) {
        this.clientMasterDao = clientMasterDao;
        this.groupMasterDao = groupMasterDao;
    }

    @Override
    public ClientMaster saveClient(ClientMaster clientMaster) {
        Long groupId = clientMaster.getGroupId();
        if (groupId == null || groupId <= 0L) {
            throw new IllegalArgumentException("Group is required");
        }

        GroupMaster group = groupMasterDao.findById(groupId);
        if (group == null) {
            throw new IllegalArgumentException("Selected group does not exist");
        }
        clientMaster.setGroupName(group.getGroupName());

        if (clientMaster.getClientId() != null) {
            ClientMaster existing = clientMasterDao.findById(clientMaster.getClientId());
            if (existing == null) {
                throw new IllegalArgumentException("Client not found");
            }
            boolean groupChanged = existing.getGroupId() == null || !existing.getGroupId().equals(groupId);
            if (groupChanged && clientMasterDao.hasGroupScopedData(clientMaster.getClientId())) {
                throw new IllegalArgumentException("This client already has data. Its group cannot be changed.");
            }
        }

        String actorUsername = GroupContext.getUsername();
        logger.info("saveClient: clientId={}, groupId={}, actor={}", clientMaster.getClientId(), groupId, actorUsername);
        return clientMasterDao.save(clientMaster, actorUsername);
    }

    @Override
    public ClientMaster getClientById(Long clientId) {
        return clientMasterDao.findById(clientId);
    }

    @Override
    public ClientMaster getClientByUsername(String username) {
        return clientMasterDao.findByUsername(username);
    }

    @Override
    public List<ClientMaster> getAllClients() {
        return clientMasterDao.findAll();
    }

    @Override
    public void deleteClient(Long clientId) {
        clientMasterDao.deleteById(clientId);
    }

    @Override
    public boolean existsByUsername(String username) {
        return clientMasterDao.existsByUsername(username);
    }
}
