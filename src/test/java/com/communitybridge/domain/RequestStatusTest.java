package com.communitybridge.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.communitybridge.error.AppException;
import com.communitybridge.error.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RequestStatusTest {

    @Test
    void onlyPendingCanBeApprovedOrRejected() {
        assertThat(RequestStatus.PENDING.requireTransition(RequestStatus.APPROVED)).isEqualTo(RequestStatus.APPROVED);
        assertThat(RequestStatus.PENDING.requireTransition(RequestStatus.REJECTED)).isEqualTo(RequestStatus.REJECTED);
    }

    @Test
    void onlyApprovedCanBePaid() {
        assertThat(RequestStatus.APPROVED.requireTransition(RequestStatus.PAID)).isEqualTo(RequestStatus.PAID);
    }

    @ParameterizedTest(name = "{0} -> {1} is {2}")
    @CsvSource({
        "PENDING,PAID,INVALID_STATE_TRANSITION",
        "APPROVED,REJECTED,INVALID_STATE_TRANSITION",
        "APPROVED,APPROVED,DUPLICATE_OPERATION",
        "PAID,PAID,DUPLICATE_OPERATION",
        "PAID,APPROVED,DUPLICATE_OPERATION",
        "REJECTED,REJECTED,DUPLICATE_OPERATION",
        "REJECTED,APPROVED,INVALID_STATE_TRANSITION",
        "REJECTED,PAID,INVALID_STATE_TRANSITION",
        "PAID,REJECTED,INVALID_STATE_TRANSITION"
    })
    void everyOtherTransitionIsRefusedWithTheSpecifiedCode(RequestStatus from, RequestStatus to, ErrorCode expected) {
        assertThatThrownBy(() -> from.requireTransition(to))
                .isInstanceOfSatisfying(AppException.class, e -> {
                    assertThat(e.code()).isEqualTo(expected);
                    assertThat(e.details()).containsEntry("currentStatus", from.name());
                });
    }
}
