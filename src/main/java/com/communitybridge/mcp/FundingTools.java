package com.communitybridge.mcp;

import com.communitybridge.application.FundingSummaryService;
import com.communitybridge.application.PaymentService;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import org.springframework.stereotype.Component;

/** Tools for the simulated payment and the funding summary. */
@Component
public class FundingTools {

    private final ToolSpecs specs;
    private final PaymentService payments;
    private final FundingSummaryService summaries;

    public FundingTools(ToolSpecs specs, PaymentService payments, FundingSummaryService summaries) {
        this.specs = specs;
        this.payments = payments;
        this.summaries = summaries;
    }

    /** {@code record_payment}, for finance staff. */
    public SyncToolSpecification recordPayment() {
        return specs.tool("record_payment",
                "Record the simulated full payment of an APPROVED request. Succeeds only once. No real money moves.", false,
                args -> {
                    args.rejectUnknown("requestId");
                    return payments.recordPayment(args.requiredUuid("requestId"));
                });
    }

    /** {@code get_funding_summary}, for every role. */
    public SyncToolSpecification getFundingSummary() {
        return specs.tool("get_funding_summary",
                "Show allocated, committed, paid and available amounts per fund and in total for your nonprofit.", true,
                args -> {
                    args.rejectUnknown("fundId");
                    return summaries.summary(args.optionalId("fundId"));
                });
    }
}
