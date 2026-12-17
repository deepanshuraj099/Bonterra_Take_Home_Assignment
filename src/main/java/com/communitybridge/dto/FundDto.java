package com.communitybridge.dto;

import com.communitybridge.domain.Fund;
import com.communitybridge.domain.Money;

/** A fund and its four amounts, where allocated = available + committed + paid. */
public record FundDto(
        String fundId,
        String name,
        String currency,
        String allocatedAmount,
        String committedAmount,
        String paidAmount,
        String availableAmount) {

    /** Copies a fund and calculates its available amount. */
    public static FundDto from(Fund f) {
        return new FundDto(
                f.getId(),
                f.getName(),
                "USD",
                Money.format(f.getAllocatedAmount()),
                Money.format(f.getCommittedAmount()),
                Money.format(f.getPaidAmount()),
                Money.format(f.available()));
    }
}
