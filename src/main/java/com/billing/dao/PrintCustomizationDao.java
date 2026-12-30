package com.billing.dao;

import com.billing.entity.PrintCustomization;

import java.sql.Connection;

public interface PrintCustomizationDao {

    PrintCustomization findByGroupId(Long groupId);

    PrintCustomization findByGroupId(Long groupId, Connection conn);

    /**
     * Upserts the group-wide print customization. If a row already exists for the
     * group it is updated (preserving its id/client/created audit); otherwise a
     * new row is inserted.
     */
    PrintCustomization saveOrUpdate(PrintCustomization config);
}
