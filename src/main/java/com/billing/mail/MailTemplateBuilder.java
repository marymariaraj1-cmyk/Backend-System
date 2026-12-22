package com.billing.mail;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Builds the bilingual (English first, Tamil below) HTML and plain-text bodies
 * for both notification types. All styling is inline so the result renders in
 * Gmail/Outlook on desktop and mobile.
 */
@Component
public class MailTemplateBuilder {

    private static final int MAX_LINE_ITEMS = 15;
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("dd-MM-yyyy hh:mm a");

    private static final String POSITIVE = "#6B8E23";
    private static final String NEGATIVE = "#58111A";
    private static final String NEUTRAL = "#1f2a1d";
    private static final String MUTED = "#5a6b58";
    private static final String BORDER = "#e2e8df";

    // ------------------------------------------------------------------
    // Subjects
    // ------------------------------------------------------------------

    public String buildLedgerSubject(LedgerData data) {
        String name = safe(data.partyName, safe(data.partyId, "Bloom Buddy"));
        return "Ledger Closed / லெட்ஜர் முடிக்கப்பட்டது - " + name;
    }

    public String buildCashBookSubject(CashBookData data) {
        String en = data.updated ? "Daily Cash Book Updated" : "Daily Cash Book Saved";
        String ta = data.updated ? "தினசரி பணப் புத்தகம் புதுப்பிக்கப்பட்டது"
                : "தினசரி பணப் புத்தகம் சேமிக்கப்பட்டது";
        return en + " / " + ta + " - " + safe(data.shopName, "Bloom Buddy") + " - " + date(data.bookDate);
    }

    // ------------------------------------------------------------------
    // Ledger body
    // ------------------------------------------------------------------

    public String buildLedgerHtml(LedgerData data) {
        String body = ledgerSection(data, false)
                + divider()
                + ledgerSection(data, true);
        return wrap(data.shopName, "Ledger Closed", "லெட்ஜர் முடிக்கப்பட்டது", body);
    }

    private String ledgerSection(LedgerData data, boolean tamil) {
        boolean buyer = LedgerClosedEvent.TYPE_BUYER.equalsIgnoreCase(data.ledgerType);
        StringBuilder sb = new StringBuilder();
        sb.append("<div").append(tamil ? " lang=\"ta\"" : "").append(">");
        sb.append("<div style=\"font-size:18px;font-weight:700;color:").append(NEUTRAL)
                .append(";margin:0 0 4px\">")
                .append(tamil ? "லெட்ஜர் முடிக்கப்பட்டது" : "Ledger Closed").append("</div>");
        sb.append("<div style=\"font-size:13px;color:").append(MUTED).append(";margin:0 0 14px\">")
                .append(esc(tamil ? (buyer ? "வாங்குபவர் லெட்ஜர்" : "விவசாயி லெட்ஜர்")
                        : (buyer ? "Buyer Ledger" : "Farmer Ledger")))
                .append(" · ").append(esc(safe(data.shopName, "Bloom Buddy"))).append("</div>");

        sb.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" ")
                .append("style=\"border-collapse:collapse;font-size:14px;line-height:1.5\">");
        detailRow(sb, tamil ? (buyer ? "வாங்குபவர் பெயர்" : "விவசாயி பெயர்")
                        : (buyer ? "Buyer Name" : "Farmer Name"),
                esc(safe(data.partyName, data.partyId)), NEUTRAL);
        detailRow(sb, tamil ? "லெட்ஜர் காலம்" : "Ledger Period",
                date(data.periodStart) + " – " + date(data.periodEnd), NEUTRAL);
        detailRow(sb, tamil ? "முடிவு தேதி/நேரம்" : "Closed On", dateTime(data.closedAt), NEUTRAL);
        sb.append("</table>");

        sb.append("<div style=\"border-top:1px solid ").append(BORDER).append(";margin:12px 0\"></div>");

        sb.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" ")
                .append("style=\"border-collapse:collapse;font-size:14px;line-height:1.5\">");
        detailRow(sb, tamil ? "தொடக்க இருப்பு" : "Opening Balance",
                money(data.openingBalance), amountColor(data.openingBalance));
        if (buyer) {
            detailRow(sb, tamil ? "மொத்த கொள்முதல் (பற்று)" : "Total Purchase (Debit)",
                    money(data.totalDebit), amountColor(data.totalDebit));
            if (data.discount != null && data.discount.signum() > 0) {
                detailRow(sb, tamil ? "தள்ளுபடி" : "Discount",
                        money(data.discount), amountColor(data.discount));
            }
            detailRow(sb, tamil ? "பெறப்பட்ட பணம் (வரவு)" : "Cash Received (Credit)",
                    money(data.totalCredit), amountColor(data.totalCredit));
        } else {
            detailRow(sb, tamil ? "மொத்த விற்பனை (வரவு)" : "Total Sale (Credit)",
                    money(data.totalCredit), amountColor(data.totalCredit));
            detailRow(sb, tamil ? "முன்பணம் / பணம் செலுத்தியது (பற்று)" : "Advance / Cash Paid (Debit)",
                    money(data.totalDebit), amountColor(data.totalDebit));
        }
        detailRow(sb, tamil ? "இறுதி இருப்பு" : "Final Balance",
                money(data.finalBalance), NEUTRAL);
        sb.append("</table>");

        sb.append("<div style=\"margin-top:12px;padding:10px 12px;background:#f7f9f5;border:1px solid ")
                .append(BORDER).append(";border-radius:8px;font-size:13px;color:").append(MUTED).append("\">")
                .append("<strong style=\"color:").append(NEUTRAL).append("\">")
                .append(tamil ? "முடிவுக்கான காரணம்: " : "Closure reason: ").append("</strong>")
                .append(esc(tamil ? reasonTa(data.reasonCode) : reasonEn(data.reasonCode)))
                .append("</div>");

        appendLineItems(sb, data, tamil);
        sb.append("</div>");
        return sb.toString();
    }

    private void appendLineItems(StringBuilder sb, LedgerData data, boolean tamil) {
        if (data.lineItems == null || data.lineItems.isEmpty()) {
            return;
        }
        sb.append("<div style=\"font-size:13px;font-weight:700;color:").append(NEUTRAL)
                .append(";margin:18px 0 6px\">")
                .append(tamil ? "பொருள் விவரங்கள்" : "Line Items").append("</div>");
        sb.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" ")
                .append("style=\"border-collapse:collapse;font-size:12px\">");
        sb.append("<tr style=\"background:#f0f4ee\">")
                .append(th(tamil ? "பூ வகை" : "Flower Type", "left"))
                .append(th(tamil ? "எடை" : "Weight", "right"))
                .append(th(tamil ? "விலை" : "Rate", "right"))
                .append(th(tamil ? "மொத்தம்" : "Total", "right"))
                .append("</tr>");
        int shown = Math.min(data.lineItems.size(), MAX_LINE_ITEMS);
        for (int i = 0; i < shown; i++) {
            LineItem item = data.lineItems.get(i);
            sb.append("<tr>")
                    .append(td(esc(safe(item.flowerType, "-")), "left"))
                    .append(td(weight(item.weight), "right"))
                    .append(td(money(item.rate), "right"))
                    .append(td(money(item.total), "right"))
                    .append("</tr>");
        }
        int more = Math.max(data.lineItemCount, data.lineItems.size()) - shown;
        if (more > 0) {
            sb.append("<tr><td colspan=\"4\" style=\"padding:8px;border:1px solid ").append(BORDER)
                    .append(";color:").append(MUTED).append(";font-style:italic\">")
                    .append(tamil ? ("மேலும் " + more + " உருப்படிகள்")
                            : ("...and " + more + " more"))
                    .append("</td></tr>");
        }
        sb.append("</table>");
    }

    public String buildLedgerText(LedgerData data) {
        boolean buyer = LedgerClosedEvent.TYPE_BUYER.equalsIgnoreCase(data.ledgerType);
        StringBuilder sb = new StringBuilder();
        appendLedgerText(sb, data, buyer, false);
        sb.append("\n----------------------------------------\n\n");
        appendLedgerText(sb, data, buyer, true);
        sb.append("\nSent by Bloom Buddy / Bloom Buddy மூலம் அனுப்பப்பட்டது\n");
        return sb.toString();
    }

    private void appendLedgerText(StringBuilder sb, LedgerData data, boolean buyer, boolean tamil) {
        sb.append(tamil ? "லெட்ஜர் முடிக்கப்பட்டது" : "Ledger Closed").append('\n');
        sb.append(tamil ? "கடை: " : "Shop: ").append(safe(data.shopName, "Bloom Buddy")).append('\n');
        sb.append(tamil ? (buyer ? "வாங்குபவர் லெட்ஜர்" : "விவசாயி லெட்ஜர்")
                : (buyer ? "Buyer Ledger" : "Farmer Ledger")).append('\n');
        sb.append(tamil ? (buyer ? "வாங்குபவர் பெயர்: " : "விவசாயி பெயர்: ")
                : (buyer ? "Buyer Name: " : "Farmer Name: "))
                .append(safe(data.partyName, data.partyId)).append('\n');
        sb.append(tamil ? "லெட்ஜர் காலம்: " : "Ledger Period: ")
                .append(date(data.periodStart)).append(" - ").append(date(data.periodEnd)).append('\n');
        sb.append(tamil ? "முடிவு தேதி/நேரம்: " : "Closed On: ").append(dateTime(data.closedAt)).append('\n');
        sb.append(tamil ? "தொடக்க இருப்பு: " : "Opening Balance: ").append(money(data.openingBalance)).append('\n');
        if (buyer) {
            sb.append(tamil ? "மொத்த கொள்முதல்: " : "Total Purchase: ").append(money(data.totalDebit)).append('\n');
            if (data.discount != null && data.discount.signum() > 0) {
                sb.append(tamil ? "தள்ளுபடி: " : "Discount: ").append(money(data.discount)).append('\n');
            }
            sb.append(tamil ? "பெறப்பட்ட பணம்: " : "Cash Received: ").append(money(data.totalCredit)).append('\n');
        } else {
            sb.append(tamil ? "மொத்த விற்பனை: " : "Total Sale: ").append(money(data.totalCredit)).append('\n');
            sb.append(tamil ? "முன்பணம் / பணம் செலுத்தியது: " : "Advance / Cash Paid: ")
                    .append(money(data.totalDebit)).append('\n');
        }
        sb.append(tamil ? "இறுதி இருப்பு: " : "Final Balance: ").append(money(data.finalBalance)).append('\n');
        sb.append(tamil ? "முடிவுக்கான காரணம்: " : "Closure reason: ")
                .append(tamil ? reasonTa(data.reasonCode) : reasonEn(data.reasonCode)).append('\n');
        if (data.lineItems != null && !data.lineItems.isEmpty()) {
            sb.append('\n').append(tamil ? "பொருள் விவரங்கள்:" : "Line Items:").append('\n');
            int shown = Math.min(data.lineItems.size(), MAX_LINE_ITEMS);
            for (int i = 0; i < shown; i++) {
                LineItem item = data.lineItems.get(i);
                sb.append("- ").append(safe(item.flowerType, "-"))
                        .append(" | ").append(weight(item.weight))
                        .append(" | ").append(money(item.rate))
                        .append(" | ").append(money(item.total)).append('\n');
            }
            int more = Math.max(data.lineItemCount, data.lineItems.size()) - shown;
            if (more > 0) {
                sb.append(tamil ? ("மேலும் " + more + " உருப்படிகள்\n") : ("...and " + more + " more\n"));
            }
        }
        sb.append('\n');
    }

    // ------------------------------------------------------------------
    // Farmer ledger updated (account check)
    // ------------------------------------------------------------------

    public String buildLedgerUpdatedSubject(LedgerUpdatedData data) {
        String name = safe(data.farmerName, safe(data.farmerId, "Bloom Buddy"));
        return "Ledger Updated / லெட்ஜர் புதுப்பிக்கப்பட்டது - " + name;
    }

    public String buildLedgerUpdatedHtml(LedgerUpdatedData data) {
        String body = ledgerUpdatedSection(data, false)
                + divider()
                + ledgerUpdatedSection(data, true);
        return wrap(data.shopName, "Ledger Updated", "லெட்ஜர் புதுப்பிக்கப்பட்டது", body);
    }

    private String ledgerUpdatedSection(LedgerUpdatedData data, boolean tamil) {
        boolean credit = LedgerUpdatedEvent.DIRECTION_CREDIT.equalsIgnoreCase(data.direction);
        StringBuilder sb = new StringBuilder();
        sb.append("<div").append(tamil ? " lang=\"ta\"" : "").append(">");
        sb.append("<div style=\"font-size:18px;font-weight:700;color:").append(NEUTRAL)
                .append(";margin:0 0 4px\">")
                .append(tamil ? "லெட்ஜர் புதுப்பிக்கப்பட்டது" : "Ledger Updated").append("</div>");
        sb.append("<div style=\"font-size:13px;color:").append(MUTED).append(";margin:0 0 14px\">")
                .append(tamil ? "விவசாயி லெட்ஜர்" : "Farmer Ledger")
                .append(" · ").append(esc(safe(data.shopName, "Bloom Buddy"))).append("</div>");

        sb.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" ")
                .append("style=\"border-collapse:collapse;font-size:14px;line-height:1.5\">");
        detailRow(sb, tamil ? "விவசாயி பெயர்" : "Farmer Name",
                esc(safe(data.farmerName, data.farmerId)), NEUTRAL);
        detailRow(sb, tamil ? "புதுப்பிக்கப்பட்ட தேதி/நேரம்" : "Updated On",
                dateTime(data.updatedAt), NEUTRAL);
        detailRow(sb, tamil ? "பதிவு தேதி" : "Posting Date", date(data.postedDate), NEUTRAL);
        detailRow(sb, tamil ? "பதிவு வகை" : "Entry Type",
                tamil ? (credit ? "வரவு" : "பற்று") : (credit ? "Credit" : "Debit"), NEUTRAL);
        sb.append("</table>");

        sb.append("<div style=\"margin-top:14px;padding:12px 14px;background:#f7f9f5;border:1px solid ")
                .append(BORDER).append(";border-radius:8px\">")
                .append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" ")
                .append("style=\"border-collapse:collapse;font-size:15px\">")
                .append("<tr><td style=\"padding:2px 0;font-weight:700;color:").append(NEUTRAL).append("\">")
                .append(tamil ? "பதிவு செய்யப்பட்ட தொகை" : "Amount Posted").append("</td>")
                .append("<td align=\"right\" style=\"padding:2px 0;font-weight:700;color:")
                .append(amountColor(credit ? data.amount
                        : (data.amount == null ? null : data.amount.negate())))
                .append("\">").append(money(data.amount)).append("</td></tr>")
                .append("</table></div>");

        sb.append("<div style=\"margin-top:12px;font-size:13px;color:").append(MUTED).append("\">")
                .append(tamil
                        ? "குறிப்பு: இந்தத் தொகை விவசாயி கணக்கு சரிபார்ப்பு திரையின் \"லெட்ஜரைப் புதுப்பி\" செயல்பாட்டிலிருந்து பதிவு செய்யப்பட்டது."
                        : "Note: This amount was posted from the \"Update ledger\" action on the Farmer Account Check screen.")
                .append("</div>");

        sb.append("</div>");
        return sb.toString();
    }

    public String buildLedgerUpdatedText(LedgerUpdatedData data) {
        StringBuilder sb = new StringBuilder();
        appendLedgerUpdatedText(sb, data, false);
        sb.append("\n----------------------------------------\n\n");
        appendLedgerUpdatedText(sb, data, true);
        sb.append("\nSent by Bloom Buddy / Bloom Buddy மூலம் அனுப்பப்பட்டது\n");
        return sb.toString();
    }

    private void appendLedgerUpdatedText(StringBuilder sb, LedgerUpdatedData data, boolean tamil) {
        boolean credit = LedgerUpdatedEvent.DIRECTION_CREDIT.equalsIgnoreCase(data.direction);
        sb.append(tamil ? "லெட்ஜர் புதுப்பிக்கப்பட்டது" : "Ledger Updated").append('\n');
        sb.append(tamil ? "கடை: " : "Shop: ").append(safe(data.shopName, "Bloom Buddy")).append('\n');
        sb.append(tamil ? "விவசாயி லெட்ஜர்" : "Farmer Ledger").append('\n');
        sb.append(tamil ? "விவசாயி பெயர்: " : "Farmer Name: ")
                .append(safe(data.farmerName, data.farmerId)).append('\n');
        sb.append(tamil ? "புதுப்பிக்கப்பட்ட தேதி/நேரம்: " : "Updated On: ")
                .append(dateTime(data.updatedAt)).append('\n');
        sb.append(tamil ? "பதிவு தேதி: " : "Posting Date: ").append(date(data.postedDate)).append('\n');
        sb.append(tamil ? "பதிவு வகை: " : "Entry Type: ")
                .append(tamil ? (credit ? "வரவு" : "பற்று") : (credit ? "Credit" : "Debit")).append('\n');
        sb.append(tamil ? "பதிவு செய்யப்பட்ட தொகை: " : "Amount Posted: ")
                .append(money(data.amount)).append('\n');
        sb.append(tamil
                ? "குறிப்பு: இந்தத் தொகை விவசாயி கணக்கு சரிபார்ப்பு திரையின் \"லெட்ஜரைப் புதுப்பி\" செயல்பாட்டிலிருந்து பதிவு செய்யப்பட்டது.\n"
                : "Note: This amount was posted from the \"Update ledger\" action on the Farmer Account Check screen.\n");
        sb.append('\n');
    }

    // ------------------------------------------------------------------
    // Daily Cash Book body
    // ------------------------------------------------------------------

    public String buildCashBookHtml(CashBookData data) {
        String body = cashBookSection(data, false)
                + divider()
                + cashBookSection(data, true);
        String en = data.updated ? "Daily Cash Book Updated" : "Daily Cash Book Saved";
        String ta = data.updated ? "தினசரி பணப் புத்தகம் புதுப்பிக்கப்பட்டது"
                : "தினசரி பணப் புத்தகம் சேமிக்கப்பட்டது";
        return wrap(data.shopName, en, ta, body);
    }

    private String cashBookSection(CashBookData data, boolean tamil) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div").append(tamil ? " lang=\"ta\"" : "").append(">");
        sb.append("<div style=\"font-size:18px;font-weight:700;color:").append(NEUTRAL)
                .append(";margin:0 0 4px\">")
                .append(tamil ? (data.updated ? "தினசரி பணப் புத்தகம் புதுப்பிக்கப்பட்டது"
                                : "தினசரி பணப் புத்தகம் சேமிக்கப்பட்டது")
                        : (data.updated ? "Daily Cash Book Updated" : "Daily Cash Book Saved"))
                .append("</div>");
        sb.append("<div style=\"font-size:13px;color:").append(MUTED).append(";margin:0 0 14px\">")
                .append(esc(safe(data.shopName, "Bloom Buddy"))).append("</div>");

        sb.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" ")
                .append("style=\"border-collapse:collapse;font-size:14px;line-height:1.5\">");
        detailRow(sb, tamil ? "புத்தக தேதி" : "Book Date", date(data.bookDate), NEUTRAL);
        detailRow(sb, tamil ? "சேமித்த நேரம்" : "Saved At", dateTime(data.savedAt), NEUTRAL);
        sb.append("</table>");

        appendItemBlock(sb, tamil ? "பற்று / வெளிச்செலவு" : "Debit / Outgoing",
                data.debitItems, tamil, tamil ? "பதிவுகள் இல்லை" : "No entries");
        appendTotalRow(sb, tamil ? "மொத்த பற்று" : "Total Debit", data.totalDebit);

        appendItemBlock(sb, tamil ? "வரவு / வரவு வருமானம்" : "Credit / Incoming",
                data.creditItems, tamil, tamil ? "பதிவுகள் இல்லை" : "No entries");
        appendTotalRow(sb, tamil ? "மொத்த வரவு" : "Total Incoming", data.totalCredit);

        sb.append("<div style=\"margin-top:14px;padding:12px 14px;background:#f7f9f5;border:1px solid ")
                .append(BORDER).append(";border-radius:8px;display:block\">")
                .append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" ")
                .append("style=\"border-collapse:collapse;font-size:15px\">")
                .append("<tr><td style=\"padding:2px 0;font-weight:700;color:").append(NEUTRAL).append("\">")
                .append(tamil ? "இருப்பு" : "Balance").append("</td>")
                .append("<td align=\"right\" style=\"padding:2px 0;font-weight:700;color:")
                .append(amountColor(data.balance)).append("\">").append(money(data.balance)).append("</td></tr>")
                .append("</table></div>");
        sb.append("</div>");
        return sb.toString();
    }

    private void appendItemBlock(StringBuilder sb, String title, List<Row> rows,
                                 boolean tamil, String emptyLabel) {
        sb.append("<div style=\"font-size:14px;font-weight:700;color:").append(NEUTRAL)
                .append(";margin:18px 0 4px\">").append(esc(title)).append("</div>");
        sb.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" ")
                .append("style=\"border-collapse:collapse;font-size:14px\">");
        if (rows == null || rows.isEmpty()) {
            sb.append("<tr><td style=\"padding:6px 0;color:").append(MUTED).append(";font-style:italic\">")
                    .append(esc(emptyLabel)).append("</td></tr>");
        } else {
            for (Row row : rows) {
                String label = tamil && row.labelTa != null ? row.labelTa : row.label;
                sb.append("<tr><td style=\"padding:6px 0;color:").append(MUTED).append("\">")
                        .append(esc(safe(label, "-"))).append("</td>")
                        .append("<td align=\"right\" style=\"padding:6px 0;font-weight:600;color:")
                        .append(amountColor(row.amount)).append("\">").append(money(row.amount))
                        .append("</td></tr>");
            }
        }
        sb.append("</table>");
    }

    private void appendTotalRow(StringBuilder sb, String label, BigDecimal amount) {
        sb.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" ")
                .append("style=\"border-collapse:collapse;font-size:14px;margin-top:6px\">")
                .append("<tr style=\"border-top:1px solid ").append(BORDER).append("\">")
                .append("<td style=\"padding:8px 0;font-weight:700;color:").append(NEUTRAL).append("\">")
                .append(esc(label)).append("</td>")
                .append("<td align=\"right\" style=\"padding:8px 0;font-weight:700;color:")
                .append(amountColor(amount)).append("\">").append(money(amount)).append("</td></tr>")
                .append("</table>");
    }

    public String buildCashBookText(CashBookData data) {
        StringBuilder sb = new StringBuilder();
        appendCashBookText(sb, data, false);
        sb.append("\n----------------------------------------\n\n");
        appendCashBookText(sb, data, true);
        sb.append("\nSent by Bloom Buddy / Bloom Buddy மூலம் அனுப்பப்பட்டது\n");
        return sb.toString();
    }

    private void appendCashBookText(StringBuilder sb, CashBookData data, boolean tamil) {
        sb.append(tamil ? (data.updated ? "தினசரி பணப் புத்தகம் புதுப்பிக்கப்பட்டது"
                        : "தினசரி பணப் புத்தகம் சேமிக்கப்பட்டது")
                : (data.updated ? "Daily Cash Book Updated" : "Daily Cash Book Saved")).append('\n');
        sb.append(tamil ? "கடை: " : "Shop: ").append(safe(data.shopName, "Bloom Buddy")).append('\n');
        sb.append(tamil ? "புத்தக தேதி: " : "Book Date: ").append(date(data.bookDate)).append('\n');
        sb.append(tamil ? "சேமித்த நேரம்: " : "Saved At: ").append(dateTime(data.savedAt)).append('\n');
        appendItemsText(sb, tamil ? "பற்று / வெளிச்செலவு" : "Debit / Outgoing", data.debitItems, tamil);
        sb.append(tamil ? "மொத்த பற்று: " : "Total Debit: ").append(money(data.totalDebit)).append('\n');
        appendItemsText(sb, tamil ? "வரவு / வரவு வருமானம்" : "Credit / Incoming", data.creditItems, tamil);
        sb.append(tamil ? "மொத்த வரவு: " : "Total Incoming: ").append(money(data.totalCredit)).append('\n');
        sb.append(tamil ? "இருப்பு: " : "Balance: ").append(money(data.balance)).append('\n');
        sb.append('\n');
    }

    private void appendItemsText(StringBuilder sb, String title, List<Row> rows, boolean tamil) {
        sb.append(title).append(":\n");
        if (rows == null || rows.isEmpty()) {
            sb.append(tamil ? "- பதிவுகள் இல்லை\n" : "- No entries\n");
            return;
        }
        for (Row row : rows) {
            String label = tamil && row.labelTa != null ? row.labelTa : row.label;
            sb.append("- ").append(safe(label, "-")).append(": ").append(money(row.amount)).append('\n');
        }
    }

    // ------------------------------------------------------------------
    // Shared HTML helpers
    // ------------------------------------------------------------------

    private String wrap(String shopName, String titleEn, String titleTa, String bodyHtml) {
        return "<!DOCTYPE html><html><head><meta charset=\"UTF-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"></head>"
                + "<body style=\"margin:0;padding:0;background:#eef3ea;font-family:Arial,Helvetica,sans-serif;"
                + "color:" + NEUTRAL + ";\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" "
                + "style=\"background:#eef3ea;padding:16px 8px;\"><tr><td align=\"center\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" "
                + "style=\"max-width:640px;background:#ffffff;border-radius:12px;border:1px solid "
                + BORDER + ";\">"
                + "<tr><td style=\"background:#2f5d3a;padding:22px 24px;border-radius:12px 12px 0 0;"
                + "color:#ffffff;\">"
                + "<div style=\"font-size:21px;font-weight:700;line-height:1.3\">"
                + esc(safe(shopName, "Bloom Buddy")) + "</div>"
                + "<div style=\"font-size:14px;opacity:.9;margin-top:4px\">"
                + esc(titleEn) + " / " + esc(titleTa) + "</div>"
                + "</td></tr>"
                + "<tr><td style=\"padding:20px 24px;\">" + bodyHtml + "</td></tr>"
                + "<tr><td style=\"background:#f4f7f2;padding:14px 24px;text-align:center;font-size:12px;"
                + "color:" + MUTED + ";border-top:1px solid " + BORDER
                + ";border-radius:0 0 12px 12px;\">"
                + "Sent by Bloom Buddy · Bloom Buddy மூலம் அனுப்பப்பட்டது</td></tr>"
                + "</table></td></tr></table></body></html>";
    }

    private void detailRow(StringBuilder sb, String label, String value, String color) {
        sb.append("<tr><td style=\"padding:6px 0;color:").append(MUTED).append(";vertical-align:top\">")
                .append(esc(label)).append("</td>")
                .append("<td align=\"right\" style=\"padding:6px 0;font-weight:600;color:").append(color)
                .append(";vertical-align:top\">").append(value).append("</td></tr>");
    }

    private String th(String label, String align) {
        return "<th align=\"" + align + "\" style=\"padding:8px;border:1px solid " + BORDER
                + ";color:" + NEUTRAL + ";font-weight:700\">" + esc(label) + "</th>";
    }

    private String td(String value, String align) {
        return "<td align=\"" + align + "\" style=\"padding:8px;border:1px solid " + BORDER
                + ";color:" + NEUTRAL + "\">" + value + "</td>";
    }

    private String divider() {
        return "<div style=\"border-top:1px solid " + BORDER + ";margin:22px 0\"></div>";
    }

    private String money(BigDecimal value) {
        BigDecimal amount = value == null ? BigDecimal.ZERO : value;
        DecimalFormat format = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US));
        return "₹" + format.format(amount);
    }

    private String weight(BigDecimal value) {
        if (value == null) {
            return "-";
        }
        DecimalFormat format = new DecimalFormat("#,##0.###", DecimalFormatSymbols.getInstance(Locale.US));
        return format.format(value);
    }

    private String amountColor(BigDecimal value) {
        if (value == null || value.signum() == 0) {
            return NEUTRAL;
        }
        return value.signum() > 0 ? POSITIVE : NEGATIVE;
    }

    private String date(LocalDate value) {
        return value == null ? "-" : DATE_FMT.format(value);
    }

    private String dateTime(LocalDateTime value) {
        return value == null ? "-" : DATETIME_FMT.format(value);
    }

    private String reasonEn(String code) {
        if (LedgerClosedEvent.REASON_BUYER_BALANCE_ZERO.equals(code)) {
            return "Purchase amount equals cash received";
        }
        if (LedgerClosedEvent.REASON_FARMER_BALANCE_ZERO.equals(code)) {
            return "Sale amount equals farmer advance";
        }
        if (LedgerClosedEvent.REASON_ACCOUNT_CHECK.equals(code)) {
            return "Account check settlement (exit debit)";
        }
        return "Ledger balance reached zero";
    }

    private String reasonTa(String code) {
        if (LedgerClosedEvent.REASON_BUYER_BALANCE_ZERO.equals(code)) {
            return "கொள்முதல் தொகை பெறப்பட்ட பணத்திற்கு சமம்";
        }
        if (LedgerClosedEvent.REASON_FARMER_BALANCE_ZERO.equals(code)) {
            return "விற்பனை தொகை விவசாயி முன்பணத்திற்கு சமம்";
        }
        if (LedgerClosedEvent.REASON_ACCOUNT_CHECK.equals(code)) {
            return "கணக்கு சரிபார்ப்பு தீர்வு (வெளியேறும் பற்று)";
        }
        return "லெட்ஜர் இருப்பு பூஜ்ஜியத்தை அடைந்தது";
    }

    private String safe(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    private String esc(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    // ------------------------------------------------------------------
    // View models
    // ------------------------------------------------------------------

    public static class LedgerData {
        public String shopName;
        public String ledgerType;
        public String partyName;
        public String partyId;
        public LocalDate periodStart;
        public LocalDate periodEnd;
        public LocalDateTime closedAt;
        public BigDecimal openingBalance = BigDecimal.ZERO;
        public BigDecimal totalDebit = BigDecimal.ZERO;
        public BigDecimal totalCredit = BigDecimal.ZERO;
        public BigDecimal discount = BigDecimal.ZERO;
        public BigDecimal finalBalance = BigDecimal.ZERO;
        public String reasonCode;
        public List<LineItem> lineItems = new ArrayList<>();
        public int lineItemCount;
    }

    public static class LineItem {
        public String flowerType;
        public BigDecimal weight;
        public BigDecimal rate;
        public BigDecimal total;
    }

    public static class LedgerUpdatedData {
        public String shopName;
        public String farmerName;
        public String farmerId;
        public LocalDate postedDate;
        public LocalDateTime updatedAt;
        public BigDecimal amount = BigDecimal.ZERO;
        public String direction;
    }

    public static class CashBookData {
        public String shopName;
        public LocalDate bookDate;
        public LocalDateTime savedAt;
        public boolean updated;
        public List<Row> debitItems = new ArrayList<>();
        public List<Row> creditItems = new ArrayList<>();
        public BigDecimal totalDebit = BigDecimal.ZERO;
        public BigDecimal totalCredit = BigDecimal.ZERO;
        public BigDecimal balance = BigDecimal.ZERO;
    }

    public static class Row {
        public String label;
        public String labelTa;
        public BigDecimal amount;

        public Row() {
        }

        public Row(String label, String labelTa, BigDecimal amount) {
            this.label = label;
            this.labelTa = labelTa;
            this.amount = amount;
        }
    }
}
