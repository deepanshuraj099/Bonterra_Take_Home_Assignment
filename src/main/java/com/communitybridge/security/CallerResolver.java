package com.communitybridge.security;

import com.communitybridge.domain.Staff;
import com.communitybridge.error.AppException;
import com.communitybridge.error.ErrorCode;
import com.communitybridge.persistence.StaffRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Turns the launcher identity into a principal. Runs on every tool call, so a missing or unknown identity
 * is reported as UNAUTHENTICATED instead of being remembered from startup.
 */
@Component
public class CallerResolver {

    private final String fixtureIdentity;
    private final StaffRepository staff;

    public CallerResolver(@Value("${app.fixture-identity:}") String fixtureIdentity, StaffRepository staff) {
        this.fixtureIdentity = fixtureIdentity == null ? "" : fixtureIdentity.trim();
        this.staff = staff;
    }

    /**
     * Finds the caller behind the configured identity.
     *
     * @throws AppException UNAUTHENTICATED when the identity is missing, blank or unknown
     */
    public CallerPrincipal resolve() {
        if (fixtureIdentity.isEmpty()) {
            throw AppException.of(ErrorCode.UNAUTHENTICATED, "No identity is configured for this server process.");
        }
        // Identity lookup is the one place where a staff row is read without an organization filter.
        Staff row = staff.findById(fixtureIdentity)
                .orElseThrow(() -> AppException.of(ErrorCode.UNAUTHENTICATED, "The configured identity is unknown."));
        return new CallerPrincipal(row.getId(), row.getOrganizationId(), row.getRole());
    }
}
