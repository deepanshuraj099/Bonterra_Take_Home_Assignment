package com.communitybridge;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.communitybridge.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.DataIntegrityViolationException;

/** The database refuses bad money and cross-nonprofit links even if application code were wrong. */
class SchemaIT extends IntegrationTest {

    @BeforeEach
    void approvedRequest() {
        approved("F-A-RENT", "10.00", "key-schema");
    }

    @ParameterizedTest(name = "TC-DAT-04 Database refuses: {0}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "negative balance | UPDATE fund SET committed_amount = -1 WHERE id = 'F-A-RENT'",
        "more than allocated | UPDATE fund SET committed_amount = 10000.01 WHERE id = 'F-A-RENT'",
        "sub-cent balance, never rounded | UPDATE fund SET committed_amount = 10.005 WHERE id = 'F-A-RENT'",
        "sub-cent request, never rounded | UPDATE assistance_request SET amount = 10.005",
        "zero request | UPDATE assistance_request SET amount = 0",
        "participant of another nonprofit | UPDATE assistance_request SET participant_id = 'P-B-001'",
        "fund of another nonprofit | UPDATE fund_ledger SET fund_id = 'F-B-RENT'",
        "approver of another nonprofit | UPDATE assistance_request SET decided_by = 'pm_org_b'",
        "approved without approver | UPDATE assistance_request SET decided_by = NULL, decided_at = NULL",
        "paid without payer | UPDATE assistance_request SET status = 'PAID'",
        "second reservation | INSERT INTO fund_ledger (organization_id, fund_id, request_id, entry_type, amount, actor_staff_id, created_at) SELECT organization_id, fund_id, request_id, entry_type, amount, actor_staff_id, now() FROM fund_ledger WHERE entry_type = 'RESERVATION'"
    })
    void refusesBadData(String rule, String sql) {
        assertThatThrownBy(() -> jdbc.update(sql)).isInstanceOf(DataIntegrityViolationException.class);
    }
}
