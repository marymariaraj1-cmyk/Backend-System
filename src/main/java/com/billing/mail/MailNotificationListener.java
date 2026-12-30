package com.billing.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Bridges the after-commit event to the asynchronous mail service. The filter
 * already publishes only after a successful request, and the transactional
 * listener keeps the formal AFTER_COMMIT guarantee for any Spring-managed caller.
 */
@Component
public class MailNotificationListener {

    private static final Logger logger = LoggerFactory.getLogger(MailNotificationListener.class);

    private final MailService mailService;

    public MailNotificationListener(MailService mailService) {
        this.mailService = mailService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onLedgerClosed(LedgerClosedEvent event) {
        try {
            mailService.sendLedgerClosed(event);
        } catch (Throwable t) {
            logger.warn("onLedgerClosed: mail skipped: {}", t.toString());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onLedgerUpdated(LedgerUpdatedEvent event) {
        try {
            mailService.sendLedgerUpdated(event);
        } catch (Throwable t) {
            logger.warn("onLedgerUpdated: mail skipped: {}", t.toString());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onCashBookSaved(CashBookSavedEvent event) {
        try {
            mailService.sendCashBookSaved(event);
        } catch (Throwable t) {
            logger.warn("onCashBookSaved: mail skipped: {}", t.toString());
        }
    }
}
