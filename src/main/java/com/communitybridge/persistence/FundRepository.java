package com.communitybridge.persistence;

import com.communitybridge.domain.Fund;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Funds, and the two guarded updates that change their balances.
 *
 * <p>Both updates are relative ({@code committed + amount}) and conditional. Writing back a balance that Java
 * calculated from an earlier read could silently undo another transaction.
 */
public interface FundRepository extends JpaRepository<Fund, String> {

    Optional<Fund> findByIdAndOrganizationId(String id, String organizationId);

    List<Fund> findByOrganizationIdOrderByIdAsc(String organizationId);

    /**
     * Reserves money for an approval. Succeeds only if the latest committed row still has enough available.
     * Returns 0 when it does not; the caller then reports INSUFFICIENT_FUNDS.
     */
    @Modifying(flushAutomatically = true)
    @Query(value = """
            UPDATE fund SET committed_amount = committed_amount + :amount
             WHERE id = :fundId AND organization_id = :orgId
               AND allocated_amount - committed_amount - paid_amount >= :amount
            """, nativeQuery = true)
    int reserve(@Param("fundId") String fundId, @Param("orgId") String orgId, @Param("amount") BigDecimal amount);

    /** Moves an approved reservation to paid. Returns 0 only if the reservation was missing (an internal error). */
    @Modifying(flushAutomatically = true)
    @Query(value = """
            UPDATE fund SET committed_amount = committed_amount - :amount, paid_amount = paid_amount + :amount
             WHERE id = :fundId AND organization_id = :orgId AND committed_amount >= :amount
            """, nativeQuery = true)
    int settle(@Param("fundId") String fundId, @Param("orgId") String orgId, @Param("amount") BigDecimal amount);
}
