package com.communitybridge.error;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** The only exception that carries a stable, client-visible error code. Mapped in ToolExecutor. */
public final class AppException extends RuntimeException {

    private final ErrorCode code;
    private final Map<String, Object> details;

    private AppException(ErrorCode code, String message, Map<String, Object> details) {
        super(message);
        this.code = code;
        this.details = Collections.unmodifiableMap(details);
    }

    /** Builds an exception from alternating key/value details, for example ("field", "amount"). */
    public static AppException of(ErrorCode code, String message, Object... keyValues) {
        Map<String, Object> details = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            details.put((String) keyValues[i], keyValues[i + 1]);
        }
        return new AppException(code, message, details);
    }

    public ErrorCode code() {
        return code;
    }

    public Map<String, Object> details() {
        return details;
    }
}
