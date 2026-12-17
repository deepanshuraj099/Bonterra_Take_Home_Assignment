package com.communitybridge.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Append-only record of money moving. Rows are inserted and never updated. */
@Entity
@Table(name = "fund_ledger")
public class LedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private String organizationId;

    @Column(name = "fund_id", nullable = false)
    private String fundId;

    @Column(name = "request_id")
    private UUID requestId;

    @Column(name = "entry_type", nullable = false)
    private String entryType;

    @Column(nullable = false)
    private BigDecimal amount;

    @Column(name = "actor_staff_id")
    private String actorStaffId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected LedgerEntry() {
    }

    private LedgerEntry(String organizationId, String fundId, UUID requestId, String entryType, BigDecimal amount,
            String actorStaffId, Instant createdAt) {
        this.organizationId = organizationId;
        this.fundId = fundId;
        this.requestId = requestId;
        this.entryType = entryType;
        this.amount = amount;
        this.actorStaffId = actorStaffId;
        this.createdAt = createdAt;
    }

    /** Money set aside by an approval. The database allows one per request. */
    public static LedgerEntry reservation(String organizationId, String fundId, UUID requestId, BigDecimal amount,
            String actorStaffId, Instant at) {
        return new LedgerEntry(organizationId, fundId, requestId, "RESERVATION", amount, actorStaffId, at);
    }

    /** Money moved from committed to paid. The database allows one per request. */
    public static LedgerEntry payment(String organizationId, String fundId, UUID requestId, BigDecimal amount,
            String actorStaffId, Instant at) {
        return new LedgerEntry(organizationId, fundId, requestId, "PAYMENT", amount, actorStaffId, at);
    }

    public String getEntryType() {
        return entryType;
    }

    public BigDecimal getAmount() {
        return amount;
    }
}
