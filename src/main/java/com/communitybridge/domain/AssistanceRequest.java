package com.communitybridge.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * One request for help. There is no way to edit it: only the status and who acted can change.
 *
 * <p>The mark methods do not check the state. The service calls {@link RequestStatus#requireTransition} first,
 * while it holds the row lock.
 */
@Entity
@Table(name = "assistance_request")
public class AssistanceRequest {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private String organizationId;

    @Column(name = "participant_id", nullable = false)
    private String participantId;

    @Column(name = "fund_id", nullable = false)
    private String fundId;

    @Column(nullable = false)
    private String purpose;

    @Column(nullable = false)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RequestStatus status;

    @Column(name = "idempotency_key", nullable = false)
    private String idempotencyKey;

    @Column(name = "created_by", nullable = false)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "decided_by")
    private String decidedBy;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "paid_by")
    private String paidBy;

    @Column(name = "paid_at")
    private Instant paidAt;

    protected AssistanceRequest() {
    }

    /** A new request always starts PENDING and reserves no money. */
    public AssistanceRequest(UUID id, String organizationId, String participantId, String fundId, String purpose,
            BigDecimal amount, String idempotencyKey, String createdBy, Instant createdAt) {
        this.id = id;
        this.organizationId = organizationId;
        this.participantId = participantId;
        this.fundId = fundId;
        this.purpose = purpose;
        this.amount = amount;
        this.status = RequestStatus.PENDING;
        this.idempotencyKey = idempotencyKey;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    /** Records the approval. The money is reserved separately, in the same transaction. */
    public void markApproved(String staffId, Instant at) {
        this.status = RequestStatus.APPROVED;
        this.decidedBy = staffId;
        this.decidedAt = at;
    }

    /** Records the rejection. This is final and moves no money. */
    public void markRejected(String staffId, Instant at) {
        this.status = RequestStatus.REJECTED;
        this.decidedBy = staffId;
        this.decidedAt = at;
    }

    /** Records the simulated payment. This is final. */
    public void markPaid(String staffId, Instant at) {
        this.status = RequestStatus.PAID;
        this.paidBy = staffId;
        this.paidAt = at;
    }

    public UUID getId() {
        return id;
    }

    public String getOrganizationId() {
        return organizationId;
    }

    public String getParticipantId() {
        return participantId;
    }

    public String getFundId() {
        return fundId;
    }

    public String getPurpose() {
        return purpose;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public RequestStatus getStatus() {
        return status;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getDecidedBy() {
        return decidedBy;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public String getPaidBy() {
        return paidBy;
    }

    public Instant getPaidAt() {
        return paidAt;
    }
}
