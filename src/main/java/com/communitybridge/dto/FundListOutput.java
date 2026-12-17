package com.communitybridge.dto;

import java.util.List;

/** Output of the fund lookup. */
public record FundListOutput(List<FundDto> funds) {
}
