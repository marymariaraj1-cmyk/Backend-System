package com.billing.service.impl;

import com.billing.dao.CurrentDayProfitDao;
import com.billing.service.CurrentDayProfitService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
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
    public List<Map<String, Object>> getSummary(Long groupId, LocalDate from, LocalDate to) {
        logger.info("getSummary: groupId={}, from={}, to={}", groupId, from, to);
        return currentDayProfitDao.findSummary(groupId, from, to);
    }

    @Override
    public List<Map<String, Object>> getSalesDetails(Long groupId, String farmerId, LocalDate from, LocalDate to) {
        logger.info("getSalesDetails: groupId={}, farmerId={}, from={}, to={}", groupId, farmerId, from, to);
        return currentDayProfitDao.findSalesDetails(groupId, farmerId, from, to);
    }
}
