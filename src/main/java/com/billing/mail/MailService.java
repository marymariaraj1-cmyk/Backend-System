package com.billing.mail;

/** One reusable entry point for all notification mails. */
public interface MailService {

    void sendLedgerClosed(LedgerClosedEvent event);

    void sendLedgerUpdated(LedgerUpdatedEvent event);

    void sendCashBookSaved(CashBookSavedEvent event);
}
