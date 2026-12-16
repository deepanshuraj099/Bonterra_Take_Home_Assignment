package com.communitybridge.domain;

import com.communitybridge.error.AppException;
import com.communitybridge.error.ErrorCode;
import java.math.BigDecimal;
import java.util.regex.Pattern;

/** USD amounts as BigDecimal. Text in and out; never a binary floating-point value. */
public final class Money {

    private static final Pattern AMOUNT = Pattern.compile("^(0|[1-9][0-9]{0,11})(\\.[0-9]{1,2})?$");

    private Money() {
    }

    /** Returns a cent-exact amount of zero or more, or null when the text is anything else. Never rounds. */
    public static BigDecimal parseOrNull(String text) {
        return text != null && AMOUNT.matcher(text).matches() ? new BigDecimal(text) : null;
    }

    /** As parseOrNull, but zero is refused too. */
    public static BigDecimal parsePositiveOrNull(String text) {
        BigDecimal value = parseOrNull(text);
        return value != null && value.signum() > 0 ? value : null;
    }

    public static BigDecimal parsePositive(String text) {
        BigDecimal value = parsePositiveOrNull(text);
        if (value == null) {
            throw AppException.of(ErrorCode.INVALID_INPUT, "Amount must be a positive USD amount with at most two decimals.");
        }
        return value;
    }

    /** Formats with exactly two decimals, for example "300.00". */
    public static String format(BigDecimal value) {
        return value.setScale(2).toPlainString();
    }
}
