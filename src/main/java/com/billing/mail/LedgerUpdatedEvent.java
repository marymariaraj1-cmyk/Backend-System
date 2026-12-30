package com.billing.mail;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Snapshot of an amount posted to a farmer ledger from the Farmer Account Check
 * screen ("Update ledger"). The settlement method receives one signed final
 * amount: positive means credit, negative means debit.
 */
public class LedgerUpdatedEvent implements MailNotificationEvent {

    public static final String DIRECTION_DEBIT = "DEBIT";
    public static final String DIRECTION_CREDIT = "CREDIT";

    private final Long groupId;
    private final Long clientId;
    private final String farmerId;
    private final String farmerName;
    private final LocalDate postedDate;
    private final BigDecimal amount;
    private final String direction;
    private final LocalDateTime occurredAt;

    public LedgerUpdatedEvent(Long groupId, Long clientId, String farmerId, String farmerName,
                              LocalDate postedDate, BigDecimal amount, String direction,
                              LocalDateTime occurredAt) {
        this.groupId = groupId;
        this.clientId = clientId;
        this.farmerId = farmerId;
        this.farmerName = farmerName;
        this.postedDate = postedDate;
        this.amount = amount;
        this.direction = direction;
        this.occurredAt = occurredAt;
    }

    public Long getGroupId() {
        return groupId;
    }

    public Long getClientId() {
        return clientId;
    }

    public String getFarmerId() {
        return farmerId;
    }

    public String getFarmerName() {
        return farmerName;
    }

    public LocalDate getPostedDate() {
        return postedDate;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getDirection() {
        return direction;
    }

    public LocalDateTime getOccurredAt() {
        return occurredAt;
    }
}
