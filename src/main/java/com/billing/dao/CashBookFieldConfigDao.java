package com.billing.dao;

import com.billing.entity.CashBookFieldConfig;

import java.sql.Connection;
import java.util.List;
import java.util.Map;

public interface CashBookFieldConfigDao {

    List<CashBookFieldConfig> findByGroupId(Long groupId);

    List<CashBookFieldConfig> findByGroupIdAndType(Long groupId, String fieldType);

    CashBookFieldConfig findByIdAndGroupId(Long fieldConfigId, Long groupId);

    CashBookFieldConfig findByIdAndGroupId(Long fieldConfigId, Long groupId, Connection conn);

    List<Long> findIdsByGroupIdAndType(Long groupId, String fieldType);

    int countByGroupIdAndType(Long groupId, String fieldType);

    int countByGroupIdAndTypeAndLabel(Long groupId, String fieldType, String label);

    Integer maxDisplayOrder(Long groupId, String fieldType);

    List<Map<String, Object>> findManualValueRowsByGroup(Long groupId);

    List<Map<String, Object>> findManualValueRowsByGroup(Long groupId, Connection conn);

    Long insert(CashBookFieldConfig config, Connection conn);

    int update(CashBookFieldConfig config, Connection conn);

    int deleteByIdAndGroupId(Long fieldConfigId, Long groupId, Connection conn);

    void updateDisplayOrder(Long fieldConfigId, Long groupId, int displayOrder, Connection conn);
}
