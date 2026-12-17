package com.communitybridge.application;

import com.communitybridge.domain.Fund;
import com.communitybridge.domain.Money;
import com.communitybridge.dto.FundDto;
import com.communitybridge.dto.FundingSummaryOutput;
import com.communitybridge.persistence.FundRepository;
import com.communitybridge.security.CurrentCaller;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Shows where the money stands. Totals are added up here so that no client has to do the arithmetic. */
@Service
public class FundingSummaryService {

    private final FundRepository funds;

    public FundingSummaryService(FundRepository funds) {
        this.funds = funds;
    }

    /** Totals for one fund, or for the whole nonprofit when the ID is null. */
    @Transactional(readOnly = true)
    public FundingSummaryOutput summary(String fundIdOrNull) {
        String org = CurrentCaller.get().organizationId();
        List<Fund> rows = fundIdOrNull == null
                ? funds.findByOrganizationIdOrderByIdAsc(org)
                : List.of(funds.findByIdAndOrganizationId(fundIdOrNull, org)
                        .orElseThrow(() -> DirectoryService.notFound("fund")));

        BigDecimal allocated = BigDecimal.ZERO;
        BigDecimal committed = BigDecimal.ZERO;
        BigDecimal paid = BigDecimal.ZERO;
        BigDecimal available = BigDecimal.ZERO;
        for (Fund f : rows) {
            allocated = allocated.add(f.getAllocatedAmount());
            committed = committed.add(f.getCommittedAmount());
            paid = paid.add(f.getPaidAmount());
            available = available.add(f.available());
        }
        return new FundingSummaryOutput(
                "USD",
                rows.stream().map(FundDto::from).toList(),
                new FundingSummaryOutput.Totals(
                        Money.format(allocated), Money.format(committed), Money.format(paid), Money.format(available)));
    }
}
