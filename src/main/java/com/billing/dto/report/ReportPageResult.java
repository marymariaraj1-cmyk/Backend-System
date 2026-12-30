package com.billing.dto.report;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * One page of a report plus the count and totals over the full filtered set.
 */
public final class ReportPageResult<T> {

    private final List<T> rows;
    private final long totalElements;
    private final int totalPages;
    private final int page;
    private final int size;
    private final Map<String, Object> totals;

    public ReportPageResult(List<T> rows, long totalElements, int page, int size,
                            Map<String, Object> totals) {
        this.rows = rows == null ? Collections.emptyList() : rows;
        this.totalElements = totalElements;
        this.totalPages = (int) Math.ceil((double) totalElements / size);
        this.page = page;
        this.size = size;
        this.totals = totals == null ? Collections.emptyMap() : totals;
    }

    public List<T> getRows() {
        return rows;
    }

    public long getTotalElements() {
        return totalElements;
    }

    public int getTotalPages() {
        return totalPages;
    }

    public int getPage() {
        return page;
    }

    public int getSize() {
        return size;
    }

    public Map<String, Object> getTotals() {
        return totals;
    }
}
