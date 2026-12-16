package com.communitybridge.dto;

/** Output of approve and record_payment: the request and its fund after the change. */
public record DecisionOutput(RequestDto request, FundDto fund) {
}
