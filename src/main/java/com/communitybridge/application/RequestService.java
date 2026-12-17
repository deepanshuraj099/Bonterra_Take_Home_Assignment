package com.communitybridge.application;

import com.communitybridge.domain.AssistanceRequest;
import com.communitybridge.domain.LedgerEntry;
import com.communitybridge.domain.Money;
import com.communitybridge.domain.RequestStatus;
import com.communitybridge.dto.CreateRequestOutput;
import com.communitybridge.dto.DecisionOutput;
import com.communitybridge.dto.FundDto;
import com.communitybridge.dto.RequestDto;
import com.communitybridge.dto.RequestListOutput;
import com.communitybridge.dto.RequestOutput;
import com.communitybridge.error.AppException;
import com.communitybridge.error.ErrorCode;
import com.communitybridge.persistence.AssistanceRequestRepository;
import com.communitybridge.persistence.FundRepository;
import com.communitybridge.persistence.LedgerRepository;
import com.communitybridge.persistence.ParticipantRepository;
import com.communitybridge.security.CallerPrincipal;
import com.communitybridge.security.CurrentCaller;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Create, approve, reject and read assistance requests. Role checks run before any database work. */
@Service
public class RequestService {

    private static final String INSERT_REQUEST = """
            INSERT INTO assistance_request
              (id, organization_id, participant_id, fund_id, purpose, amount, status, idempotency_key, created_by, created_at)
            VALUES (?, ?, ?, ?, ?, ?, 'PENDING', ?, ?, ?)
            ON CONFLICT (organization_id, created_by, idempotency_key) DO NOTHING
            """;

    private final ParticipantRepository participants;
    private final FundRepository funds;
    private final AssistanceRequestRepository requests;
    private final LedgerRepository ledger;
    private final JdbcTemplate jdbc;

    public RequestService(ParticipantRepository participants, FundRepository funds,
            AssistanceRequestRepository requests, LedgerRepository ledger, JdbcTemplate jdbc) {
        this.participants = participants;
        this.funds = funds;
        this.requests = requests;
        this.ledger = ledger;
        this.jdbc = jdbc;
    }

    /**
     * Submits a request. It starts PENDING and reserves nothing.
     *
     * <p>The idempotency key makes a retry safe: the same key with the same data returns the original request,
     * and with different data it is refused. The unique key in the database decides, so this also holds for two
     * simultaneous calls.
     */
    @PreAuthorize("hasRole('CASE_WORKER')")
    @Transactional
    public CreateRequestOutput create(String participantId, String fundId, BigDecimal amount, String purpose,
            String idempotencyKey) {
        CallerPrincipal caller = CurrentCaller.get();
        String org = caller.organizationId();
        participants.findByIdAndOrganizationId(participantId, org).orElseThrow(() -> DirectoryService.notFound("participant"));
        funds.findByIdAndOrganizationId(fundId, org).orElseThrow(() -> DirectoryService.notFound("fund"));

        UUID id = UUID.randomUUID();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        int inserted = jdbc.update(INSERT_REQUEST, id, org, participantId, fundId, purpose, amount, idempotencyKey,
                caller.staffId(), java.sql.Timestamp.from(now));
        if (inserted == 1) {
            AssistanceRequest created = new AssistanceRequest(id, org, participantId, fundId, purpose, amount,
                    idempotencyKey, caller.staffId(), now);
            return new CreateRequestOutput(RequestDto.from(created), false);
        }
        // Same key already used by this staff member: the insert did nothing, so compare with the stored row.
        AssistanceRequest original = requests.findByOrganizationIdAndCreatedByAndIdempotencyKey(org, caller.staffId(), idempotencyKey)
                .orElseThrow(() -> new IllegalStateException("Idempotent insert neither inserted nor found a row."));
        boolean sameData = original.getParticipantId().equals(participantId)
                && original.getFundId().equals(fundId)
                && original.getAmount().compareTo(amount) == 0
                && original.getPurpose().equals(purpose);
        if (!sameData) {
            throw AppException.of(ErrorCode.DUPLICATE_OPERATION,
                    "This idempotency key was already used for a different request.",
                    "currentStatus", original.getStatus().name());
        }
        return new CreateRequestOutput(RequestDto.from(original), true);
    }

    /**
     * Approves a request and reserves its full amount, or changes nothing.
     *
     * <ol>
     * <li>Lock the request row, then check its state. Two decisions on one request cannot both win.</li>
     * <li>Reserve with one conditional update. PostgreSQL checks the latest balance, so two approvals cannot
     * spend the same money.</li>
     * <li>Write the ledger row in the same transaction.</li>
     * </ol>
     *
     * <p>The lock order is always request, then fund, so two calls cannot block each other for ever.
     */
    @PreAuthorize("hasRole('PROGRAM_MANAGER')")
    @Transactional
    public DecisionOutput approve(UUID requestId) {
        CallerPrincipal caller = CurrentCaller.get();
        String org = caller.organizationId();
        AssistanceRequest request = lockRequest(requestId, org);
        request.getStatus().requireTransition(RequestStatus.APPROVED);

        int reserved = funds.reserve(request.getFundId(), org, request.getAmount());
        if (reserved == 0) {
            var fund = funds.findByIdAndOrganizationId(request.getFundId(), org).orElseThrow(() -> DirectoryService.notFound("fund"));
            throw AppException.of(ErrorCode.INSUFFICIENT_FUNDS, "The fund does not have enough available money for this request.",
                    "availableAmount", Money.format(fund.available()),
                    "requestedAmount", Money.format(request.getAmount()));
        }
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        request.markApproved(caller.staffId(), now);
        ledger.save(LedgerEntry.reservation(org, request.getFundId(), request.getId(), request.getAmount(), caller.staffId(), now));
        var fund = funds.findByIdAndOrganizationId(request.getFundId(), org).orElseThrow(() -> DirectoryService.notFound("fund"));
        return new DecisionOutput(RequestDto.from(request), FundDto.from(fund));
    }

    /** Rejects a PENDING request. Uses the same lock as approve, so only one of them can win. */
    @PreAuthorize("hasRole('PROGRAM_MANAGER')")
    @Transactional
    public RequestOutput reject(UUID requestId) {
        CallerPrincipal caller = CurrentCaller.get();
        AssistanceRequest request = lockRequest(requestId, caller.organizationId());
        request.getStatus().requireTransition(RequestStatus.REJECTED);
        request.markRejected(caller.staffId(), Instant.now().truncatedTo(ChronoUnit.MICROS));
        return new RequestOutput(RequestDto.from(request));
    }

    /** One request in any state. */
    @Transactional(readOnly = true)
    public RequestOutput get(UUID requestId) {
        AssistanceRequest request = requests.findByIdAndOrganizationId(requestId, CurrentCaller.get().organizationId())
                .orElseThrow(() -> DirectoryService.notFound("assistance request"));
        return new RequestOutput(RequestDto.from(request));
    }

    /** Newest first. Reads one row more than the limit to know whether more exist. */
    @Transactional(readOnly = true)
    public RequestListOutput list(RequestStatus statusOrNull, int limit) {
        String org = CurrentCaller.get().organizationId();
        PageRequest page = PageRequest.of(0, limit + 1);
        List<AssistanceRequest> rows = statusOrNull == null
                ? requests.findByOrganizationIdOrderByCreatedAtDescIdDesc(org, page)
                : requests.findByOrganizationIdAndStatusOrderByCreatedAtDescIdDesc(org, statusOrNull, page);
        boolean truncated = rows.size() > limit;
        return new RequestListOutput(rows.stream().limit(limit).map(RequestDto::from).toList(), truncated);
    }

    /** Locks the request row. This must be the first load of the row in the transaction. */
    AssistanceRequest lockRequest(UUID requestId, String org) {
        return requests.findForUpdate(requestId, org).orElseThrow(() -> DirectoryService.notFound("assistance request"));
    }
}
