package com.billing.service.impl;

import com.billing.dao.CurrentDayProfitDao;
import com.billing.service.CurrentDayProfitService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class CurrentDayProfitServiceImpl implements CurrentDayProfitService {

    private static final Logger logger = LoggerFactory.getLogger(CurrentDayProfitServiceImpl.class);

    private final CurrentDayProfitDao currentDayProfitDao;

    public CurrentDayProfitServiceImpl(CurrentDayProfitDao currentDayProfitDao) {
        this.currentDayProfitDao = currentDayProfitDao;
    }

    @Override
    public List<Map<String, Object>> getTodaySummary(Long groupId) {
        logger.info("getTodaySummary: groupId={}", groupId);
        return currentDayProfitDao.findTodaySummary(groupId);
    }

    @Override
    public List<Map<String, Object>> getTodaySales(Long groupId, String farmerId) {
        logger.info("getTodaySales: groupId={}, farmerId={}", groupId, farmerId);
        return currentDayProfitDao.findTodaySales(groupId, farmerId);
    }
}
