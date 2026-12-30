package com.billing.service.impl;

import com.billing.dao.BuyerMasterDao;
import com.billing.entity.BuyerMaster;
import com.billing.service.BuyerMasterService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class BuyerMasterServiceImpl implements BuyerMasterService {

    private static final Logger logger = LoggerFactory.getLogger(BuyerMasterServiceImpl.class);
    private final BuyerMasterDao buyerMasterDao;

    @Autowired
    public BuyerMasterServiceImpl(BuyerMasterDao buyerMasterDao) {
        this.buyerMasterDao = buyerMasterDao;
    }

    @Override
    public BuyerMaster saveBuyer(BuyerMaster buyerMaster) {
        return buyerMasterDao.save(buyerMaster);
    }

    @Override
    public BuyerMaster getBuyerById(String buyerId) {
        return buyerMasterDao.findById(buyerId);
    }

    @Override
    public List<BuyerMaster> getBuyersByGroupId(Long groupId) {
        return buyerMasterDao.findByGroupId(groupId);
    }

    @Override
    public boolean existsByGroupIdAndBuyerName(Long groupId, String buyerName) {
        return buyerMasterDao.existsByGroupIdAndBuyerName(groupId, buyerName);
    }

    @Override
    public boolean existsByGroupIdAndBuyerNameExcludingId(Long groupId, String buyerName, String buyerId) {
        return buyerMasterDao.existsByGroupIdAndBuyerNameExcludingId(groupId, buyerName, buyerId);
    }

    @Override
    public void deleteBuyer(String buyerId, Long groupId) {
        buyerMasterDao.deleteById(buyerId, groupId);
    }
}
