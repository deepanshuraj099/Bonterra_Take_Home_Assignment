package com.communitybridge.mcp;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/** Builds tool registrations from the schema files in resources/mcp, so the files are the contract clients see. */
@Component
public class ToolSpecs {

    private final ToolExecutor executor;
    private final ObjectMapper json;

    public ToolSpecs(ToolExecutor executor, ObjectMapper json) {
        this.executor = executor;
        this.json = json;
    }

    /**
     * Builds one tool from its schema files and handler.
     *
     * @param readOnly tells clients whether the tool changes anything
     */
    public SyncToolSpecification tool(String name, String description, boolean readOnly,
            Function<ToolArguments, Object> handler) {
        Map<String, Object> input = readSchema(name + ".input.json");
        Map<String, Object> output = readSchema(name + ".output.json");
        @SuppressWarnings("unchecked")
        Map<String, Object> properties = (Map<String, Object>) input.get("properties");
        @SuppressWarnings("unchecked")
        List<String> required = (List<String>) input.getOrDefault("required", List.of());
        McpSchema.JsonSchema inputSchema = new McpSchema.JsonSchema("object", properties, required, false, null, null);
        Tool tool = Tool.builder()
                .name(name)
                .description(description)
                .inputSchema(inputSchema)
                .outputSchema(output)
                .annotations(new McpSchema.ToolAnnotations(null, readOnly, false, readOnly, false, false))
                .build();
        return new SyncToolSpecification(tool,
                (exchange, arguments) -> executor.execute(name, handler, arguments));
    }

    private Map<String, Object> readSchema(String file) {
        try (InputStream in = new ClassPathResource("mcp/" + file).getInputStream()) {
            return json.readValue(in, new TypeReference<Map<String, Object>>() {
            });
        } catch (IOException e) {
            throw new IllegalStateException("Missing tool schema " + file, e);
        }
    }
}
