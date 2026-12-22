package com.billing.mail;

import com.billing.dao.BuyerSalesReportDao;
import com.billing.dao.ClientMasterDao;
import com.billing.dao.DailyCashBookDao;
import com.billing.dao.FarmerSalesReportDao;
import com.billing.dto.ManualAmountEntry;
import com.billing.entity.ClientMaster;
import com.billing.util.ManualValuesUtil;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Single reusable mail path. Every public entry point is asynchronous and catches
 * {@link Throwable}, so nothing that happens here can reach the caller or change
 * the response of the core business operation.
 */
@Service
public class MailServiceImpl implements MailService {

    private static final Logger logger = LoggerFactory.getLogger(MailServiceImpl.class);

    private static final int MAX_ATTEMPTS = 3;
    private static final long RETRY_DELAY_MS = 1500L;
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final JavaMailSender mailSender;
    private final ClientMasterDao clientMasterDao;
    private final BuyerSalesReportDao buyerSalesReportDao;
    private final FarmerSalesReportDao farmerSalesReportDao;
    private final DailyCashBookDao dailyCashBookDao;
    private final MailTemplateBuilder templateBuilder;

    private final boolean mailEnabled;
    private final String fromAddress;
    private final String fromName;
    private final List<String> bccRecipients;
    private final boolean passwordPresent;

    public MailServiceImpl(JavaMailSender mailSender,
                           ClientMasterDao clientMasterDao,
                           BuyerSalesReportDao buyerSalesReportDao,
                           FarmerSalesReportDao farmerSalesReportDao,
                           DailyCashBookDao dailyCashBookDao,
                           MailTemplateBuilder templateBuilder,
                           @Value("${bloombuddy.mail.enabled:false}") boolean mailEnabled,
                           @Value("${spring.mail.username:}") String fromAddress,
                           @Value("${spring.mail.password:}") String mailPassword,
                           @Value("${bloombuddy.mail.from-name:Bloom Buddy}") String fromName,
                           @Value("${bloombuddy.mail.bcc:}") String bccAddress) {
        this.mailSender = mailSender;
        this.clientMasterDao = clientMasterDao;
        this.buyerSalesReportDao = buyerSalesReportDao;
        this.farmerSalesReportDao = farmerSalesReportDao;
        this.dailyCashBookDao = dailyCashBookDao;
        this.templateBuilder = templateBuilder;
        this.mailEnabled = mailEnabled;
        this.fromAddress = fromAddress == null ? "" : fromAddress.trim();
        this.fromName = fromName;
        this.passwordPresent = StringUtils.hasText(mailPassword);
        this.bccRecipients = parseBccRecipients(bccAddress);

        // Startup diagnostics only: never log the password. This makes a missing
        // environment variable obvious at boot instead of on the first save.
        if (!mailEnabled) {
            logger.info("Mail notifications disabled (bloombuddy.mail.enabled=false).");
        } else if (!StringUtils.hasText(this.fromAddress)) {
            logger.warn("Mail notifications enabled but spring.mail.username is empty; mails will be skipped.");
        } else if (!this.passwordPresent) {
            logger.warn("Mail notifications enabled but MAIL_PASSWORD is not set; mails will be skipped.");
        } else {
            logger.info("Mail notifications enabled for {} (bcc={})",
                    this.fromAddress, this.bccRecipients.isEmpty() ? "none" : this.bccRecipients);
        }
    }

    // ------------------------------------------------------------------
    // Ledger closure
    // ------------------------------------------------------------------

    @Override
    @Async("mailTaskExecutor")
    public void sendLedgerClosed(LedgerClosedEvent event) {
        try {
            if (event == null || !isMailReady()) {
                return;
            }
            ClientMaster client = loadClient(event.getClientId());
            if (client == null) {
                logger.warn("sendLedgerClosed: client {} not found, skipping", event.getClientId());
                return;
            }
            List<String> recipients = parseRecipients(client.getClientMailId());
            if (recipients.isEmpty()) {
                logger.warn("sendLedgerClosed: no valid Mail ID for client {}, skipping", event.getClientId());
                return;
            }

            MailTemplateBuilder.LedgerData data = buildLedgerData(event, client);
            String subject = templateBuilder.buildLedgerSubject(data);
            String html = templateBuilder.buildLedgerHtml(data);
            String text = templateBuilder.buildLedgerText(data);
            sendWithRetry(recipients, subject, html, text);
        } catch (Throwable t) {
            logger.error("sendLedgerClosed: mail skipped after unexpected error: {}", t.toString());
        }
    }

    private MailTemplateBuilder.LedgerData buildLedgerData(LedgerClosedEvent event, ClientMaster client) {
        MailTemplateBuilder.LedgerData data = new MailTemplateBuilder.LedgerData();
        data.shopName = client.getClientShopName();
        data.ledgerType = event.getLedgerType();
        data.partyName = event.getPartyName();
        data.partyId = event.getPartyId();
        data.periodStart = event.getPeriodStart();
        data.periodEnd = event.getPeriodEnd();
        data.closedAt = event.getOccurredAt();
        data.openingBalance = nvl(event.getOpeningBalance());
        data.totalDebit = nvl(event.getTotalDebit());
        data.totalCredit = nvl(event.getTotalCredit());
        data.discount = nvl(event.getDiscount());
        data.finalBalance = nvl(event.getFinalBalance());
        data.reasonCode = event.getReasonCode();
        data.lineItemCount = Math.max(event.getSalesIdCount(), event.getSalesIds().size());
        data.lineItems = loadLineItems(event);
        return data;
    }

    private List<MailTemplateBuilder.LineItem> loadLineItems(LedgerClosedEvent event) {
        List<MailTemplateBuilder.LineItem> items = new ArrayList<>();
        try {
            if (event.getSalesIds() == null || event.getSalesIds().isEmpty()) {
                return items;
            }
            List<Map<String, Object>> rows;
            if (LedgerClosedEvent.TYPE_BUYER.equalsIgnoreCase(event.getLedgerType())) {
                rows = buyerSalesReportDao.findSalesByIds(event.getGroupId(), event.getSalesIds());
            } else {
                rows = farmerSalesReportDao.findSalesByIds(event.getGroupId(), event.getSalesIds());
            }
            if (rows == null) {
                return items;
            }
            for (Map<String, Object> row : rows) {
                MailTemplateBuilder.LineItem item = new MailTemplateBuilder.LineItem();
                item.flowerType = row.get("flowerType") == null ? null : String.valueOf(row.get("flowerType"));
                item.weight = asDecimal(row.get("totalWeight"));
                item.rate = asDecimal(row.get("perKgRate"));
                item.total = asDecimal(row.get("price"));
                items.add(item);
            }
        } catch (Throwable t) {
            logger.warn("loadLineItems: could not load ledger line items: {}", t.toString());
        }
        return items;
    }

    // ------------------------------------------------------------------
    // Farmer ledger updated (account check)
    // ------------------------------------------------------------------

    @Override
    @Async("mailTaskExecutor")
    public void sendLedgerUpdated(LedgerUpdatedEvent event) {
        try {
            if (event == null || !isMailReady()) {
                return;
            }
            ClientMaster client = loadClient(event.getClientId());
            if (client == null) {
                logger.warn("sendLedgerUpdated: client {} not found, skipping", event.getClientId());
                return;
            }
            List<String> recipients = parseRecipients(client.getClientMailId());
            if (recipients.isEmpty()) {
                logger.warn("sendLedgerUpdated: no valid Mail ID for client {}, skipping", event.getClientId());
                return;
            }

            MailTemplateBuilder.LedgerUpdatedData data = new MailTemplateBuilder.LedgerUpdatedData();
            data.shopName = client.getClientShopName();
            data.farmerName = event.getFarmerName();
            data.farmerId = event.getFarmerId();
            data.postedDate = event.getPostedDate();
            data.updatedAt = event.getOccurredAt();
            data.amount = nvl(event.getAmount());
            data.direction = event.getDirection();

            String subject = templateBuilder.buildLedgerUpdatedSubject(data);
            String html = templateBuilder.buildLedgerUpdatedHtml(data);
            String text = templateBuilder.buildLedgerUpdatedText(data);
            sendWithRetry(recipients, subject, html, text);
        } catch (Throwable t) {
            logger.error("sendLedgerUpdated: mail skipped after unexpected error: {}", t.toString());
        }
    }

    // ------------------------------------------------------------------
    // Daily Cash Book
    // ------------------------------------------------------------------

    @Override
    @Async("mailTaskExecutor")
    public void sendCashBookSaved(CashBookSavedEvent event) {
        try {
            if (event == null || !isMailReady()) {
                return;
            }
            ClientMaster client = loadClient(event.getClientId());
            if (client == null) {
                logger.warn("sendCashBookSaved: client {} not found, skipping", event.getClientId());
                return;
            }
            List<String> recipients = parseRecipients(client.getClientMailId());
            if (recipients.isEmpty()) {
                logger.warn("sendCashBookSaved: no valid Mail ID for client {}, skipping", event.getClientId());
                return;
            }

            MailTemplateBuilder.CashBookData data = buildCashBookData(event, client);
            if (data == null) {
                logger.warn("sendCashBookSaved: cash book not found for group={}, date={}, skipping",
                        event.getGroupId(), event.getBookDate());
                return;
            }
            String subject = templateBuilder.buildCashBookSubject(data);
            String html = templateBuilder.buildCashBookHtml(data);
            String text = templateBuilder.buildCashBookText(data);
            sendWithRetry(recipients, subject, html, text);
        } catch (Throwable t) {
            logger.error("sendCashBookSaved: mail skipped after unexpected error: {}", t.toString());
        }
    }

    private MailTemplateBuilder.CashBookData buildCashBookData(CashBookSavedEvent event, ClientMaster client) {
        Map<String, Object> header = dailyCashBookDao.findHeaderByGroupAndDate(event.getGroupId(), event.getBookDate());
        if (header == null) {
            return null;
        }
        Long headerId = header.get("dailyCashBookId") instanceof Long ? (Long) header.get("dailyCashBookId") : null;
        List<Map<String, Object>> details = headerId == null
                ? List.of() : dailyCashBookDao.findDetailsByHeaderId(headerId);

        MailTemplateBuilder.CashBookData data = new MailTemplateBuilder.CashBookData();
        data.shopName = client.getClientShopName();
        data.bookDate = event.getBookDate();
        data.savedAt = event.getSavedAt();
        data.updated = event.isUpdated();
        data.totalDebit = asDecimal(header.get("totalDebitSide"));
        data.totalCredit = asDecimal(header.get("totalCreditSide"));
        data.balance = asDecimal(header.get("closingBalance"));

        List<ManualAmountEntry> manualDebit =
                ManualValuesUtil.parse((String) header.get("manualDebitValues"));
        List<ManualAmountEntry> manualCredit =
                ManualValuesUtil.parse((String) header.get("manualCreditValues"));

        List<MailTemplateBuilder.Row> debitRows = new ArrayList<>();
        addManualRows(debitRows, manualDebit);
        addAmountRow(debitRows, "Buyer Purchase Balance", "வாங்குபவர் கொள்முதல் இருப்பு",
                header.get("buyerPurchaseTotal"));
        for (Map<String, Object> detail : details) {
            if (!"FARMER_EXCESS_DEBIT_CASH".equals(detail.get("entryType"))) {
                continue;
            }
            Object label = detail.get("entryLabel");
            addAmountRow(debitRows, label == null ? null : String.valueOf(label),
                    label == null ? null : String.valueOf(label), detail.get("amount"));
        }

        List<MailTemplateBuilder.Row> creditRows = new ArrayList<>();
        addManualRows(creditRows, manualCredit);
        addAmountRow(creditRows, "Credit Balance (Cash Received)", "வரவு இருப்பு (பெறப்பட்ட பணம்)",
                header.get("buyerReceivedTotal"));
        addAmountRow(creditRows, "Commission", "கமிஷன்", header.get("commissionTotal"));
        addAmountRow(creditRows, "Installment", "தவணை", header.get("installmentTotal"));

        data.debitItems = debitRows;
        data.creditItems = creditRows;
        return data;
    }

    private void addManualRows(List<MailTemplateBuilder.Row> rows, List<ManualAmountEntry> entries) {
        if (entries == null) {
            return;
        }
        for (ManualAmountEntry entry : entries) {
            if (entry == null) {
                continue;
            }
            addAmountRow(rows, entry.getLabel(), entry.getLabel(), entry.getAmount());
        }
    }

    private void addAmountRow(List<MailTemplateBuilder.Row> rows, String label, String labelTa, Object amount) {
        BigDecimal value = asDecimal(amount);
        if (!StringUtils.hasText(label) || value.signum() <= 0) {
            return;
        }
        rows.add(new MailTemplateBuilder.Row(label.trim(), labelTa == null ? label.trim() : labelTa.trim(), value));
    }

    // ------------------------------------------------------------------
    // Delivery
    // ------------------------------------------------------------------

    private boolean isMailReady() {
        if (!mailEnabled) {
            logger.info("Mail disabled (bloombuddy.mail.enabled=false), skipping notification");
            return false;
        }
        if (!StringUtils.hasText(fromAddress)) {
            logger.warn("Mail skipped: spring.mail.username is empty");
            return false;
        }
        if (!passwordPresent) {
            logger.warn("Mail skipped: spring.mail.password / MAIL_PASSWORD is not set");
            return false;
        }
        return true;
    }

    private ClientMaster loadClient(Long clientId) {
        if (clientId == null) {
            return null;
        }
        try {
            return clientMasterDao.findById(clientId);
        } catch (Throwable t) {
            logger.warn("loadClient: could not load client {}: {}", clientId, t.toString());
            return null;
        }
    }

    private List<String> parseRecipients(String raw) {
        Set<String> recipients = new LinkedHashSet<>();
        if (!StringUtils.hasText(raw)) {
            return List.of();
        }
        for (String part : raw.split("[,;]")) {
            String address = part.trim();
            if (address.isEmpty()) {
                continue;
            }
            if (EMAIL_PATTERN.matcher(address).matches()) {
                recipients.add(address);
            } else {
                logger.warn("Mail recipient skipped (invalid address): {}", address);
            }
        }
        return new ArrayList<>(recipients);
    }

    /**
     * Parses the configured admin BCC address list once at startup. Invalid or
     * blank values simply yield an empty list, so the BCC can never break a send.
     */
    private List<String> parseBccRecipients(String raw) {
        try {
            return parseRecipients(raw);
        } catch (Throwable t) {
            logger.warn("Mail BCC configuration ignored: {}", t.toString());
            return List.of();
        }
    }

    /**
     * BCC addresses for one send, skipping any that are already a direct
     * recipient (Gmail would otherwise deliver two copies to the same address).
     */
    private List<String> effectiveBcc(List<String> recipients) {
        if (bccRecipients.isEmpty()) {
            return List.of();
        }
        Set<String> toLower = new LinkedHashSet<>();
        for (String r : recipients) {
            toLower.add(r.toLowerCase());
        }
        List<String> result = new ArrayList<>();
        for (String bcc : bccRecipients) {
            if (!toLower.contains(bcc.toLowerCase())) {
                result.add(bcc);
            }
        }
        return result;
    }

    private void sendWithRetry(List<String> recipients, String subject, String html, String text) {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                MimeMessage message = mailSender.createMimeMessage();
                MimeMessageHelper helper =
                        new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
                helper.setTo(recipients.toArray(new String[0]));
                List<String> bcc = effectiveBcc(recipients);
                if (!bcc.isEmpty()) {
                    helper.setBcc(bcc.toArray(new String[0]));
                }
                if (StringUtils.hasText(fromName)) {
                    helper.setFrom(new InternetAddress(fromAddress, fromName, StandardCharsets.UTF_8.name()));
                } else {
                    helper.setFrom(fromAddress);
                }
                helper.setSubject(subject);
                helper.setText(text, html);
                mailSender.send(message);
                logger.info("Mail sent: to={}, bcc={}, subject={}", recipients, bcc, subject);
                return;
            } catch (Throwable t) {
                logger.warn("Mail send failed (attempt {}/{}): to={}, subject={}, error={}",
                        attempt, MAX_ATTEMPTS, recipients, subject, t.toString());
                if (attempt < MAX_ATTEMPTS && !sleepBeforeRetry()) {
                    return;
                }
            }
        }
        logger.error("Mail giving up after {} attempts: to={}, subject={}",
                MAX_ATTEMPTS, recipients, subject);
    }

    private boolean sleepBeforeRetry() {
        try {
            Thread.sleep(RETRY_DELAY_MS);
            return true;
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private BigDecimal asDecimal(Object value) {
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        if (value instanceof Number) {
            return BigDecimal.valueOf(((Number) value).doubleValue());
        }
        if (value != null) {
            try {
                return new BigDecimal(value.toString().trim());
            } catch (NumberFormatException ignored) {
                // fall through
            }
        }
        return BigDecimal.ZERO;
    }
}
