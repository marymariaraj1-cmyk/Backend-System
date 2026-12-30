package com.billing.dto.report;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Validated parameters for a server-side paged report request.
 *
 * <p>Scope values are never read from this object: the DAO always receives the
 * group ID resolved by {@code GroupContext.requireGroupId()}.</p>
 */
public final class ReportQuery {

    public static final int DEFAULT_SIZE = 10;
    public static final int MAX_SIZE = 100;

    private final LocalDate fromDate;
    private final LocalDate toDate;
    private final int page;
    private final int size;
    private final String sortField;
    private final boolean desc;
    private final String nameSearch;
    private final Map<String, String> columnFilters;

    private ReportQuery(LocalDate fromDate, LocalDate toDate, int page, int size,
                        String sortField, boolean desc, String nameSearch,
                        Map<String, String> columnFilters) {
        this.fromDate = fromDate;
        this.toDate = toDate;
        this.page = page;
        this.size = size;
        this.sortField = sortField;
        this.desc = desc;
        this.nameSearch = nameSearch;
        this.columnFilters = columnFilters;
    }

    public static ReportQuery fromRequest(Map<String, Object> request,
                                          Map<String, String> sortWhitelist) {
        if (request == null) {
            throw new IllegalArgumentException("Request body is required");
        }
        LocalDate from = parseDate(request.get("fromDate"), "fromDate");
        LocalDate to = parseDate(request.get("toDate"), "toDate");
        if (from == null || to == null) {
            throw new IllegalArgumentException("From date and To date are required");
        }
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("From date must not be after To date");
        }

        int page = parseInt(request.get("page"), 0);
        if (page < 0) {
            throw new IllegalArgumentException("Invalid page");
        }
        int size = parseInt(request.get("size"), DEFAULT_SIZE);
        if (size < 10 || size > MAX_SIZE) {
            throw new IllegalArgumentException("Invalid page size");
        }

        String sortField = asString(request.get("sortField"));
        if (sortField != null && !sortWhitelist.containsKey(sortField)) {
            throw new IllegalArgumentException("Invalid sort field");
        }
        String sortDir = asString(request.get("sortDir"));
        boolean desc = false;
        if (sortDir != null) {
            String lower = sortDir.toLowerCase(Locale.ROOT);
            if ("desc".equals(lower)) {
                desc = true;
            } else if (!"asc".equals(lower)) {
                throw new IllegalArgumentException("Invalid sort direction");
            }
        }

        String nameSearch = asString(request.get("search"));
        if (nameSearch != null) {
            nameSearch = nameSearch.trim();
            if (nameSearch.isEmpty()) {
                nameSearch = null;
            }
        }

        Map<String, String> filters = new LinkedHashMap<>();
        Object rawFilters = request.get("filters");
        if (rawFilters instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (entry.getKey() == null || entry.getValue() == null) {
                    continue;
                }
                String value = String.valueOf(entry.getValue()).trim();
                if (!value.isEmpty()) {
                    filters.put(String.valueOf(entry.getKey()), value);
                }
            }
        }
        return new ReportQuery(from, to, page, size, sortField, desc, nameSearch,
                Collections.unmodifiableMap(filters));
    }

    private static LocalDate parseDate(Object value, String field) {
        String text = asString(value);
        if (text == null || text.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(text.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid " + field + ". Use yyyy-MM-dd.");
        }
    }

    private static int parseInt(Object value, int defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid integer parameter");
        }
    }

    private static String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    public LocalDate getFromDate() {
        return fromDate;
    }

    public LocalDate getToDate() {
        return toDate;
    }

    public int getPage() {
        return page;
    }

    public int getSize() {
        return size;
    }

    public String getSortField() {
        return sortField;
    }

    public boolean isDesc() {
        return desc;
    }

    public String getNameSearch() {
        return nameSearch;
    }

    public Map<String, String> getColumnFilters() {
        return columnFilters;
    }
}
