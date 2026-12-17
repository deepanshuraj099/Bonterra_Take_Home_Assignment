package com.communitybridge.persistence;

import com.communitybridge.domain.LedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;

/** Adds ledger rows. The application never updates or deletes them. */
public interface LedgerRepository extends JpaRepository<LedgerEntry, Long> {
}
