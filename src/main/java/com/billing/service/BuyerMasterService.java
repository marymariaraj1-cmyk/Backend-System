package com.billing.service;

import com.billing.entity.BuyerMaster;

import java.util.List;

public interface BuyerMasterService {
    BuyerMaster saveBuyer(BuyerMaster buyerMaster);
    BuyerMaster getBuyerById(String buyerId);
    List<BuyerMaster> getBuyersByGroupId(Long groupId);
    boolean existsByGroupIdAndBuyerName(Long groupId, String buyerName);
    boolean existsByGroupIdAndBuyerNameExcludingId(Long groupId, String buyerName, String buyerId);
    void deleteBuyer(String buyerId, Long groupId);
}
