package com.communitybridge.mcp;

import com.communitybridge.application.DirectoryService;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import org.springframework.stereotype.Component;

/** Tool handlers: validate arguments, call one service, return its output. No rules live here. */
@Component
public class DirectoryTools {

    private final ToolSpecs specs;
    private final DirectoryService directory;

    public DirectoryTools(ToolSpecs specs, DirectoryService directory) {
        this.specs = specs;
        this.directory = directory;
    }

    /** {@code lookup_participant}, for every role. */
    public SyncToolSpecification lookupParticipant() {
        return specs.tool("lookup_participant",
                "Get one participant of your nonprofit by ID, or list them all when no ID is given.", true, args -> {
                    args.rejectUnknown("participantId");
                    return directory.lookupParticipants(args.optionalId("participantId"));
                });
    }

    /** {@code lookup_fund}, for every role. */
    public SyncToolSpecification lookupFund() {
        return specs.tool("lookup_fund",
                "Get one fund of your nonprofit by ID, or list them all when no ID is given, with current balances.", true,
                args -> {
                    args.rejectUnknown("fundId");
                    return directory.lookupFunds(args.optionalId("fundId"));
                });
    }
}
