package com.communitybridge.dto;

import java.util.List;

public record ParticipantListOutput(List<ParticipantDto> participants, boolean truncated) {
}
