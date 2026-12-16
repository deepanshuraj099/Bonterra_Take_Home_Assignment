package com.communitybridge.seed;

import java.math.BigDecimal;
import java.util.List;

/** Validated workbook content, ready to insert. */
public record SeedData(List<Organization> organizations, List<StaffRow> staff, List<ParticipantRow> participants,
        List<FundRow> funds) {

    public record Organization(String id, String name) {
    }

    public record StaffRow(String id, String organizationId, String name, String role) {
    }

    public record ParticipantRow(String id, String organizationId, String name) {
    }

    public record FundRow(String id, String organizationId, String name, BigDecimal allocated, BigDecimal openingPaid) {
    }
}
