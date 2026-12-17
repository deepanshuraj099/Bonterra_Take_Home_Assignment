package com.communitybridge.dto;

import java.util.List;

/** Output of the request list, newest first. {@code truncated} means that more exist. */
public record RequestListOutput(List<RequestDto> requests, boolean truncated) {
}
