package com.communitybridge.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Amounts are accepted only when they are exact to the cent. Nothing is rounded. */
class MoneyTest {

    @ParameterizedTest(name = "TC-VAL-01 Amount {0} is accepted as {1}")
    @CsvSource({"300,300.00", "300.5,300.50", "300.00,300.00", "0.01,0.01", "999999999999.99,999999999999.99"})
    void acceptsCentExactAmounts(String text, String formatted) {
        BigDecimal amount = Money.parsePositiveOrNull(text);
        assertThat(amount).isEqualByComparingTo(text);
        assertThat(Money.format(amount)).isEqualTo(formatted);
    }

    @ParameterizedTest(name = "TC-VAL-02 Amount {0} is not positive")
    @ValueSource(strings = {"0", "0.00", "-5", "-0.01"})
    void refusesZeroAndNegative(String text) {
        assertThat(Money.parsePositiveOrNull(text)).isNull();
    }

    @ParameterizedTest(name = "TC-VAL-03 Amount {0} has too many decimals and is never rounded")
    @ValueSource(strings = {"10.005", "300.000"})
    void refusesSubCents(String text) {
        assertThat(Money.parsePositiveOrNull(text)).isNull();
    }

    @ParameterizedTest(name = "TC-VAL-04 Malformed amount \"{0}\"")
    @ValueSource(strings = {"1e3", "1,000", "$300", " 300", "300 ", "", ".5", "5.", "007", "abc", "+5"})
    void refusesMalformedText(String text) {
        assertThat(Money.parsePositiveOrNull(text)).isNull();
    }

    @ParameterizedTest(name = "TC-VAL-06 Amount {0} is above the maximum")
    @ValueSource(strings = {"1000000000000", "1000000000000.00"})
    void refusesTooLarge(String text) {
        assertThat(Money.parsePositiveOrNull(text)).isNull();
    }
}
