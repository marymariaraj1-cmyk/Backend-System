package com.billing.mail;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Request-scoped (thread-local) staging area for mail events.
 *
 * <p>Business code runs inside manual JDBC transactions and commits before the
 * request returns. Publishing an application event immediately would either run
 * before the commit or bypass the transaction boundary, so hooks only enqueue a
 * lightweight event here. {@link MailOutboxFilter} drains the outbox after the
 * request completed successfully and only then publishes the events.</p>
 */
@Component
public class MailOutbox {

    private final ThreadLocal<Batch> current = new ThreadLocal<>();

    /** Starts a fresh batch for the request thread. */
    public void begin() {
        current.set(new Batch());
    }

    /** Enqueues a ledger-closure event, de-duplicated per closure in this request. */
    public void publishLedgerClosed(LedgerClosedEvent event) {
        if (event == null) {
            return;
        }
        Batch batch = batch();
        batch.ledger.putIfAbsent(key(event), event);
    }

    /** Enqueues a farmer-ledger update event, de-duplicated per posting in this request. */
    public void publishLedgerUpdated(LedgerUpdatedEvent event) {
        if (event == null) {
            return;
        }
        Batch batch = batch();
        batch.ledgerUpdated.putIfAbsent(key(event), event);
    }

    /** Enqueues a cash-book event. Every successful save is a separate event. */
    public void publishCashBookSaved(CashBookSavedEvent event) {
        if (event == null) {
            return;
        }
        batch().cashBook.add(event);
    }

    /** Returns and clears everything that was staged for this request thread. */
    public List<MailNotificationEvent> drain() {
        Batch batch = current.get();
        current.remove();
        if (batch == null) {
            return List.of();
        }
        List<MailNotificationEvent> events = new ArrayList<>(
                batch.ledger.size() + batch.ledgerUpdated.size() + batch.cashBook.size());
        events.addAll(batch.ledger.values());
        events.addAll(batch.ledgerUpdated.values());
        events.addAll(batch.cashBook);
        return events;
    }

    /** Discards anything staged for this request thread. */
    public void clear() {
        current.remove();
    }

    private Batch batch() {
        Batch batch = current.get();
        if (batch == null) {
            batch = new Batch();
            current.set(batch);
        }
        return batch;
    }

    private String key(LedgerClosedEvent event) {
        return event.getLedgerType() + "|" + event.getPartyId() + "|" + event.getClosureDate();
    }

    private String key(LedgerUpdatedEvent event) {
        return event.getFarmerId() + "|" + event.getPostedDate() + "|" + event.getDirection()
                + "|" + (event.getAmount() == null ? "" : event.getAmount().toPlainString());
    }

    private static class Batch {
        private final Map<String, LedgerClosedEvent> ledger = new LinkedHashMap<>();
        private final Map<String, LedgerUpdatedEvent> ledgerUpdated = new LinkedHashMap<>();
        private final List<CashBookSavedEvent> cashBook = new ArrayList<>();
    }
}
