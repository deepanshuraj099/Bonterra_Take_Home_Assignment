package com.communitybridge.error;

/** Every failure a client can see. The names are part of the tool contract, so do not rename them. */
public enum ErrorCode {
    /** An argument is missing, malformed or unknown. */
    INVALID_INPUT,
    /** No identity, or one that is not in the staff table. */
    UNAUTHENTICATED,
    /** The caller's role may not do this. */
    UNAUTHORIZED,
    /** Not in the caller's nonprofit. Deliberately the same answer whether or not it exists elsewhere. */
    NOT_FOUND,
    /** Less money is available than the request needs. The request stays PENDING. */
    INSUFFICIENT_FUNDS,
    /** The request is in a state that does not allow this action. */
    INVALID_STATE_TRANSITION,
    /** Already done, or an idempotency key reused with different data. Nothing is applied twice. */
    DUPLICATE_OPERATION,
    /** A lock could not be obtained in time. Nothing changed, so a retry is safe. */
    CONCURRENT_MODIFICATION,
    /** Unexpected. Details go only to the log, under the reference ID given to the client. */
    INTERNAL_ERROR
}
