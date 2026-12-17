package com.communitybridge.persistence;

import com.communitybridge.domain.Participant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Participants of one nonprofit at a time. */
public interface ParticipantRepository extends JpaRepository<Participant, String> {

    Optional<Participant> findByIdAndOrganizationId(String id, String organizationId);

    List<Participant> findByOrganizationIdOrderByIdAsc(String organizationId, Pageable page);
}
