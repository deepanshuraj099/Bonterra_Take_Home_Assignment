package com.communitybridge.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.communitybridge.error.AppException;
import com.communitybridge.error.ErrorCode;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ToolArgumentsTest {

    private static Map<String, Object> args(Object... keyValues) {
        Map<String, Object> map = new HashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put((String) keyValues[i], keyValues[i + 1]);
        }
        return map;
    }

    private static void assertInvalid(Runnable action, String field) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(AppException.class, e -> {
                    assertThat(e.code()).isEqualTo(ErrorCode.INVALID_INPUT);
                    assertThat(e.details()).containsEntry("field", field);
                });
    }

    @Test
    void rejectsUnknownArgumentsSuchAsRoleOrOrganization() {
        ToolArguments a = new ToolArguments(args("participantId", "P-A-001", "role", "PROGRAM_MANAGER"));
        assertInvalid(() -> a.rejectUnknown("participantId"), "role");
    }

    @Test
    void requiredIdMustBePresentAndWellFormed() {
        assertThat(new ToolArguments(args("participantId", "P-A-001")).requiredId("participantId")).isEqualTo("P-A-001");
        assertInvalid(() -> new ToolArguments(args()).requiredId("participantId"), "participantId");
        assertInvalid(() -> new ToolArguments(args("participantId", "P A")).requiredId("participantId"), "participantId");
        assertInvalid(() -> new ToolArguments(args("participantId", 7)).requiredId("participantId"), "participantId");
    }

    @Test
    void uuidMustBeWellFormed() {
        assertThat(new ToolArguments(args("requestId", "11111111-2222-3333-4444-555555555555"))
                .requiredUuid("requestId")).hasToString("11111111-2222-3333-4444-555555555555");
        assertInvalid(() -> new ToolArguments(args("requestId", "abc")).requiredUuid("requestId"), "requestId");
    }

    @Test
    void amountMustBeAStringInMoneyFormat() {
        assertThat(new ToolArguments(args("amount", "300.00")).requiredMoney("amount")).isEqualByComparingTo("300.00");
        assertInvalid(() -> new ToolArguments(args("amount", 300.0)).requiredMoney("amount"), "amount");
        assertInvalid(() -> new ToolArguments(args("amount", "1,000")).requiredMoney("amount"), "amount");
    }

    @Test
    void idempotencyKeyMustBeEightToSixtyFourSafeCharacters() {
        assertThat(new ToolArguments(args("k", "abcdefgh")).requiredKey("k")).isEqualTo("abcdefgh");
        assertInvalid(() -> new ToolArguments(args("k", "short")).requiredKey("k"), "k");
        assertInvalid(() -> new ToolArguments(args("k", "bad key!!")).requiredKey("k"), "k");
    }

    @Test
    void textIsTrimmedAndBounded() {
        assertThat(new ToolArguments(args("purpose", "  rent  ")).requiredText("purpose", 500)).isEqualTo("rent");
        assertInvalid(() -> new ToolArguments(args("purpose", "   ")).requiredText("purpose", 500), "purpose");
        assertInvalid(() -> new ToolArguments(args("purpose", "x".repeat(501))).requiredText("purpose", 500), "purpose");
    }

    @Test
    void limitIsAnIntegerBetweenOneAndOneHundredWithDefault() {
        assertThat(new ToolArguments(args()).optionalLimit()).isEqualTo(50);
        assertThat(new ToolArguments(args("limit", 1)).optionalLimit()).isEqualTo(1);
        assertThat(new ToolArguments(args("limit", 100)).optionalLimit()).isEqualTo(100);
        assertInvalid(() -> new ToolArguments(args("limit", 0)).optionalLimit(), "limit");
        assertInvalid(() -> new ToolArguments(args("limit", 101)).optionalLimit(), "limit");
        assertInvalid(() -> new ToolArguments(args("limit", 1.5)).optionalLimit(), "limit");
        assertInvalid(() -> new ToolArguments(args("limit", "5")).optionalLimit(), "limit");
    }

    @Test
    void statusMustBeAKnownValueWhenGiven() {
        assertThat(new ToolArguments(args()).optionalStatus()).isNull();
        assertThat(new ToolArguments(args("status", "PENDING")).optionalStatus().name()).isEqualTo("PENDING");
        assertInvalid(() -> new ToolArguments(args("status", "DONE")).optionalStatus(), "status");
    }
}
