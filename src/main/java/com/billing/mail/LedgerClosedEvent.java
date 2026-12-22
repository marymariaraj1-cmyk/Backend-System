package com.billing.mail;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Snapshot of a ledger that just moved from OPEN to CLOSED. The snapshot is built
 * inside the core transaction (while the ledger rows still carry their active
 * flags) so the async listener never has to guess which period was closed.
 */
public class LedgerClosedEvent implements MailNotificationEvent {

    public static final String TYPE_BUYER = "BUYER";
    public static final String TYPE_FARMER = "FARMER";

    public static final String REASON_BUYER_BALANCE_ZERO = "BUYER_BALANCE_ZERO";
    public static final String REASON_FARMER_BALANCE_ZERO = "FARMER_BALANCE_ZERO";
    public static final String REASON_BALANCE_ZERO = "BALANCE_ZERO";
    public static final String REASON_ACCOUNT_CHECK = "ACCOUNT_CHECK";

    private final Long groupId;
    private final Long clientId;
    private final String ledgerType;
    private final String partyId;
    private final String partyName;
    private final LocalDate periodStart;
    private final LocalDate periodEnd;
    private final LocalDate closureDate;
    private final LocalDateTime occurredAt;
    private final BigDecimal openingBalance;
    private final BigDecimal totalDebit;
    private final BigDecimal totalCredit;
    private final BigDecimal discount;
    private final BigDecimal finalBalance;
    private final String reasonCode;
    private final List<Long> salesIds;
    private final int salesIdCount;

    private LedgerClosedEvent(Builder builder) {
        this.groupId = builder.groupId;
        this.clientId = builder.clientId;
        this.ledgerType = builder.ledgerType;
        this.partyId = builder.partyId;
        this.partyName = builder.partyName;
        this.periodStart = builder.periodStart;
        this.periodEnd = builder.periodEnd;
        this.closureDate = builder.closureDate;
        this.occurredAt = builder.occurredAt;
        this.openingBalance = builder.openingBalance;
        this.totalDebit = builder.totalDebit;
        this.totalCredit = builder.totalCredit;
        this.discount = builder.discount;
        this.finalBalance = builder.finalBalance;
        this.reasonCode = builder.reasonCode;
        this.salesIds = Collections.unmodifiableList(new ArrayList<>(builder.salesIds));
        this.salesIdCount = builder.salesIdCount;
    }

    public Long getGroupId() {
        return groupId;
    }

    public Long getClientId() {
        return clientId;
    }

    public String getLedgerType() {
        return ledgerType;
    }

    public String getPartyId() {
        return partyId;
    }

    public String getPartyName() {
        return partyName;
    }

    public LocalDate getPeriodStart() {
        return periodStart;
    }

    public LocalDate getPeriodEnd() {
        return periodEnd;
    }

    public LocalDate getClosureDate() {
        return closureDate;
    }

    public LocalDateTime getOccurredAt() {
        return occurredAt;
    }

    public BigDecimal getOpeningBalance() {
        return openingBalance;
    }

    public BigDecimal getTotalDebit() {
        return totalDebit;
    }

    public BigDecimal getTotalCredit() {
        return totalCredit;
    }

    public BigDecimal getDiscount() {
        return discount;
    }

    public BigDecimal getFinalBalance() {
        return finalBalance;
    }

    public String getReasonCode() {
        return reasonCode;
    }

    public List<Long> getSalesIds() {
        return salesIds;
    }

    public int getSalesIdCount() {
        return salesIdCount;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private Long groupId;
        private Long clientId;
        private String ledgerType;
        private String partyId;
        private String partyName;
        private LocalDate periodStart;
        private LocalDate periodEnd;
        private LocalDate closureDate;
        private LocalDateTime occurredAt;
        private BigDecimal openingBalance = BigDecimal.ZERO;
        private BigDecimal totalDebit = BigDecimal.ZERO;
        private BigDecimal totalCredit = BigDecimal.ZERO;
        private BigDecimal discount = BigDecimal.ZERO;
        private BigDecimal finalBalance = BigDecimal.ZERO;
        private String reasonCode = REASON_BALANCE_ZERO;
        private List<Long> salesIds = new ArrayList<>();
        private int salesIdCount;

        public Builder groupId(Long groupId) {
            this.groupId = groupId;
            return this;
        }

        public Builder clientId(Long clientId) {
            this.clientId = clientId;
            return this;
        }

        public Builder ledgerType(String ledgerType) {
            this.ledgerType = ledgerType;
            return this;
        }

        public Builder partyId(String partyId) {
            this.partyId = partyId;
            return this;
        }

        public Builder partyName(String partyName) {
            this.partyName = partyName;
            return this;
        }

        public Builder periodStart(LocalDate periodStart) {
            this.periodStart = periodStart;
            return this;
        }

        public Builder periodEnd(LocalDate periodEnd) {
            this.periodEnd = periodEnd;
            return this;
        }

        public Builder closureDate(LocalDate closureDate) {
            this.closureDate = closureDate;
            return this;
        }

        public Builder occurredAt(LocalDateTime occurredAt) {
            this.occurredAt = occurredAt;
            return this;
        }

        public Builder openingBalance(BigDecimal openingBalance) {
            this.openingBalance = openingBalance;
            return this;
        }

        public Builder totalDebit(BigDecimal totalDebit) {
            this.totalDebit = totalDebit;
            return this;
        }

        public Builder totalCredit(BigDecimal totalCredit) {
            this.totalCredit = totalCredit;
            return this;
        }

        public Builder discount(BigDecimal discount) {
            this.discount = discount;
            return this;
        }

        public Builder finalBalance(BigDecimal finalBalance) {
            this.finalBalance = finalBalance;
            return this;
        }

        public Builder reasonCode(String reasonCode) {
            this.reasonCode = reasonCode;
            return this;
        }

        public Builder salesIds(List<Long> salesIds) {
            this.salesIds = salesIds != null ? salesIds : new ArrayList<>();
            return this;
        }

        public Builder salesIdCount(int salesIdCount) {
            this.salesIdCount = salesIdCount;
            return this;
        }

        public LedgerClosedEvent build() {
            return new LedgerClosedEvent(this);
        }
    }
}
