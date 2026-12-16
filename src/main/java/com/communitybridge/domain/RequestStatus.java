package com.communitybridge.domain;

import com.communitybridge.error.AppException;
import com.communitybridge.error.ErrorCode;

public enum RequestStatus {
    PENDING,
    APPROVED,
    REJECTED,
    PAID;

    /**
     * Checks a requested action. Returns the target status if the change is allowed.
     * Repeats of the same action give DUPLICATE_OPERATION; other illegal changes give INVALID_STATE_TRANSITION.
     */
    public RequestStatus requireTransition(RequestStatus target) {
        boolean allowed = switch (target) {
            case APPROVED -> this == PENDING;
            case REJECTED -> this == PENDING;
            case PAID -> this == APPROVED;
            case PENDING -> false;
        };
        if (allowed) {
            return target;
        }
        boolean repeat = switch (target) {
            case APPROVED -> this == APPROVED || this == PAID;
            case REJECTED -> this == REJECTED;
            case PAID -> this == PAID;
            case PENDING -> false;
        };
        ErrorCode code = repeat ? ErrorCode.DUPLICATE_OPERATION : ErrorCode.INVALID_STATE_TRANSITION;
        throw AppException.of(code, "Request is " + name() + "; this action is not allowed.", "currentStatus", name());
    }
}
