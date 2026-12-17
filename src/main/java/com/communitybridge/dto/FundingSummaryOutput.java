package com.communitybridge.dto;

import java.util.List;

/** Output of the funding summary: each fund, and the nonprofit's totals. */
public record FundingSummaryOutput(String currency, List<FundDto> funds, Totals totals) {

    /** Sums over the funds shown. */
    public record Totals(String allocatedAmount, String committedAmount, String paidAmount, String availableAmount) {
    }
}
