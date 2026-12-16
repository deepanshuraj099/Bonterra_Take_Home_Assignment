package com.communitybridge.dto;

import com.communitybridge.domain.Fund;
import com.communitybridge.domain.Money;

public record FundDto(
        String fundId,
        String name,
        String currency,
        String allocatedAmount,
        String committedAmount,
        String paidAmount,
        String availableAmount) {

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
