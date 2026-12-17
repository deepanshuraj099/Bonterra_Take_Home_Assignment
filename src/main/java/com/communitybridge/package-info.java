/**
 * Community Bridge: a headless MCP server for nonprofit emergency assistance funding.
 *
 * <p>A tool call flows in one direction:
 * <pre>
 * mcp  -&gt;  security  -&gt;  application  -&gt;  domain / persistence  -&gt;  PostgreSQL
 * </pre>
 * Start reading at {@link com.communitybridge.mcp.ToolExecutor} (the security boundary) and
 * {@link com.communitybridge.application.RequestService} (the approval rule).
 */
package com.communitybridge;
