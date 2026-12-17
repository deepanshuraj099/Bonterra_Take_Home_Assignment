package com.communitybridge.mcp;

import com.communitybridge.domain.Money;
import com.communitybridge.domain.RequestStatus;
import com.communitybridge.error.AppException;
import com.communitybridge.error.ErrorCode;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/** Validates raw MCP arguments. Unknown or malformed input is INVALID_INPUT before any business check. */
public final class ToolArguments {

    static final int DEFAULT_LIMIT = 50;
    static final int MAX_LIMIT = 100;

    private static final Pattern ID = Pattern.compile("^[A-Za-z0-9_-]{1,32}$");
    private static final Pattern UUID_TEXT =
            Pattern.compile("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");
    private static final Pattern KEY = Pattern.compile("^[A-Za-z0-9_-]{8,64}$");

    private final Map<String, Object> values;

    public ToolArguments(Map<String, Object> values) {
        this.values = values == null ? Map.of() : values;
    }

    /** Refuses arguments the tool does not declare, such as {@code role}, instead of ignoring them. */
    public void rejectUnknown(String... allowed) {
        Set<String> known = Set.of(allowed);
        for (String key : values.keySet()) {
            if (!known.contains(key)) {
                throw invalid(key, "Unknown argument.");
            }
        }
    }

    public String requiredId(String key) {
        return idOrNull(key, true);
    }

    public String optionalId(String key) {
        return idOrNull(key, false);
    }

    public UUID requiredUuid(String key) {
        String text = requiredString(key);
        if (!UUID_TEXT.matcher(text).matches()) {
            throw invalid(key, "Must be a UUID.");
        }
        return UUID.fromString(text);
    }

    /** A positive amount. It must be text, because a JSON number may already have lost precision. */
    public BigDecimal requiredMoney(String key) {
        Object raw = values.get(key);
        if (!(raw instanceof String text)) {
            throw invalid(key, "Must be a string such as \"300.00\".");
        }
        BigDecimal amount = Money.parsePositiveOrNull(text);
        if (amount == null) {
            throw invalid(key, "Must be a positive USD amount with at most two decimals.");
        }
        return amount;
    }

    /** An idempotency key of 8 to 64 safe characters. */
    public String requiredKey(String key) {
        String text = requiredString(key);
        if (!KEY.matcher(text).matches()) {
            throw invalid(key, "Must be 8 to 64 letters, digits, underscore or hyphen.");
        }
        return text;
    }

    /** Trimmed text. Stored as data only; it is never interpreted. */
    public String requiredText(String key, int maxLength) {
        String raw = requiredString(key);
        if (raw.indexOf('\0') >= 0) {
            // PostgreSQL text cannot hold it, so refuse it here instead of failing at the insert.
            throw invalid(key, "Must not contain a NUL character.");
        }
        String text = raw.trim();
        if (text.isEmpty()) {
            throw invalid(key, "Must not be blank.");
        }
        if (text.length() > maxLength) {
            throw invalid(key, "Must be at most " + maxLength + " characters.");
        }
        return text;
    }

    /** A list limit from 1 to 100; 50 when absent. */
    public int optionalLimit() {
        Object raw = values.get("limit");
        if (raw == null) {
            return DEFAULT_LIMIT;
        }
        if (!(raw instanceof Integer) && !(raw instanceof Long)) {
            throw invalid("limit", "Must be a whole number from 1 to 100.");
        }
        long limit = ((Number) raw).longValue();
        if (limit < 1 || limit > MAX_LIMIT) {
            throw invalid("limit", "Must be a whole number from 1 to 100.");
        }
        return (int) limit;
    }

    public RequestStatus optionalStatus() {
        Object raw = values.get("status");
        if (raw == null) {
            return null;
        }
        if (raw instanceof String text) {
            for (RequestStatus status : RequestStatus.values()) {
                if (status.name().equals(text)) {
                    return status;
                }
            }
        }
        throw invalid("status", "Must be one of PENDING, APPROVED, REJECTED, PAID.");
    }

    private String idOrNull(String key, boolean required) {
        if (!values.containsKey(key) || values.get(key) == null) {
            if (required) {
                throw invalid(key, "Required.");
            }
            return null;
        }
        if (!(values.get(key) instanceof String text) || !ID.matcher(text).matches()) {
            throw invalid(key, "Must be 1 to 32 letters, digits, underscore or hyphen.");
        }
        return text;
    }

    private String requiredString(String key) {
        Object raw = values.get(key);
        if (raw == null) {
            throw invalid(key, "Required.");
        }
        if (!(raw instanceof String text)) {
            throw invalid(key, "Must be a string.");
        }
        return text;
    }

    private static AppException invalid(String field, String reason) {
        return AppException.of(ErrorCode.INVALID_INPUT, "Invalid argument: " + field + ". " + reason, "field", field);
    }
}
