package com.communitybridge.dto;

import java.util.List;

public record FundingSummaryOutput(String currency, List<FundDto> funds, Totals totals) {

    public record Totals(String allocatedAmount, String committedAmount, String paidAmount, String availableAmount) {
    }
}
