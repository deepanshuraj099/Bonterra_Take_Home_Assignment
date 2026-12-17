package com.communitybridge.dto;

/** Output of get and reject: the request alone, because no money moved. */
public record RequestOutput(RequestDto request) {
}
