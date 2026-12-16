package com.communitybridge.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.communitybridge.error.AppException;
import com.communitybridge.error.ErrorCode;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    void parsesCentExactAmount() {
        assertThat(Money.parsePositive("300.00")).isEqualByComparingTo("300.00");
        assertThat(Money.parsePositive("0.01")).isEqualByComparingTo("0.01");
        assertThat(Money.parsePositive("12")).isEqualByComparingTo("12");
    }

    @Test
    void rejectsSubCentZeroNegativeAndNonNumericText() {
        for (String bad : new String[] {"10.005", "0", "0.00", "-5", "1e3", "1,000", "$300", " 300", ".5", "5.", "abc", ""}) {
            assertThatThrownBy(() -> Money.parsePositive(bad))
                    .as(bad)
                    .isInstanceOfSatisfying(AppException.class, e -> assertThat(e.code()).isEqualTo(ErrorCode.INVALID_INPUT));
        }
    }

    @Test
    void formatsWithExactlyTwoDecimals() {
        assertThat(Money.format(new BigDecimal("300"))).isEqualTo("300.00");
        assertThat(Money.format(new BigDecimal("0.5"))).isEqualTo("0.50");
        assertThat(Money.format(new BigDecimal("12500.00"))).isEqualTo("12500.00");
    }
}
