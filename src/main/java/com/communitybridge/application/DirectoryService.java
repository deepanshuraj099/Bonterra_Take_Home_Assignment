package com.communitybridge.application;

import com.communitybridge.domain.Fund;
import com.communitybridge.domain.Participant;
import com.communitybridge.dto.FundDto;
import com.communitybridge.dto.FundListOutput;
import com.communitybridge.dto.ParticipantDto;
import com.communitybridge.dto.ParticipantListOutput;
import com.communitybridge.error.AppException;
import com.communitybridge.error.ErrorCode;
import com.communitybridge.persistence.FundRepository;
import com.communitybridge.persistence.ParticipantRepository;
import com.communitybridge.security.CurrentCaller;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Participant and fund lookup. Every role may read; results are limited to the caller's nonprofit. */
@Service
public class DirectoryService {

    static final int LIST_LIMIT = 100;

    private final ParticipantRepository participants;
    private final FundRepository funds;

    public DirectoryService(ParticipantRepository participants, FundRepository funds) {
        this.participants = participants;
        this.funds = funds;
    }

    /** One participant by ID, or all of them when the ID is null. */
    @Transactional(readOnly = true)
    public ParticipantListOutput lookupParticipants(String participantIdOrNull) {
        String org = CurrentCaller.get().organizationId();
        if (participantIdOrNull != null) {
            Participant p = participants.findByIdAndOrganizationId(participantIdOrNull, org)
                    .orElseThrow(() -> notFound("participant"));
            return new ParticipantListOutput(List.of(ParticipantDto.from(p)), false);
        }
        List<Participant> rows = participants.findByOrganizationIdOrderByIdAsc(org, PageRequest.of(0, LIST_LIMIT + 1));
        boolean truncated = rows.size() > LIST_LIMIT;
        List<ParticipantDto> dtos = rows.stream().limit(LIST_LIMIT).map(ParticipantDto::from).toList();
        return new ParticipantListOutput(dtos, truncated);
    }

    /** One fund by ID, or all of them when the ID is null. */
    @Transactional(readOnly = true)
    public FundListOutput lookupFunds(String fundIdOrNull) {
        String org = CurrentCaller.get().organizationId();
        if (fundIdOrNull != null) {
            Fund f = funds.findByIdAndOrganizationId(fundIdOrNull, org).orElseThrow(() -> notFound("fund"));
            return new FundListOutput(List.of(FundDto.from(f)));
        }
        return new FundListOutput(funds.findByOrganizationIdOrderByIdAsc(org).stream().map(FundDto::from).toList());
    }

    /** The same answer for an unknown ID and for another nonprofit's ID, so nobody can probe for records. */
    static AppException notFound(String entity) {
        return AppException.of(ErrorCode.NOT_FOUND, "No " + entity + " with that ID in your nonprofit.", "entity", entity);
    }
}
