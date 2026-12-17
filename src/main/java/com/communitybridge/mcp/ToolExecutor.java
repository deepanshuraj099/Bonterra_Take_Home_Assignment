package com.communitybridge.mcp;

import com.communitybridge.error.AppException;
import com.communitybridge.error.ErrorCode;
import com.communitybridge.security.CallerPrincipal;
import com.communitybridge.security.CallerResolver;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * The security boundary for every tool call: resolve the identity, set the security context on this thread,
 * run the handler, map every failure to the error envelope, and always clear the context.
 */
@Component
public class ToolExecutor {

    private static final Logger log = LoggerFactory.getLogger(ToolExecutor.class);

    private final CallerResolver callers;
    private final ObjectMapper json;

    public ToolExecutor(CallerResolver callers, ObjectMapper json) {
        this.callers = callers;
        this.json = json;
    }

    /**
     * Runs one tool call as the configured caller.
     *
     * <p>The context is set here, not at startup, because calls may run on other threads.
     *
     * @param toolName used only in the log
     * @param handler checks the arguments and calls a service
     * @param rawArguments untrusted input from the client
     * @return the result, or an error envelope with a stable code; never throws to the protocol layer
     */
    public CallToolResult execute(String toolName, Function<ToolArguments, Object> handler, Map<String, Object> rawArguments) {
        try {
            CallerPrincipal caller = callers.resolve();
            Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(caller, null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + caller.role().name())));
            SecurityContextHolder.getContext().setAuthentication(authentication);
            Object output = handler.apply(new ToolArguments(rawArguments));
            return success(output);
        } catch (AppException e) {
            return failure(e.code(), e.getMessage(), e.details());
        } catch (AccessDeniedException e) {
            return failure(ErrorCode.UNAUTHORIZED, "Your role may not perform this action.", Map.of());
        } catch (AuthenticationException e) {
            return failure(ErrorCode.UNAUTHENTICATED, "The configured identity could not be used.", Map.of());
        } catch (RuntimeException e) {
            if (isLockFailure(e)) {
                return failure(ErrorCode.CONCURRENT_MODIFICATION,
                        "Another change to this record is in progress. Retrying is safe.", Map.of());
            }
            String referenceId = UUID.randomUUID().toString();
            log.error("Internal error {} in tool {}", referenceId, toolName, e);
            return failure(ErrorCode.INTERNAL_ERROR, "An unexpected error occurred.", Map.of("referenceId", referenceId));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private CallToolResult success(Object output) {
        Map<String, Object> structured = json.convertValue(output, new TypeReference<LinkedHashMap<String, Object>>() {
        });
        return new CallToolResult(List.of(new TextContent(write(structured))), false, structured, null);
    }

    private CallToolResult failure(ErrorCode code, String message, Map<String, Object> details) {
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("code", code.name());
        error.put("message", message);
        error.put("details", details);
        return new CallToolResult(List.of(new TextContent(write(Map.of("error", error)))), true);
    }

    private String write(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("Could not write tool output", e);
        }
    }

    /** True for a lock timeout (55P03) or a deadlock (40P01), where a retry is safe. */
    static boolean isLockFailure(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof PessimisticLockingFailureException) {
                return true;
            }
            if (t instanceof SQLException sql && ("55P03".equals(sql.getSQLState()) || "40P01".equals(sql.getSQLState()))) {
                return true;
            }
            if (t.getCause() == t) {
                break;
            }
        }
        return false;
    }
}
