package com.communitybridge;

import static org.assertj.core.api.Assertions.assertThat;

import com.communitybridge.support.IntegrationTest;
import com.communitybridge.support.TestDatabase;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

/**
 * Competing operations. Starting two threads may pass by luck, so most tests force the overlap: the test holds
 * the contested row, waits until PostgreSQL reports both callers blocked on a lock, then lets them go.
 */
class ConcurrencyIT extends IntegrationTest {

    private final ExecutorService threads = Executors.newFixedThreadPool(2);

    @AfterEach
    void stopThreads() {
        threads.shutdownNow();
    }

    @Test
    @DisplayName("TC-CON-01 Two 400.00 approvals on a 500.00 fund: one succeeds, one INSUFFICIENT_FUNDS")
    void competingApprovalsCannotOverspend() throws Exception {
        String first = pending("F-A-UTIL", "400.00", "key-con-0001");
        String second = pending("F-A-UTIL", "400.00", "key-con-0002");

        List<Result> results = overlapping("SELECT 1 FROM fund WHERE id = 'F-A-UTIL' FOR UPDATE",
                () -> call("pm_org_a", "approve_assistance_request", first),
                () -> call("pm_org_a", "approve_assistance_request", second));

        assertThat(codes(results)).containsExactlyInAnyOrder("OK", "INSUFFICIENT_FUNDS");
        Result loser = results.stream().filter(Result::isError).findFirst().orElseThrow();
        assertThat(loser.detail("availableAmount")).isEqualTo("100.00");
        assertThat(List.of(statusOf(first), statusOf(second))).containsExactlyInAnyOrder("APPROVED", "PENDING");
        assertThat(ledgerCount(first, "RESERVATION") + ledgerCount(second, "RESERVATION")).isEqualTo(1);
        assertFund("F-A-UTIL", "400", "0");
    }

    @Test
    @DisplayName("TC-CON-02 Approve and reject the same request: exactly one succeeds")
    void approveAgainstReject() throws Exception {
        String id = pending("F-A-RENT", "300.00", "key-con-0003");

        List<Result> results = overlapping(lockRequest(id),
                () -> call("pm_org_a", "approve_assistance_request", id),
                () -> call("pm_org_a", "reject_assistance_request", id));

        assertThat(codes(results)).containsExactlyInAnyOrder("OK", "INVALID_STATE_TRANSITION");
        boolean approved = statusOf(id).equals("APPROVED");
        assertThat(results.getFirst().isError()).isEqualTo(!approved);
        assertFund("F-A-RENT", approved ? "300" : "0", "0");
    }

    @Test
    @DisplayName("TC-CON-03 Approve the same request twice at once: one reservation")
    void doubleApproval() throws Exception {
        String id = pending("F-A-RENT", "300.00", "key-con-0004");
        Callable<Result> approve = () -> call("pm_org_a", "approve_assistance_request", id);

        assertThat(codes(overlapping(lockRequest(id), approve, approve)))
                .containsExactlyInAnyOrder("OK", "DUPLICATE_OPERATION");
        assertThat(ledgerCount(id, "RESERVATION")).isEqualTo(1);
        assertFund("F-A-RENT", "300", "0");
    }

    @Test
    @DisplayName("TC-CON-04 Pay the same request twice at once: one payment")
    void doublePayment() throws Exception {
        String id = approved("F-A-RENT", "300.00", "key-con-0005");
        Callable<Result> pay = () -> call("finance_org_a", "record_payment", id);

        assertThat(codes(overlapping(lockRequest(id), pay, pay))).containsExactlyInAnyOrder("OK", "DUPLICATE_OPERATION");
        assertThat(ledgerCount(id, "PAYMENT")).isEqualTo(1);
        assertFund("F-A-RENT", "0", "300");
    }

    @RepeatedTest(value = 10, name = "TC-CON-05 Two creates with the same key at once: one row (run {currentRepetition})")
    void doubleCreate() throws Exception {
        Callable<Result> create = () -> create("cw_org_a", "P-A-001", "F-A-RENT", "300.00", "key-con-0006");

        List<Result> results = racing(create, create);

        assertThat(codes(results)).containsExactly("OK", "OK");
        assertThat(results.stream().map(r -> r.body().at("/request/requestId").asText()).distinct()).hasSize(1);
        assertThat(results.stream().map(r -> r.body().get("replayed").asBoolean())).containsExactlyInAnyOrder(true, false);
        assertThat(requestCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("TC-CON-06 A row held longer than the lock timeout gives CONCURRENT_MODIFICATION and no change")
    void lockTimeout() throws Exception {
        String id = pending("F-A-RENT", "300.00", "key-con-0007");
        try (Connection holder = holdRow(lockRequest(id))) {
            assertThat(call("pm_org_a", "approve_assistance_request", id).code()).isEqualTo("CONCURRENT_MODIFICATION");
            holder.rollback();
        }
        assertThat(statusOf(id)).isEqualTo("PENDING");
        assertFund("F-A-RENT", "0", "0");
        call("pm_org_a", "approve_assistance_request", id).ok();
    }

    @RepeatedTest(value = 20, name = "TC-CON-07 Unforced race for the last money (run {currentRepetition})")
    void unforcedRace() throws Exception {
        String first = pending("F-A-UTIL", "400.00", "key-con-0008");
        String second = pending("F-A-UTIL", "400.00", "key-con-0009");
        assertThat(codes(racing(
                () -> call("pm_org_a", "approve_assistance_request", first),
                () -> call("pm_org_a", "approve_assistance_request", second))))
                .containsExactlyInAnyOrder("OK", "INSUFFICIENT_FUNDS");
        assertFund("F-A-UTIL", "400", "0");
    }

    private static String lockRequest(String id) {
        return "SELECT 1 FROM assistance_request WHERE id = '" + id + "' FOR UPDATE";
    }

    private static List<String> codes(List<Result> results) {
        return results.stream().map(Result::code).toList();
    }

    /** Runs both calls while this test holds the contested row, and releases it once both are blocked. */
    private List<Result> overlapping(String lockSql, Callable<Result> a, Callable<Result> b) throws Exception {
        List<Future<Result>> running = new ArrayList<>();
        try (Connection holder = holdRow(lockSql)) {
            running.add(threads.submit(a));
            running.add(threads.submit(b));
            awaitBlocked(2);
            holder.commit();
        }
        return List.of(running.get(0).get(20, TimeUnit.SECONDS), running.get(1).get(20, TimeUnit.SECONDS));
    }

    private List<Result> racing(Callable<Result> a, Callable<Result> b) throws Exception {
        CyclicBarrier start = new CyclicBarrier(2);
        Future<Result> first = threads.submit(() -> {
            start.await();
            return a.call();
        });
        Future<Result> second = threads.submit(() -> {
            start.await();
            return b.call();
        });
        return List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
    }

    private static Connection holdRow(String lockSql) throws SQLException {
        Connection connection = TestDatabase.POSTGRES.createConnection("");
        connection.setAutoCommit(false);
        try (Statement statement = connection.createStatement()) {
            statement.execute(lockSql);
        }
        return connection;
    }

    private void awaitBlocked(int expected) throws InterruptedException {
        int blocked = 0;
        for (int i = 0; i < 200 && blocked < expected; i++) {
            Thread.sleep(20);
            blocked = jdbc.queryForObject("""
                    SELECT count(*) FROM pg_stat_activity
                     WHERE datname = current_database() AND wait_event_type = 'Lock'
                    """, Integer.class);
        }
        assertThat(blocked).as("callers blocked on a lock").isEqualTo(expected);
    }
}
