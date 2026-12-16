package com.communitybridge.dto;

import java.util.List;

public record RequestListOutput(List<RequestDto> requests, boolean truncated) {
}
