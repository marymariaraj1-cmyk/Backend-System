package com.billing.service.impl;

import com.billing.dao.BagCountConfigDao;
import com.billing.service.BagCountConfigService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
public class BagCountConfigServiceImpl implements BagCountConfigService {

    private static final Logger logger = LoggerFactory.getLogger(BagCountConfigServiceImpl.class);

    private final BagCountConfigDao bagCountConfigDao;

    public BagCountConfigServiceImpl(BagCountConfigDao bagCountConfigDao) {
        this.bagCountConfigDao = bagCountConfigDao;
    }

    @Override
    public List<Map<String, Object>> getFlowers(Long groupId) {
        return bagCountConfigDao.findAllFlowers(groupId);
    }

    @Override
    public List<Map<String, Object>> getFarmers(Long groupId) {
        return bagCountConfigDao.findAllFarmers(groupId);
    }

    @Override
    public List<Map<String, Object>> getConfigs(Long groupId) {
        return bagCountConfigDao.findAll(groupId);
    }

    @Override
    public Map<String, Object> getConfig(Long groupId, String farmerId, String flowerId, LocalDate salesDate) {
        return bagCountConfigDao.findByFarmerFlowerAndDate(groupId, farmerId, flowerId, salesDate);
    }

    @Override
    public List<Map<String, Object>> getConfigReport(Long groupId, String farmerId,
                                                     LocalDate fromDate, LocalDate toDate) {
        return bagCountConfigDao.findForReport(groupId, farmerId, fromDate, toDate);
    }

    @Override
    public void saveConfig(Long groupId, Long clientId, String clientUsername, String farmerId, String farmerName,
                           String flowerId, String flowerName, LocalDate salesDate, Integer bagCount) {
        bagCountConfigDao.upsert(groupId, clientId, clientUsername, farmerId, farmerName,
                flowerId, flowerName, salesDate, bagCount);
    }

    @Override
    public void deleteConfig(Long groupId, String farmerId, String flowerId, LocalDate salesDate) {
        bagCountConfigDao.delete(groupId, farmerId, flowerId, salesDate);
    }

    @Override
    public int getSavedBagTotal(Long groupId, String farmerId, String flowerId, LocalDate salesDate) {
        Integer total = bagCountConfigDao.sumBagCountForFarmerFlowerAndDate(groupId, farmerId, flowerId, salesDate);
        return total == null ? 0 : total;
    }
}
