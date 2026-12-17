package com.communitybridge.persistence;

import com.communitybridge.domain.AssistanceRequest;
import com.communitybridge.domain.RequestStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Requests of one nonprofit at a time. */
public interface AssistanceRequestRepository extends JpaRepository<AssistanceRequest, UUID> {

    Optional<AssistanceRequest> findByIdAndOrganizationId(UUID id, String organizationId);

    /** The first load of this row in a transaction, locked until commit. Used before every decision. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from AssistanceRequest r where r.id = :id and r.organizationId = :orgId")
    Optional<AssistanceRequest> findForUpdate(@Param("id") UUID id, @Param("orgId") String organizationId);

    Optional<AssistanceRequest> findByOrganizationIdAndCreatedByAndIdempotencyKey(String organizationId,
            String createdBy, String idempotencyKey);

    List<AssistanceRequest> findByOrganizationIdOrderByCreatedAtDescIdDesc(String organizationId, Pageable page);

    List<AssistanceRequest> findByOrganizationIdAndStatusOrderByCreatedAtDescIdDesc(String organizationId,
            RequestStatus status, Pageable page);
}
