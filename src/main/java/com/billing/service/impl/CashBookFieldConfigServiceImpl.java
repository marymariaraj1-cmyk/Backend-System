package com.billing.service.impl;

import com.billing.dao.CashBookFieldConfigDao;
import com.billing.dto.CashBookFieldConfigRequest;
import com.billing.dto.ManualAmountEntry;
import com.billing.entity.CashBookFieldConfig;
import com.billing.service.CashBookFieldConfigService;
import com.billing.util.ManualValuesUtil;
import com.billing.util.SalesUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

@Service
public class CashBookFieldConfigServiceImpl implements CashBookFieldConfigService {

    private static final Logger logger = LoggerFactory.getLogger(CashBookFieldConfigServiceImpl.class);

    private static final int MAX_FIELDS_PER_TYPE = 25;
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private final DataSource dataSource;
    private final CashBookFieldConfigDao configDao;

    public CashBookFieldConfigServiceImpl(DataSource dataSource, CashBookFieldConfigDao configDao) {
        this.dataSource = dataSource;
        this.configDao = configDao;
    }

    @Override
    public List<Map<String, Object>> listFields(Long groupId) {
        List<CashBookFieldConfig> configs = configDao.findByGroupId(groupId);
        Map<String, List<LocalDate>> usedDatesByKey = scanUsedDates(groupId, null);
        List<Map<String, Object>> result = new ArrayList<>();
        for (CashBookFieldConfig config : configs) {
            List<LocalDate> dates = usedDatesByKey.getOrDefault(
                    usageKey(config.getFieldType(), config.getFieldLabel()), List.of());
            result.add(toMap(config, !dates.isEmpty(), dates));
        }
        return result;
    }

    @Override
    public Map<String, Object> create(Long groupId, Long clientId, String clientUsername, CashBookFieldConfigRequest request) {
        String type = normalizeType(request != null ? request.getFieldType() : null);
        String label = ManualValuesUtil.normalizeLabel(request.getLabel());
        String labelTa = normalizeTa(request.getLabelTa());

        if (configDao.countByGroupIdAndTypeAndLabel(groupId, type, label) > 0) {
            throw new IllegalArgumentException("This label already exists on this side");
        }
        int existing = configDao.countByGroupIdAndType(groupId, type);
        if (existing >= MAX_FIELDS_PER_TYPE) {
            throw new IllegalArgumentException("Maximum " + MAX_FIELDS_PER_TYPE + " fields per type");
        }
        Integer max = configDao.maxDisplayOrder(groupId, type);

        return withTransaction(conn -> {
            CashBookFieldConfig config = new CashBookFieldConfig();
            config.setClientId(clientId);
            config.setGroupId(groupId);
            config.setClientUsername(clientUsername);
            config.setFieldLabel(label);
            config.setFieldLabelTa(labelTa);
            config.setFieldType(type);
            config.setDisplayOrder((max != null ? max : 0) + 1);
            config.setCreatedBy(clientUsername);
            config.setCreatedDate(SalesUtil.now());
            config.setUpdatedBy(clientUsername);
            config.setUpdatedDate(SalesUtil.now());
            Long id = configDao.insert(config, conn);
            config.setFieldConfigId(id);
            return toMap(config, false, List.of());
        });
    }

    @Override
    public Map<String, Object> update(Long groupId, String clientUsername, CashBookFieldConfigRequest request) {
        if (request == null || request.getFieldConfigId() == null) {
            throw new IllegalArgumentException("Field id is required");
        }
        String label = ManualValuesUtil.normalizeLabel(request.getLabel());
        String labelTa = normalizeTa(request.getLabelTa());
        Long fieldConfigId = request.getFieldConfigId();

        return withTransaction(conn -> {
            CashBookFieldConfig existing = configDao.findByIdAndGroupId(fieldConfigId, groupId, conn);
            if (existing == null) {
                throw new IllegalArgumentException("Field not found for this group");
            }
            boolean duplicateLabel = configDao.findByGroupIdAndType(groupId, existing.getFieldType())
                    .stream()
                    .anyMatch(f -> !f.getFieldConfigId().equals(fieldConfigId)
                            && f.getFieldLabel().trim().equalsIgnoreCase(label));
            if (duplicateLabel) {
                throw new IllegalArgumentException("This label already exists on this side");
            }
            existing.setFieldLabel(label);
            existing.setFieldLabelTa(labelTa);
            existing.setUpdatedBy(clientUsername);
            existing.setUpdatedDate(SalesUtil.now());
            int updated = configDao.update(existing, conn);
            if (updated == 0) {
                throw new IllegalArgumentException("Field not found for this group");
            }
            return toMap(existing, false, List.of());
        });
    }

    /**
     * Deletes a manual field from the configuration. Deletion is always allowed:
     * the field disappears from new Daily Cash Books immediately, while already
     * saved dates keep their stored {@code Label=Amount} snapshot until the user
     * recalculates that date and saves it again.
     */
    @Override
    public void delete(Long groupId, Long fieldConfigId) {
        if (fieldConfigId == null) {
            throw new IllegalArgumentException("Field id is required");
        }
        withTransaction(conn -> {
            CashBookFieldConfig existing = configDao.findByIdAndGroupId(fieldConfigId, groupId, conn);
            if (existing == null) {
                throw new IllegalArgumentException("Field not found for this group");
            }
            int deleted = configDao.deleteByIdAndGroupId(fieldConfigId, groupId, conn);
            if (deleted == 0) {
                throw new IllegalArgumentException("Field not found for this group");
            }
            logger.info("delete: removed field {} ({}) from future cash books",
                    existing.getFieldLabel(), existing.getFieldType());
            return null;
        });
    }

    @Override
    public void reorder(Long groupId, String fieldType, List<Long> orderedIds) {
        String type = normalizeType(fieldType);
        if (orderedIds == null || orderedIds.isEmpty()) {
            throw new IllegalArgumentException("Ordered field list is required");
        }
        Set<Long> ownedIds = new HashSet<>(configDao.findIdsByGroupIdAndType(groupId, type));
        if (orderedIds.size() != ownedIds.size() || !ownedIds.containsAll(orderedIds)) {
            throw new IllegalArgumentException("One or more fields were not found for this group");
        }
        Set<Long> seen = new HashSet<>();
        for (Long id : orderedIds) {
            if (id == null || !seen.add(id)) {
                throw new IllegalArgumentException("Ordered field list contains a duplicate or invalid id");
            }
        }
        withTransaction(conn -> {
            int order = 1;
            for (Long id : orderedIds) {
                configDao.updateDisplayOrder(id, groupId, order++, conn);
            }
            return null;
        });
    }

    private Map<String, List<LocalDate>> scanUsedDates(Long groupId, Connection conn) {
        List<Map<String, Object>> rows = conn != null
                ? configDao.findManualValueRowsByGroup(groupId, conn)
                : configDao.findManualValueRowsByGroup(groupId);
        Map<String, List<LocalDate>> used = new HashMap<>();
        for (Map<String, Object> row : rows) {
            LocalDate bookDate = (LocalDate) row.get("bookDate");
            collectSide(used, bookDate, "DEBIT", (String) row.get("manualDebitValues"));
            collectSide(used, bookDate, "CREDIT", (String) row.get("manualCreditValues"));
        }
        return used;
    }

    private void collectSide(Map<String, List<LocalDate>> used, LocalDate bookDate, String type, String values) {
        if (values == null) {
            return;
        }
        for (ManualAmountEntry entry : ManualValuesUtil.parse(values)) {
            if (entry.getAmount() != null && entry.getAmount().signum() > 0) {
                used.computeIfAbsent(usageKey(type, entry.getLabel()), k -> new ArrayList<>()).add(bookDate);
            }
        }
    }

    private Map<String, Object> toMap(CashBookFieldConfig config, boolean inUse, List<LocalDate> dates) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("fieldConfigId", config.getFieldConfigId());
        result.put("label", config.getFieldLabel());
        result.put("labelTa", config.getFieldLabelTa());
        result.put("fieldType", config.getFieldType());
        result.put("displayOrder", config.getDisplayOrder());
        result.put("inUse", inUse);
        List<String> formatted = new ArrayList<>();
        for (int i = 0; i < dates.size() && i < 5; i++) {
            formatted.add(DATE_FORMAT.format(dates.get(i)));
        }
        result.put("recentDates", formatted);
        return result;
    }

    private String usageKey(String type, String label) {
        return type + "|" + label.trim().toLowerCase();
    }

    private String normalizeType(String fieldType) {
        if (fieldType == null) {
            throw new IllegalArgumentException("Field type is required");
        }
        String type = fieldType.trim().toUpperCase();
        if (!"DEBIT".equals(type) && !"CREDIT".equals(type)) {
            throw new IllegalArgumentException("Field type must be DEBIT or CREDIT");
        }
        return type;
    }

    private String normalizeTa(String labelTa) {
        if (labelTa == null) {
            return null;
        }
        String trimmed = labelTa.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > 100) {
            throw new IllegalArgumentException("Tamil label must be at most 100 characters");
        }
        return trimmed;
    }

    private <T> T withTransaction(Function<Connection, T> action) {
        Connection conn = null;
        try {
            conn = dataSource.getConnection();
            conn.setAutoCommit(false);
            T result = action.apply(conn);
            conn.commit();
            return result;
        } catch (RuntimeException e) {
            logger.error("CashBookFieldConfig transaction failed, rolling back", e);
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (Exception rollbackEx) {
                    logger.error("CashBookFieldConfig rollback failed", rollbackEx);
                }
            }
            throw e;
        } catch (Exception e) {
            logger.error("CashBookFieldConfig transaction failed, rolling back", e);
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (Exception rollbackEx) {
                    logger.error("CashBookFieldConfig rollback failed", rollbackEx);
                }
            }
            throw new RuntimeException("Failed to save field configuration", e);
        } finally {
            if (conn != null) {
                try {
                    conn.close();
                } catch (Exception closeEx) {
                    logger.error("CashBookFieldConfig close failed", closeEx);
                }
            }
        }
    }
}
