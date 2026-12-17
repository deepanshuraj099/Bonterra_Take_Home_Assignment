package com.communitybridge.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.communitybridge.error.AppException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** All twelve combinations of current state and action. */
class RequestStatusTest {

    @ParameterizedTest(name = "TC-STA-01 {0} request, change to {1}: {2}")
    @CsvSource({
        "PENDING,APPROVED,OK", "APPROVED,APPROVED,DUPLICATE_OPERATION",
        "REJECTED,APPROVED,INVALID_STATE_TRANSITION", "PAID,APPROVED,DUPLICATE_OPERATION",
        "PENDING,REJECTED,OK", "APPROVED,REJECTED,INVALID_STATE_TRANSITION",
        "REJECTED,REJECTED,DUPLICATE_OPERATION", "PAID,REJECTED,INVALID_STATE_TRANSITION",
        "PENDING,PAID,INVALID_STATE_TRANSITION", "APPROVED,PAID,OK",
        "REJECTED,PAID,INVALID_STATE_TRANSITION", "PAID,PAID,DUPLICATE_OPERATION"})
    void followsTheStateTable(RequestStatus from, RequestStatus to, String expected) {
        AppException error = catchThrowableOfType(AppException.class, () -> from.requireTransition(to));
        if (expected.equals("OK")) {
            assertThat(error).isNull();
        } else {
            assertThat(error.code().name()).isEqualTo(expected);
            assertThat(error.details()).containsEntry("currentStatus", from.name());
        }
    }
}
