package com.billing.dao;

import com.billing.entity.BuyerMaster;

import java.util.List;

public interface BuyerMasterDao {

    BuyerMaster save(BuyerMaster buyerMaster);

    BuyerMaster findById(String buyerId);

    List<BuyerMaster> findByGroupId(Long groupId);

    boolean existsByGroupIdAndBuyerName(Long groupId, String buyerName);

    boolean existsByGroupIdAndBuyerNameExcludingId(Long groupId, String buyerName, String buyerId);

    List<String> findNamesByGroupId(Long groupId);

    String findIdByNameAndGroupId(Long groupId, String buyerName);

    void deleteById(String buyerId, Long groupId);
}
