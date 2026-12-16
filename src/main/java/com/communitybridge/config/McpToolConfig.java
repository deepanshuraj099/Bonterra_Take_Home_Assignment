package com.communitybridge.config;

import com.communitybridge.mcp.DirectoryTools;
import com.communitybridge.mcp.FundingTools;
import com.communitybridge.mcp.RequestTools;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** The nine tools. The MCP starter reads beans of type List, so single SyncToolSpecification beans are ignored. */
@Configuration
@Profile("!setup")
public class McpToolConfig {

    @Bean
    List<SyncToolSpecification> communityBridgeTools(DirectoryTools directory, RequestTools requests, FundingTools funding) {
        return List.of(
                directory.lookupParticipant(),
                directory.lookupFund(),
                requests.createAssistanceRequest(),
                requests.approveAssistanceRequest(),
                requests.rejectAssistanceRequest(),
                funding.recordPayment(),
                requests.getAssistanceRequest(),
                requests.listAssistanceRequests(),
                funding.getFundingSummary());
    }
}
