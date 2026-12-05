package com.billing.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * A data-sharing group (BLOOMBUDDY_GROUP_MASTER).
 *
 * <p>Clients mapped to the same GROUP_ID share every group-scoped row. The
 * table has no CREATED_BY column: the audit trail is limited to the two dates,
 * both managed by the database.</p>
 */
@Entity
@Table(name = "BLOOMBUDDY_GROUP_MASTER")
public class GroupMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "GROUP_ID", nullable = false, updatable = false)
    private Long groupId;

    @Column(name = "GROUP_NAME", nullable = false, length = 100)
    private String groupName;

    @Column(name = "CREATED_DATE", insertable = false, updatable = false)
    private LocalDateTime createdDate;

    @Column(name = "UPDATED_DATE", insertable = false, updatable = false)
    private LocalDateTime updatedDate;

    public GroupMaster() {
    }

    public Long getGroupId() {
        return groupId;
    }

    public void setGroupId(Long groupId) {
        this.groupId = groupId;
    }

    public String getGroupName() {
        return groupName;
    }

    public void setGroupName(String groupName) {
        this.groupName = groupName;
    }

    public LocalDateTime getCreatedDate() {
        return createdDate;
    }

    public void setCreatedDate(LocalDateTime createdDate) {
        this.createdDate = createdDate;
    }

    public LocalDateTime getUpdatedDate() {
        return updatedDate;
    }

    public void setUpdatedDate(LocalDateTime updatedDate) {
        this.updatedDate = updatedDate;
    }
}
