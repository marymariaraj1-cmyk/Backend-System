package com.billing.mail;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Raised after a Daily Cash Book save commits. */
public class CashBookSavedEvent implements MailNotificationEvent {

    private final Long groupId;
    private final Long clientId;
    private final LocalDate bookDate;
    private final boolean updated;
    private final LocalDateTime savedAt;

    public CashBookSavedEvent(Long groupId, Long clientId, LocalDate bookDate,
                               boolean updated, LocalDateTime savedAt) {
        this.groupId = groupId;
        this.clientId = clientId;
        this.bookDate = bookDate;
        this.updated = updated;
        this.savedAt = savedAt;
    }

    public Long getGroupId() {
        return groupId;
    }

    public Long getClientId() {
        return clientId;
    }

    public LocalDate getBookDate() {
        return bookDate;
    }

    public boolean isUpdated() {
        return updated;
    }

    public LocalDateTime getSavedAt() {
        return savedAt;
    }
}
