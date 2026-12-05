package com.billing.dao;

import com.billing.entity.ClientMaster;

import java.util.List;

public interface ClientMasterDao {

    ClientMaster save(ClientMaster clientMaster, String actorUsername);

    ClientMaster findById(Long clientId);

    ClientMaster findByUsername(String username);

    List<ClientMaster> findAll();

    void deleteById(Long clientId);

    boolean existsByUsername(String username);

    /**
     * True when the client created at least one row in any group-scoped table
     * other than CLIENT_MASTER. Used to block a group change (Phase 1 rule).
     */
    boolean hasGroupScopedData(Long clientId);
}
