package com.communitybridge.security;

import com.communitybridge.error.AppException;
import com.communitybridge.error.ErrorCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Services read the caller from the security context that ToolExecutor set for this call. */
public final class CurrentCaller {

    private CurrentCaller() {
    }

    /**
     * The caller of the current tool call.
     *
     * @throws AppException UNAUTHENTICATED when no caller is set, so a forgotten check fails closed
     */
    public static CallerPrincipal get() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof CallerPrincipal principal) {
            return principal;
        }
        throw AppException.of(ErrorCode.UNAUTHENTICATED, "No authenticated caller.");
    }
}
