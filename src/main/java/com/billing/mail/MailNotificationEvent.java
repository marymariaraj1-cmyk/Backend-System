package com.billing.mail;

/**
 * Marker for the lightweight events enqueued by business code. The outbox filter
 * publishes them only after the request finished successfully, so a rolled-back
 * or failed core operation never produces a mail.
 */
public interface MailNotificationEvent {
}
