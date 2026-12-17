package com.communitybridge.dto;

import com.communitybridge.domain.Participant;

/** The little a client needs to choose a participant. */
public record ParticipantDto(String participantId, String name) {

    /** Copies a participant without its nonprofit ID. */
    public static ParticipantDto from(Participant p) {
        return new ParticipantDto(p.getId(), p.getName());
    }
}
