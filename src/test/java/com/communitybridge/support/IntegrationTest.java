package com.communitybridge.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.communitybridge.application.DirectoryService;
import com.communitybridge.application.FundingSummaryService;
import com.communitybridge.application.PaymentService;
import com.communitybridge.application.RequestService;
import com.communitybridge.mcp.DirectoryTools;
import com.communitybridge.mcp.FundingTools;
import com.communitybridge.mcp.RequestTools;
import com.communitybridge.mcp.ToolExecutor;
import com.communitybridge.mcp.ToolSpecs;
import com.communitybridge.persistence.StaffRepository;
import com.communitybridge.security.CallerResolver;
import com.communitybridge.seed.SeedImporter;
import com.communitybridge.seed.SeedValidator;
import com.communitybridge.seed.WorkbookReader;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Base for integration tests: real PostgreSQL, real services, and tool calls through the same boundary an MCP
 * client reaches. Each test starts from the workbook data and ends with a check that balances match the ledger.
 */
@SpringBootTest
@ActiveProfiles("setup")
public abstract class IntegrationTest {

    protected static final Path WORKBOOK = Path.of("data", "seed", "community-bridge-seed.xlsx");

    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    protected WorkbookReader reader;
    @Autowired
    protected SeedValidator validator;
    @Autowired
    protected SeedImporter importer;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private StaffRepository staff;
    @Autowired
    private DirectoryService directory;
    @Autowired
    private RequestService requests;
    @Autowired
    private PaymentService payments;
    @Autowired
    private FundingSummaryService summaries;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", TestDatabase.POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", TestDatabase.POSTGRES::getUsername);
        registry.add("spring.datasource.password", TestDatabase.POSTGRES::getPassword);
    }

    @BeforeEach
    void resetData() {
        importer.replaceAll(validator.validate(reader.read(WORKBOOK)));
    }

    /** Committed and paid must always equal what the ledger says. */
    @AfterEach
    void assertReconciled() {
        assertThat(jdbc.queryForList("""
                SELECT f.id FROM fund f
                  LEFT JOIN fund_ledger l ON l.fund_id = f.id
                 GROUP BY f.id
                HAVING f.committed_amount <> COALESCE(SUM(l.amount) FILTER (WHERE l.entry_type = 'RESERVATION'), 0)
                                           - COALESCE(SUM(l.amount) FILTER (WHERE l.entry_type = 'PAYMENT'), 0)
                    OR f.paid_amount <> COALESCE(SUM(l.amount) FILTER (WHERE l.entry_type IN ('OPENING_PAID', 'PAYMENT')), 0)
                    OR f.committed_amount + f.paid_amount > f.allocated_amount
                """, String.class)).as("funds whose balances do not match the ledger").isEmpty();
    }

    /** Calls a tool as a server process with this launcher identity would. */
    protected Result call(String identity, String tool, Map<String, Object> arguments) {
        ToolSpecs specs = new ToolSpecs(new ToolExecutor(new CallerResolver(identity, staff), json), json);
        DirectoryTools lookups = new DirectoryTools(specs, directory);
        RequestTools request = new RequestTools(specs, requests);
        FundingTools funding = new FundingTools(specs, payments, summaries);
        SyncToolSpecification spec = switch (tool) {
            case "lookup_participant" -> lookups.lookupParticipant();
            case "lookup_fund" -> lookups.lookupFund();
            case "create_assistance_request" -> request.createAssistanceRequest();
            case "approve_assistance_request" -> request.approveAssistanceRequest();
            case "reject_assistance_request" -> request.rejectAssistanceRequest();
            case "record_payment" -> funding.recordPayment();
            case "get_assistance_request" -> request.getAssistanceRequest();
            case "list_assistance_requests" -> request.listAssistanceRequests();
            case "get_funding_summary" -> funding.getFundingSummary();
            default -> throw new IllegalArgumentException(tool);
        };
        CallToolResult result = spec.callHandler().apply(null, new CallToolRequest(tool, arguments));
        try {
            return new Result(Boolean.TRUE.equals(result.isError()),
                    json.readTree(((TextContent) result.content().getFirst()).text()));
        } catch (Exception e) {
            throw new AssertionError("Tool result is not JSON", e);
        }
    }

    protected Result call(String identity, String tool, String requestId) {
        return call(identity, tool, Map.of("requestId", requestId));
    }

    protected Result create(String identity, String participant, String fund, String amount, String key) {
        return call(identity, "create_assistance_request", Map.of("participantId", participant, "fundId", fund,
                "amount", amount, "purpose", "Test purpose", "idempotencyKey", key));
    }

    /** Creates a PENDING org A request and returns its ID. */
    protected String pending(String fund, String amount, String key) {
        return create("cw_org_a", "P-A-001", fund, amount, key).ok().at("/request/requestId").asText();
    }

    protected String approved(String fund, String amount, String key) {
        String id = pending(fund, amount, key);
        call("pm_org_a", "approve_assistance_request", id).ok();
        return id;
    }

    protected void assertFund(String fund, String committed, String paid) {
        Map<String, Object> row = jdbc.queryForMap("SELECT committed_amount, paid_amount FROM fund WHERE id = ?", fund);
        assertThat((BigDecimal) row.get("committed_amount")).as(fund + " committed").isEqualByComparingTo(committed);
        assertThat((BigDecimal) row.get("paid_amount")).as(fund + " paid").isEqualByComparingTo(paid);
    }

    protected String statusOf(String requestId) {
        return jdbc.queryForObject("SELECT status FROM assistance_request WHERE id = ?::uuid", String.class, requestId);
    }

    protected int requestCount() {
        return jdbc.queryForObject("SELECT count(*) FROM assistance_request", Integer.class);
    }

    protected int ledgerCount(String requestId, String type) {
        return jdbc.queryForObject("SELECT count(*) FROM fund_ledger WHERE request_id = ?::uuid AND entry_type = ?",
                Integer.class, requestId, type);
    }

    /** One tool result as the client sees it. */
    public record Result(boolean isError, JsonNode body) {

        public JsonNode ok() {
            assertThat(isError).as("expected success but got %s", body).isFalse();
            return body;
        }

        /** The error code, or "OK". */
        public String code() {
            return isError ? body.at("/error/code").asText() : "OK";
        }

        public String detail(String name) {
            return body.at("/error/details/" + name).asText();
        }
    }
}
