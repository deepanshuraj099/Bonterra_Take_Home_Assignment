package com.communitybridge.application;

import com.communitybridge.domain.AssistanceRequest;
import com.communitybridge.domain.LedgerEntry;
import com.communitybridge.domain.RequestStatus;
import com.communitybridge.dto.DecisionOutput;
import com.communitybridge.dto.FundDto;
import com.communitybridge.dto.RequestDto;
import com.communitybridge.persistence.AssistanceRequestRepository;
import com.communitybridge.persistence.FundRepository;
import com.communitybridge.persistence.LedgerRepository;
import com.communitybridge.security.CallerPrincipal;
import com.communitybridge.security.CurrentCaller;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Records the simulated payment of an approved request. Succeeds once; no real money moves. */
@Service
public class PaymentService {

    private final AssistanceRequestRepository requests;
    private final FundRepository funds;
    private final LedgerRepository ledger;

    public PaymentService(AssistanceRequestRepository requests, FundRepository funds, LedgerRepository ledger) {
        this.requests = requests;
        this.funds = funds;
        this.ledger = ledger;
    }

    /**
     * Moves the full approved amount from committed to paid. Available money does not change.
     *
     * <p>The row lock makes a simultaneous second payment wait. It then sees PAID and is refused.
     */
    @PreAuthorize("hasRole('FINANCE_STAFF')")
    @Transactional
    public DecisionOutput recordPayment(UUID requestId) {
        CallerPrincipal caller = CurrentCaller.get();
        String org = caller.organizationId();
        AssistanceRequest request = requests.findForUpdate(requestId, org)
                .orElseThrow(() -> DirectoryService.notFound("assistance request"));
        request.getStatus().requireTransition(RequestStatus.PAID);

        int settled = funds.settle(request.getFundId(), org, request.getAmount());
        if (settled == 0) {
            // An APPROVED request always has its reservation in committed money, so this means the data is inconsistent.
            // ToolExecutor logs it and returns INTERNAL_ERROR with a reference ID.
            throw new IllegalStateException("Reservation missing for approved request " + requestId);
        }
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        request.markPaid(caller.staffId(), now);
        ledger.save(LedgerEntry.payment(org, request.getFundId(), request.getId(), request.getAmount(), caller.staffId(), now));
        var fund = funds.findByIdAndOrganizationId(request.getFundId(), org)
                .orElseThrow(() -> DirectoryService.notFound("fund"));
        return new DecisionOutput(RequestDto.from(request), FundDto.from(fund));
    }
}
