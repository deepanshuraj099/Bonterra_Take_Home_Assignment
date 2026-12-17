package com.communitybridge.seed;

import java.sql.Timestamp;
import java.time.Instant;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Replaces all data in one transaction: either the whole workbook is loaded or nothing changes. */
@Component
@Profile("setup")
public class SeedImporter {

    private final JdbcTemplate jdbc;

    public SeedImporter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Deletes everything, requests and ledger included, and loads the workbook data. */
    @Transactional
    public void replaceAll(SeedData data) {
        jdbc.execute("TRUNCATE fund_ledger, assistance_request, fund, participant, staff, organization RESTART IDENTITY");
        data.organizations().forEach(o ->
                jdbc.update("INSERT INTO organization (id, name) VALUES (?, ?)", o.id(), o.name()));
        data.staff().forEach(s ->
                jdbc.update("INSERT INTO staff (id, organization_id, name, role) VALUES (?, ?, ?, ?)",
                        s.id(), s.organizationId(), s.name(), s.role()));
        data.participants().forEach(p ->
                jdbc.update("INSERT INTO participant (id, organization_id, name) VALUES (?, ?, ?)",
                        p.id(), p.organizationId(), p.name()));
        Timestamp now = Timestamp.from(Instant.now());
        data.funds().forEach(f -> {
            jdbc.update("INSERT INTO fund (id, organization_id, name, allocated_amount, paid_amount) VALUES (?, ?, ?, ?, ?)",
                    f.id(), f.organizationId(), f.name(), f.allocated(), f.openingPaid());
            if (f.openingPaid().signum() > 0) {
                jdbc.update("""
                        INSERT INTO fund_ledger (organization_id, fund_id, entry_type, amount, created_at)
                        VALUES (?, ?, 'OPENING_PAID', ?, ?)
                        """, f.organizationId(), f.id(), f.openingPaid(), now);
            }
        });
    }
}
