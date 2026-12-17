package com.communitybridge.mcp;

import com.communitybridge.application.RequestService;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import org.springframework.stereotype.Component;

/** Tools for submitting, deciding and reading requests. Each handler checks arguments and calls one service. */
@Component
public class RequestTools {

    private final ToolSpecs specs;
    private final RequestService requests;

    public RequestTools(ToolSpecs specs, RequestService requests) {
        this.specs = specs;
        this.requests = requests;
    }

    /** {@code create_assistance_request}, for case workers. */
    public SyncToolSpecification createAssistanceRequest() {
        return specs.tool("create_assistance_request",
                "Submit a new assistance request for an existing participant. It starts as PENDING and reserves no money. "
                        + "Amount is a USD string such as \"300.00\". Use a new idempotencyKey for each new request and "
                        + "reuse it only when retrying the same request.", false, args -> {
                    args.rejectUnknown("participantId", "fundId", "amount", "purpose", "idempotencyKey");
                    return requests.create(args.requiredId("participantId"), args.requiredId("fundId"),
                            args.requiredMoney("amount"), args.requiredText("purpose", 500),
                            args.requiredKey("idempotencyKey"));
                });
    }

    /** {@code approve_assistance_request}, for program managers. */
    public SyncToolSpecification approveAssistanceRequest() {
        return specs.tool("approve_assistance_request",
                "Approve a PENDING request and reserve its full amount from its fund. Fails if the fund has too little available.",
                false, args -> {
                    args.rejectUnknown("requestId");
                    return requests.approve(args.requiredUuid("requestId"));
                });
    }

    /** {@code reject_assistance_request}, for program managers. */
    public SyncToolSpecification rejectAssistanceRequest() {
        return specs.tool("reject_assistance_request",
                "Reject a PENDING request. No money is affected. This is final.", false, args -> {
                    args.rejectUnknown("requestId");
                    return requests.reject(args.requiredUuid("requestId"));
                });
    }

    /** {@code get_assistance_request}, for every role. */
    public SyncToolSpecification getAssistanceRequest() {
        return specs.tool("get_assistance_request", "Get one assistance request by its ID, whatever its status.", true,
                args -> {
                    args.rejectUnknown("requestId");
                    return requests.get(args.requiredUuid("requestId"));
                });
    }

    /** {@code list_assistance_requests}, for every role. */
    public SyncToolSpecification listAssistanceRequests() {
        return specs.tool("list_assistance_requests",
                "List your nonprofit's assistance requests in all statuses, newest first. Give status to see only one, "
                        + "for example PENDING.", true, args -> {
                    args.rejectUnknown("status", "limit");
                    return requests.list(args.optionalStatus(), args.optionalLimit());
                });
    }
}
