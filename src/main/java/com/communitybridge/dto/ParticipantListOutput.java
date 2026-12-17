package com.communitybridge.dto;

import java.util.List;

/** Output of the participant lookup. {@code truncated} means that more exist. */
public record ParticipantListOutput(List<ParticipantDto> participants, boolean truncated) {
}
