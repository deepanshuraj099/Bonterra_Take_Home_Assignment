package com.communitybridge.dto;

/**
 * Output of create.
 *
 * @param request the new request, or the original one on a retry
 * @param replayed true when this was a retry and nothing new was created
 */
public record CreateRequestOutput(RequestDto request, boolean replayed) {
}
