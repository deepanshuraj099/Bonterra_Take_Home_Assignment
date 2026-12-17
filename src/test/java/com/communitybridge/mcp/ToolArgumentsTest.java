package com.communitybridge.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.communitybridge.error.AppException;
import com.communitybridge.error.ErrorCode;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Untrusted input is refused at the door, with the name of the bad field. */
class ToolArgumentsTest {

    private static ToolArguments args(Map<String, Object> values) {
        return new ToolArguments(values);
    }

    private static void assertInvalid(Map<String, Object> values, Function<ToolArguments, Object> read, String field) {
        assertThatThrownBy(() -> read.apply(args(values))).as("%s", values)
                .isInstanceOfSatisfying(AppException.class, e -> {
                    assertThat(e.code()).isEqualTo(ErrorCode.INVALID_INPUT);
                    assertThat(e.details()).containsEntry("field", field);
                });
    }

    @Test
    @DisplayName("TC-VAL-05 Amount sent as a JSON number is refused")
    void amountMustBeText() {
        assertInvalid(Map.of("amount", 300), a -> a.requiredMoney("amount"), "amount");
        assertInvalid(Map.of("amount", 300.0), a -> a.requiredMoney("amount"), "amount");
    }

    @Test
    @DisplayName("TC-VAL-07 Each missing required argument is named")
    void requiredArgumentsMustBePresent() {
        assertInvalid(Map.of(), a -> a.requiredId("participantId"), "participantId");
        assertInvalid(Map.of(), a -> a.requiredId("fundId"), "fundId");
        assertInvalid(Map.of(), a -> a.requiredMoney("amount"), "amount");
        assertInvalid(Map.of(), a -> a.requiredText("purpose", 500), "purpose");
        assertInvalid(Map.of(), a -> a.requiredKey("idempotencyKey"), "idempotencyKey");
        assertInvalid(Map.of(), a -> a.requiredUuid("requestId"), "requestId");
    }

    @ParameterizedTest(name = "TC-VAL-08 Unknown argument {0} is refused")
    @ValueSource(strings = {"role", "organizationId", "createdBy"})
    void refusesUnknownArguments(String name) {
        assertInvalid(Map.of("fundId", "F-A-RENT", name, "x"), a -> {
            a.rejectUnknown("fundId");
            return null;
        }, name);
    }

    @Test
    @DisplayName("TC-VAL-09 Purpose is trimmed, not blank, and at most 500 characters")
    void purposeIsBounded() {
        assertThat(args(Map.of("purpose", "  rent  ")).requiredText("purpose", 500)).isEqualTo("rent");
        assertThat(args(Map.of("purpose", "x".repeat(500))).requiredText("purpose", 500)).hasSize(500);
        assertInvalid(Map.of("purpose", "   "), a -> a.requiredText("purpose", 500), "purpose");
        assertInvalid(Map.of("purpose", "x".repeat(501)), a -> a.requiredText("purpose", 500), "purpose");
    }

    @Test
    @DisplayName("TC-VAL-10 Idempotency key is 8 to 64 safe characters")
    void keyIsBounded() {
        assertThat(args(Map.of("k", "abc_DEF-1")).requiredKey("k")).isEqualTo("abc_DEF-1");
        for (String bad : new String[] {"short12", "x".repeat(65), "bad key!!"}) {
            assertInvalid(Map.of("k", bad), a -> a.requiredKey("k"), "k");
        }
    }

    @Test
    @DisplayName("TC-VAL-11 Badly formed IDs are refused")
    void idsAreWellFormed() {
        assertThat(args(Map.of("id", "P-A-001")).optionalId("id")).isEqualTo("P-A-001");
        assertThat(args(Map.of()).optionalId("id")).isNull();
        for (Object bad : new Object[] {"P A", "", "x".repeat(33), 7, "a;DROP TABLE fund"}) {
            assertInvalid(Map.of("id", bad), a -> a.optionalId("id"), "id");
        }
        for (Object bad : new Object[] {"abc", 7, "1-1-1-1-1"}) {
            assertInvalid(Map.of("requestId", bad), a -> a.requiredUuid("requestId"), "requestId");
        }
    }

    @Test
    @DisplayName("TC-VAL-12 Unknown status and a limit outside 1 to 100 are refused")
    void statusAndLimit() {
        assertThat(args(Map.of()).optionalStatus()).isNull();
        assertThat(args(Map.of("status", "PAID")).optionalStatus()).hasToString("PAID");
        assertInvalid(Map.of("status", "DONE"), ToolArguments::optionalStatus, "status");
        assertInvalid(Map.of("status", "paid"), ToolArguments::optionalStatus, "status");
        assertThat(args(Map.of()).optionalLimit()).isEqualTo(50);
        assertThat(args(Map.of("limit", 100)).optionalLimit()).isEqualTo(100);
        for (Object bad : new Object[] {0, 101, 1.5, "5"}) {
            assertInvalid(Map.of("limit", bad), ToolArguments::optionalLimit, "limit");
        }
    }

    @Test
    @DisplayName("TC-VAL-13 Purpose containing a NUL character is refused")
    void purposeHasNoNul() {
        assertInvalid(Map.of("purpose", "rent\u0000"), a -> a.requiredText("purpose", 500), "purpose");
        assertInvalid(Map.of("purpose", "re\u0000nt"), a -> a.requiredText("purpose", 500), "purpose");
    }
}
