package com.billing.mail;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Drains the {@link MailOutbox} after the request finished with a non-error
 * status. At that point the core service has already committed its manual JDBC
 * transaction, so a rollback or an exception silently discards the events.
 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE - 10)
public class MailOutboxFilter extends OncePerRequestFilter {

    private static final Logger logger = LoggerFactory.getLogger(MailOutboxFilter.class);

    private final MailOutbox outbox;
    private final ApplicationEventPublisher eventPublisher;

    public MailOutboxFilter(MailOutbox outbox, ApplicationEventPublisher eventPublisher) {
        this.outbox = outbox;
        this.eventPublisher = eventPublisher;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        outbox.begin();
        try {
            filterChain.doFilter(request, response);
            if (response.getStatus() < 400) {
                publishStagedEvents();
            } else {
                outbox.clear();
            }
        } finally {
            // Always leave the thread clean, even when the chain threw.
            outbox.clear();
        }
    }

    private void publishStagedEvents() {
        List<MailNotificationEvent> events = outbox.drain();
        for (MailNotificationEvent event : events) {
            try {
                eventPublisher.publishEvent(event);
            } catch (Throwable t) {
                logger.warn("MailOutboxFilter: could not publish mail event {}: {}",
                        event.getClass().getSimpleName(), t.toString());
            }
        }
    }
}
