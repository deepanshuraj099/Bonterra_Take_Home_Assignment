package com.communitybridge;

import static org.assertj.core.api.Assertions.assertThat;

import com.communitybridge.support.IntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Lookups, retrieval, money movement and idempotency. */
class WorkflowIT extends IntegrationTest {

    private static List<String> values(JsonNode array, String field) {
        List<String> found = new ArrayList<>();
        array.forEach(item -> found.add(item.get(field).asText()));
        return found;
    }

    @Test
    @DisplayName("TC-LKP-01 Participant lookup without ID lists own participants in ID order")
    void listsParticipants() {
        JsonNode body = call("cw_org_a", "lookup_participant", Map.of()).ok();
        assertThat(values(body.get("participants"), "participantId")).containsExactly("P-A-001", "P-A-002");
        assertThat(body.get("truncated").asBoolean()).isFalse();
    }

    @Test
    @DisplayName("TC-LKP-02 Participant and fund lookup by ID return exactly one")
    void looksUpById() {
        JsonNode participants = call("cw_org_a", "lookup_participant", Map.of("participantId", "P-A-002")).ok();
        assertThat(values(participants.get("participants"), "name")).containsExactly("Participant Bravo");
        JsonNode funds = call("cw_org_a", "lookup_fund", Map.of("fundId", "F-A-UTIL")).ok();
        assertThat(values(funds.get("funds"), "availableAmount")).containsExactly("500.00");
    }

    @ParameterizedTest(name = "TC-LKP-03 {0} with unknown or other-nonprofit ID {2}")
    @CsvSource({"lookup_participant,participantId,P-NONE", "lookup_participant,participantId,P-B-001",
        "lookup_fund,fundId,F-NONE", "lookup_fund,fundId,F-B-RENT",
        "get_funding_summary,fundId,F-NONE", "get_funding_summary,fundId,F-B-RENT"})
    void unknownAndForeignIdsLookTheSame(String tool, String argument, String id) {
        assertThat(call("cw_org_a", tool, Map.of(argument, id)).code()).isEqualTo("NOT_FOUND");
    }

    @Test
    @DisplayName("TC-LKP-04 Fund lookup without ID lists own funds with balances")
    void listsFunds() {
        JsonNode funds = call("finance_org_a", "lookup_fund", Map.of()).ok().get("funds");
        assertThat(values(funds, "fundId")).containsExactly("F-A-RENT", "F-A-TRANSPORT", "F-A-UTIL");
        assertThat(values(funds, "availableAmount")).containsExactly("10000.00", "1750.00", "500.00");
    }

    @Test
    @DisplayName("TC-GET-01 Get a request in each of the four statuses")
    void getsRequestInEveryStatus() {
        String pending = pending("F-A-RENT", "10.00", "key-pending");
        String approved = approved("F-A-RENT", "10.00", "key-approved");
        String rejected = pending("F-A-RENT", "10.00", "key-rejected");
        call("pm_org_a", "reject_assistance_request", rejected).ok();
        String paid = approved("F-A-RENT", "10.00", "key-paid-01");
        call("finance_org_a", "record_payment", paid).ok();

        Map.of(pending, "PENDING", approved, "APPROVED", rejected, "REJECTED", paid, "PAID").forEach((id, status) -> {
            JsonNode request = call("cw_org_a", "get_assistance_request", id).ok().get("request");
            assertThat(request.get("status").asText()).isEqualTo(status);
            assertThat(request.has("decidedBy")).isEqualTo(!status.equals("PENDING"));
            assertThat(request.has("paidBy")).isEqualTo(status.equals("PAID"));
        });
    }

    @Test
    @DisplayName("TC-LST-01 List without a filter shows all statuses, newest first")
    void listsNewestFirst() {
        String first = pending("F-A-RENT", "1.00", "key-list-01");
        String second = approved("F-A-RENT", "2.00", "key-list-02");
        String third = pending("F-A-RENT", "3.00", "key-list-03");
        JsonNode body = call("pm_org_a", "list_assistance_requests", Map.of()).ok();
        assertThat(values(body.get("requests"), "requestId")).containsExactly(third, second, first);
        assertThat(values(body.get("requests"), "status")).containsExactly("PENDING", "APPROVED", "PENDING");
    }

    @ParameterizedTest(name = "TC-LST-02 List only {0}")
    @ValueSource(strings = {"PENDING", "APPROVED", "REJECTED", "PAID"})
    void listsByStatus(String status) {
        pending("F-A-RENT", "1.00", "key-status-1");
        approved("F-A-RENT", "1.00", "key-status-2");
        call("pm_org_a", "reject_assistance_request", pending("F-A-RENT", "1.00", "key-status-3")).ok();
        call("finance_org_a", "record_payment", approved("F-A-RENT", "1.00", "key-status-4")).ok();
        JsonNode body = call("cw_org_a", "list_assistance_requests", Map.of("status", status)).ok();
        assertThat(values(body.get("requests"), "status")).containsExactly(status);
    }

    @Test
    @DisplayName("TC-LST-03 List beyond the limit is cut and marked truncated")
    void truncatesList() {
        for (int i = 0; i < 3; i++) {
            pending("F-A-RENT", "1.00", "key-limit-" + i);
        }
        JsonNode cut = call("cw_org_a", "list_assistance_requests", Map.of("limit", 2)).ok();
        assertThat(cut.get("requests")).hasSize(2);
        assertThat(cut.get("truncated").asBoolean()).isTrue();
        JsonNode all = call("cw_org_a", "list_assistance_requests", Map.of("limit", 3)).ok();
        assertThat(all.get("truncated").asBoolean()).isFalse();
    }

    @Test
    @DisplayName("TC-LST-04 List with no matches is empty")
    void listsNothing() {
        JsonNode body = call("cw_org_a", "list_assistance_requests", Map.of("status", "PAID")).ok();
        assertThat(body.get("requests")).isEmpty();
        assertThat(body.get("truncated").asBoolean()).isFalse();
    }

    @Test
    @DisplayName("TC-FIN-01 Creating a request reserves nothing")
    void createReservesNothing() {
        JsonNode body = create("cw_org_a", "P-A-001", "F-A-RENT", "300.00", "key-fin-001").ok();
        assertThat(body.at("/request/status").asText()).isEqualTo("PENDING");
        assertThat(body.at("/request/amount").asText()).isEqualTo("300.00");
        assertThat(body.at("/request/createdBy").asText()).isEqualTo("cw_org_a");
        assertThat(body.get("replayed").asBoolean()).isFalse();
        assertFund("F-A-RENT", "0", "0");
    }

    @Test
    @DisplayName("TC-FIN-02 Approving 300.00 of 10000.00 leaves 9700.00 available")
    void approvalReservesFullAmount() {
        String id = pending("F-A-RENT", "300.00", "key-fin-002");
        JsonNode body = call("pm_org_a", "approve_assistance_request", id).ok();
        assertThat(body.at("/request/status").asText()).isEqualTo("APPROVED");
        assertThat(body.at("/request/decidedBy").asText()).isEqualTo("pm_org_a");
        assertThat(body.at("/fund/committedAmount").asText()).isEqualTo("300.00");
        assertThat(body.at("/fund/availableAmount").asText()).isEqualTo("9700.00");
        assertThat(statusOf(id)).isEqualTo("APPROVED");
        assertFund("F-A-RENT", "300", "0");
    }

    @Test
    @DisplayName("TC-FIN-03 Rejecting a pending request changes no balance")
    void rejectionChangesNoBalance() {
        String id = pending("F-A-RENT", "300.00", "key-fin-003");
        call("pm_org_a", "reject_assistance_request", id).ok();
        assertThat(statusOf(id)).isEqualTo("REJECTED");
        assertFund("F-A-RENT", "0", "0");
    }

    @Test
    @DisplayName("TC-FIN-04 Paying moves committed to paid and keeps 9700.00 available")
    void paymentMovesCommittedToPaid() {
        String id = approved("F-A-RENT", "300.00", "key-fin-004");
        JsonNode body = call("finance_org_a", "record_payment", id).ok();
        assertThat(body.at("/request/status").asText()).isEqualTo("PAID");
        assertThat(body.at("/request/paidBy").asText()).isEqualTo("finance_org_a");
        assertThat(body.at("/fund/committedAmount").asText()).isEqualTo("0.00");
        assertThat(body.at("/fund/paidAmount").asText()).isEqualTo("300.00");
        assertThat(body.at("/fund/availableAmount").asText()).isEqualTo("9700.00");
        assertFund("F-A-RENT", "0", "300");
    }

    @Test
    @DisplayName("TC-FIN-05 Approving exactly the available balance succeeds")
    void approvesExactBalance() {
        String id = pending("F-A-UTIL", "500.00", "key-fin-005");
        JsonNode body = call("pm_org_a", "approve_assistance_request", id).ok();
        assertThat(body.at("/fund/availableAmount").asText()).isEqualTo("0.00");
    }

    @Test
    @DisplayName("TC-FIN-06 Approving one cent more than available fails and stays PENDING")
    void refusesOneCentTooMuch() {
        String id = pending("F-A-UTIL", "500.01", "key-fin-006");
        Result result = call("pm_org_a", "approve_assistance_request", id);
        assertThat(result.code()).isEqualTo("INSUFFICIENT_FUNDS");
        assertThat(result.detail("availableAmount")).isEqualTo("500.00");
        assertThat(result.detail("requestedAmount")).isEqualTo("500.01");
        assertThat(statusOf(id)).isEqualTo("PENDING");
        assertThat(ledgerCount(id, "RESERVATION")).isZero();
        assertFund("F-A-UTIL", "0", "0");
    }

    @Test
    @DisplayName("TC-FIN-07 Cent amounts add up exactly")
    void centsAddUpExactly() {
        approved("F-A-RENT", "0.10", "key-cents-1");
        approved("F-A-RENT", "0.20", "key-cents-2");
        assertFund("F-A-RENT", "0.30", "0");
    }

    @Test
    @DisplayName("TC-FIN-08 Summary totals equal the sum of the funds, with opening paid money")
    void summaryTotals() {
        approved("F-A-RENT", "300.00", "key-summary");
        JsonNode totals = call("cw_org_a", "get_funding_summary", Map.of()).ok().get("totals");
        assertThat(totals.get("allocatedAmount").asText()).isEqualTo("12500.00");
        assertThat(totals.get("committedAmount").asText()).isEqualTo("300.00");
        assertThat(totals.get("paidAmount").asText()).isEqualTo("250.00");
        assertThat(totals.get("availableAmount").asText()).isEqualTo("11950.00");
        JsonNode one = call("cw_org_a", "get_funding_summary", Map.of("fundId", "F-A-RENT")).ok();
        assertThat(one.get("funds")).hasSize(1);
        assertThat(one.at("/totals/availableAmount").asText()).isEqualTo("9700.00");
    }

    @Test
    @DisplayName("TC-FIN-09 A failed ledger insert rolls the whole approval back")
    void ledgerFailureRollsBack() {
        String id = pending("F-A-RENT", "300.00", "key-rollback");
        jdbc.execute("ALTER TABLE fund_ledger ADD CONSTRAINT test_block CHECK (entry_type <> 'RESERVATION')");
        try {
            Result result = call("pm_org_a", "approve_assistance_request", id);
            assertThat(result.code()).isEqualTo("INTERNAL_ERROR");
            assertThat(result.detail("referenceId")).isNotBlank();
            assertThat(result.body().toString()).doesNotContain("test_block", "fund_ledger", "Exception");
        } finally {
            jdbc.execute("ALTER TABLE fund_ledger DROP CONSTRAINT test_block");
        }
        assertThat(statusOf(id)).isEqualTo("PENDING");
        assertFund("F-A-RENT", "0", "0");
    }

    @Test
    @DisplayName("TC-FIN-10 Paying when the reservation is missing fails with a reference ID and changes nothing")
    void missingReservationIsAnInternalError() {
        String id = approved("F-A-RENT", "300.00", "key-tampered");
        jdbc.update("DELETE FROM fund_ledger WHERE request_id = ?::uuid", id);
        jdbc.update("UPDATE fund SET committed_amount = 0 WHERE id = 'F-A-RENT'");
        Result result = call("finance_org_a", "record_payment", id);
        assertThat(result.code()).isEqualTo("INTERNAL_ERROR");
        assertThat(result.detail("referenceId")).isNotBlank();
        assertThat(statusOf(id)).isEqualTo("APPROVED");
        assertFund("F-A-RENT", "0", "0");
    }

    @Test
    @DisplayName("TC-IDM-01 Repeating create with the same key returns the same request")
    void replaysCreate() {
        String id = pending("F-A-RENT", "300.00", "key-idem-01");
        JsonNode again = create("cw_org_a", "P-A-001", "F-A-RENT", "300.00", "key-idem-01").ok();
        assertThat(again.at("/request/requestId").asText()).isEqualTo(id);
        assertThat(again.get("replayed").asBoolean()).isTrue();
        assertThat(requestCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("TC-IDM-02 300 and 300.00 are the same amount on retry")
    void replayComparesAmountsNumerically() {
        pending("F-A-RENT", "300.00", "key-idem-02");
        JsonNode again = create("cw_org_a", "P-A-001", "F-A-RENT", "300", "key-idem-02").ok();
        assertThat(again.get("replayed").asBoolean()).isTrue();
    }

    @ParameterizedTest(name = "TC-IDM-03 Same key with different data: {0} {1} {2} \"{3}\"")
    @CsvSource({"P-A-002,F-A-RENT,300.00,Test purpose", "P-A-001,F-A-UTIL,300.00,Test purpose",
        "P-A-001,F-A-RENT,301.00,Test purpose", "P-A-001,F-A-RENT,300.00,Other purpose"})
    void refusesKeyReuseWithOtherData(String participant, String fund, String amount, String purpose) {
        pending("F-A-RENT", "300.00", "key-idem-03");
        Result result = call("cw_org_a", "create_assistance_request", Map.of("participantId", participant, "fundId", fund,
                "amount", amount, "purpose", purpose, "idempotencyKey", "key-idem-03"));
        assertThat(result.code()).isEqualTo("DUPLICATE_OPERATION");
        assertThat(requestCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("TC-IDM-04 Replay after approval shows the current state")
    void replayShowsCurrentState() {
        approved("F-A-RENT", "300.00", "key-idem-04");
        JsonNode again = create("cw_org_a", "P-A-001", "F-A-RENT", "300.00", "key-idem-04").ok();
        assertThat(again.at("/request/status").asText()).isEqualTo("APPROVED");
    }

    @Test
    @DisplayName("TC-IDM-05 A failed create does not use up its key")
    void failedCreateKeepsKeyFree() {
        assertThat(create("cw_org_a", "P-NONE", "F-A-RENT", "300.00", "key-idem-05").code()).isEqualTo("NOT_FOUND");
        JsonNode created = create("cw_org_a", "P-A-001", "F-A-RENT", "300.00", "key-idem-05").ok();
        assertThat(created.get("replayed").asBoolean()).isFalse();
    }

    @Test
    @DisplayName("TC-IDM-06 Approving twice reserves once")
    void approvesOnce() {
        String id = approved("F-A-RENT", "300.00", "key-idem-06");
        Result again = call("pm_org_a", "approve_assistance_request", id);
        assertThat(again.code()).isEqualTo("DUPLICATE_OPERATION");
        assertThat(again.detail("currentStatus")).isEqualTo("APPROVED");
        assertThat(ledgerCount(id, "RESERVATION")).isEqualTo(1);
        assertFund("F-A-RENT", "300", "0");
    }

    @Test
    @DisplayName("TC-IDM-07 Rejecting twice is refused as a duplicate")
    void rejectsOnce() {
        String id = pending("F-A-RENT", "300.00", "key-idem-07");
        call("pm_org_a", "reject_assistance_request", id).ok();
        assertThat(call("pm_org_a", "reject_assistance_request", id).code()).isEqualTo("DUPLICATE_OPERATION");
    }

    @Test
    @DisplayName("TC-IDM-08 Paying twice pays once")
    void paysOnce() {
        String id = approved("F-A-RENT", "300.00", "key-idem-08");
        call("finance_org_a", "record_payment", id).ok();
        Result again = call("finance_org_a", "record_payment", id);
        assertThat(again.code()).isEqualTo("DUPLICATE_OPERATION");
        assertThat(again.detail("currentStatus")).isEqualTo("PAID");
        assertThat(ledgerCount(id, "PAYMENT")).isEqualTo(1);
        assertFund("F-A-RENT", "0", "300");
    }
}
