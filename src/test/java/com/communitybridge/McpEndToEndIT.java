package com.communitybridge;

import static org.assertj.core.api.Assertions.assertThat;

import com.communitybridge.support.TestDatabase;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.ServerParameters;
import io.modelcontextprotocol.client.transport.StdioClientTransport;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

/**
 * The packaged jar over real stdio, driven by the MCP SDK client. One server process per identity, as in real use.
 * No service is called directly. The tests run in order and print each call, so this class is also the demonstration.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class McpEndToEndIT {

    private static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    private static final String JAR = Path.of("target", "community-bridge.jar").toString();
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Map<String, McpSyncClient> CLIENTS = new LinkedHashMap<>();
    private static final Set<String> VALIDATED = new TreeSet<>();
    private static Map<String, Tool> tools;
    private static String requestId;

    @BeforeAll
    static void runSetup() throws Exception {
        ProcessBuilder setup = new ProcessBuilder(JAVA, "-jar", JAR, "--spring.profiles.active=setup").inheritIO();
        setup.environment().putAll(databaseSettings());
        Process process = setup.start();
        assertThat(process.waitFor(90, TimeUnit.SECONDS)).as("setup finished").isTrue();
        assertThat(process.exitValue()).as("setup exit code").isZero();
    }

    @AfterAll
    static void stopServers() {
        CLIENTS.values().forEach(McpSyncClient::closeGracefully);
    }

    @Test
    @Order(1)
    @DisplayName("TC-MCP-01 Initialize and discover exactly nine tools with input and output schemas")
    void discoversTools() {
        tools = client("cw_org_a").listTools().tools().stream().collect(Collectors.toMap(Tool::name, Function.identity()));
        System.err.println("DEMO tools: " + tools.keySet().stream().sorted().toList());
        assertThat(tools).containsOnlyKeys("lookup_participant", "lookup_fund", "create_assistance_request",
                "approve_assistance_request", "reject_assistance_request", "record_payment", "get_assistance_request",
                "list_assistance_requests", "get_funding_summary");
        assertThat(tools.values()).allSatisfy(tool -> {
            assertThat(tool.description()).isNotBlank();
            assertThat(tool.inputSchema().additionalProperties()).isFalse();
            assertThat(tool.outputSchema()).containsKey("properties");
        });
    }

    @Test
    @Order(2)
    @DisplayName("TC-MCP-02 Create, approve, pay and read back with three identities")
    void runsTheWorkflow() {
        ok("cw_org_a", "lookup_participant", Map.of());
        ok("cw_org_a", "lookup_fund", Map.of("fundId", "F-A-RENT"));
        JsonNode created = ok("cw_org_a", "create_assistance_request", Map.of("participantId", "P-A-001",
                "fundId", "F-A-RENT", "amount", "300.00", "purpose", "December rent", "idempotencyKey", "demo-key-0001"));
        requestId = created.at("/request/requestId").asText();
        assertThat(created.at("/request/status").asText()).isEqualTo("PENDING");

        JsonNode approved = ok("pm_org_a", "approve_assistance_request", Map.of("requestId", requestId));
        assertThat(approved.at("/fund/availableAmount").asText()).isEqualTo("9700.00");
        JsonNode paid = ok("finance_org_a", "record_payment", Map.of("requestId", requestId));
        assertThat(paid.at("/request/status").asText()).isEqualTo("PAID");

        assertPaidState("finance_org_a");
    }

    @Test
    @Order(3)
    @DisplayName("TC-MCP-03 Failures carry a stable code and no internals")
    void reportsFailures() {
        Map<String, Object> request = Map.of("requestId", requestId);
        assertThat(errorCode("finance_org_a", "record_payment", request)).isEqualTo("DUPLICATE_OPERATION");
        Map<String, Object> bad = new HashMap<>(Map.of("participantId", "P-A-001", "fundId", "F-A-RENT",
                "amount", "10.005", "purpose", "x", "idempotencyKey", "demo-key-0002"));
        assertThat(errorCode("cw_org_a", "create_assistance_request", bad)).isEqualTo("INVALID_INPUT");
        bad.put("amount", 300);
        assertThat(errorCode("cw_org_a", "create_assistance_request", bad)).isEqualTo("INVALID_INPUT");
        bad.put("amount", "300.00");
        bad.put("role", "PROGRAM_MANAGER");
        assertThat(errorCode("cw_org_a", "create_assistance_request", bad)).isEqualTo("INVALID_INPUT");
        bad.remove("role");
        bad.remove("amount");
        assertThat(errorCode("cw_org_a", "create_assistance_request", bad)).isEqualTo("INVALID_INPUT");
    }

    @Test
    @Order(4)
    @DisplayName("TC-MCP-04 Successful results of all nine tools match their output schemas")
    void resultsMatchSchemas() {
        // Seven tools already ran through ok(), which validates every result. These are the remaining ones.
        JsonNode second = ok("cw_org_a", "create_assistance_request", Map.of("participantId", "P-A-002",
                "fundId", "F-A-UTIL", "amount", "50", "purpose", "Electricity", "idempotencyKey", "demo-key-0003"));
        ok("pm_org_a", "reject_assistance_request", Map.of("requestId", second.at("/request/requestId").asText()));
        JsonNode list = ok("pm_org_a", "list_assistance_requests", Map.of("limit", 10));
        assertThat(list.get("requests")).hasSize(2);
        assertThat(VALIDATED).containsExactlyInAnyOrderElementsOf(tools.keySet());
    }

    @Test
    @Order(5)
    @DisplayName("TC-MCP-05 Wrong role, other nonprofit and no identity are refused over stdio")
    void refusesUntrustedCallers() {
        Map<String, Object> request = Map.of("requestId", requestId);
        assertThat(errorCode("cw_org_a", "approve_assistance_request", request)).isEqualTo("UNAUTHORIZED");
        assertThat(errorCode("pm_org_b", "get_assistance_request", request)).isEqualTo("NOT_FOUND");
        assertThat(errorCode("", "get_funding_summary", Map.of())).isEqualTo("UNAUTHENTICATED");
        assertThat(errorCode("nobody", "get_funding_summary", Map.of())).isEqualTo("UNAUTHENTICATED");
    }

    @Test
    @Order(6)
    @DisplayName("TC-DAT-05 Data survives a server restart and startup resets nothing")
    void survivesRestart() {
        CLIENTS.remove("finance_org_a").closeGracefully();
        assertPaidState("finance_org_a");
    }

    private static void assertPaidState(String identity) {
        JsonNode request = ok(identity, "get_assistance_request", Map.of("requestId", requestId)).get("request");
        assertThat(request.get("status").asText()).isEqualTo("PAID");
        assertThat(request.get("createdBy").asText()).isEqualTo("cw_org_a");
        assertThat(request.get("decidedBy").asText()).isEqualTo("pm_org_a");
        assertThat(request.get("paidBy").asText()).isEqualTo("finance_org_a");
        JsonNode totals = ok(identity, "get_funding_summary", Map.of("fundId", "F-A-RENT")).get("totals");
        assertThat(totals.get("committedAmount").asText()).isEqualTo("0.00");
        assertThat(totals.get("paidAmount").asText()).isEqualTo("300.00");
        assertThat(totals.get("availableAmount").asText()).isEqualTo("9700.00");
    }

    /** Calls a tool, requires success, and checks the result against the schema the server published. */
    private static JsonNode ok(String identity, String tool, Map<String, Object> arguments) {
        CallToolResult result = call(identity, tool, arguments);
        assertThat(result.isError()).as("%s: %s", tool, text(result)).isFalse();
        assertThat(result.structuredContent()).isNotNull();
        var validation = McpJsonDefaults.getSchemaValidator().validate(tools.get(tool).outputSchema(), result.structuredContent());
        assertThat(validation.valid()).as("%s: %s", tool, validation.errorMessage()).isTrue();
        VALIDATED.add(tool);
        JsonNode structured = JSON.valueToTree(result.structuredContent());
        assertThat(parse(text(result))).as("text and structured content agree").isEqualTo(structured);
        return structured;
    }

    private static String errorCode(String identity, String tool, Map<String, Object> arguments) {
        CallToolResult result = call(identity, tool, arguments);
        assertThat(result.isError()).as(text(result)).isTrue();
        assertThat(result.structuredContent()).isNull();
        assertThat(text(result)).doesNotContain("Exception", "SELECT", "INSERT", "com.communitybridge");
        return parse(text(result)).at("/error/code").asText();
    }

    private static CallToolResult call(String identity, String tool, Map<String, Object> arguments) {
        CallToolResult result = client(identity).callTool(new CallToolRequest(tool, arguments));
        System.err.printf("DEMO [%s] %s %s%n     -> %s%n", identity, tool, arguments, text(result));
        return result;
    }

    private static String text(CallToolResult result) {
        return ((TextContent) result.content().getFirst()).text();
    }

    private static JsonNode parse(String text) {
        try {
            return JSON.readTree(text);
        } catch (Exception e) {
            throw new AssertionError("Not JSON: " + text, e);
        }
    }

    /** Starts, once per identity, a server process that trusts this launcher identity. */
    private static McpSyncClient client(String identity) {
        return CLIENTS.computeIfAbsent(identity, id -> {
            Map<String, String> environment = new HashMap<>(databaseSettings());
            if (!id.isEmpty()) {
                environment.put("APP_FIXTURE_IDENTITY", id);
            }
            ServerParameters server = ServerParameters.builder(JAVA).args(List.of("-jar", JAR)).env(environment).build();
            McpSyncClient client = McpClient.sync(new StdioClientTransport(server, McpJsonDefaults.getMapper()))
                    .requestTimeout(Duration.ofSeconds(30)).initializationTimeout(Duration.ofSeconds(90)).build();
            client.initialize();
            return client;
        });
    }

    private static Map<String, String> databaseSettings() {
        return Map.of("DB_URL", TestDatabase.POSTGRES.getJdbcUrl(), "DB_USERNAME", TestDatabase.POSTGRES.getUsername(),
                "DB_PASSWORD", TestDatabase.POSTGRES.getPassword());
    }
}
