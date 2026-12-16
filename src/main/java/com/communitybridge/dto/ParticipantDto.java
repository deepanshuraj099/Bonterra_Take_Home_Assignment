package com.communitybridge.dto;

import com.communitybridge.domain.Participant;

public record ParticipantDto(String participantId, String name) {

    public static ParticipantDto from(Participant p) {
        return new ParticipantDto(p.getId(), p.getName());
    }
}
