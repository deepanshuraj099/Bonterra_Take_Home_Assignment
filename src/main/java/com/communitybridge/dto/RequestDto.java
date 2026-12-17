package com.communitybridge.dto;

import com.communitybridge.domain.AssistanceRequest;
import com.communitybridge.domain.Money;
import com.fasterxml.jackson.annotation.JsonInclude;

/** Response shape of one assistance request. Never the JPA entity itself. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RequestDto(
        String requestId,
        String participantId,
        String fundId,
        String purpose,
        String amount,
        String currency,
        String status,
        String createdBy,
        String createdAt,
        String decidedBy,
        String decidedAt,
        String paidBy,
        String paidAt) {

    /** Copies a request. Steps that have not happened yet stay null and are left out of the JSON. */
    public static RequestDto from(AssistanceRequest r) {
        return new RequestDto(
                r.getId().toString(),
                r.getParticipantId(),
                r.getFundId(),
                r.getPurpose(),
                Money.format(r.getAmount()),
                "USD",
                r.getStatus().name(),
                r.getCreatedBy(),
                r.getCreatedAt().toString(),
                r.getDecidedBy(),
                r.getDecidedAt() == null ? null : r.getDecidedAt().toString(),
                r.getPaidBy(),
                r.getPaidAt() == null ? null : r.getPaidAt().toString());
    }
}
