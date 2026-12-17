package com.communitybridge.security;

/** The three staff roles. All can read; each has its own action. */
public enum Role {
    /** Submits requests. */
    CASE_WORKER,
    /** Approves or rejects requests. */
    PROGRAM_MANAGER,
    /** Records payments. */
    FINANCE_STAFF
}
