package com.communitybridge.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/**
 * A fund's balances. Read-only in JPA: committed and paid change only through the guarded native updates
 * in FundRepository, so there are no setters here.
 */
@Entity
@Table(name = "fund")
public class Fund {

    @Id
    private String id;

    @Column(name = "organization_id", nullable = false)
    private String organizationId;

    @Column(nullable = false)
    private String name;

    @Column(name = "allocated_amount", nullable = false)
    private BigDecimal allocatedAmount;

    @Column(name = "committed_amount", nullable = false)
    private BigDecimal committedAmount;

    @Column(name = "paid_amount", nullable = false)
    private BigDecimal paidAmount;

    protected Fund() {
    }

    public String getId() {
        return id;
    }

    public String getOrganizationId() {
        return organizationId;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getAllocatedAmount() {
        return allocatedAmount;
    }

    public BigDecimal getCommittedAmount() {
        return committedAmount;
    }

    public BigDecimal getPaidAmount() {
        return paidAmount;
    }

    /** Derived, never stored: allocated - committed - paid. */
    public BigDecimal available() {
        return allocatedAmount.subtract(committedAmount).subtract(paidAmount);
    }
}
