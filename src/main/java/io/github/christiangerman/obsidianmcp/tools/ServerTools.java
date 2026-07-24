package io.github.christiangerman.obsidianmcp.tools;

import java.time.Instant;
import java.util.Map;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.stereotype.Component;

@Component
public class ServerTools {

    @McpTool(
            name = "server_info",
            description = "Returns basic information about the obsidian-mcp server"
    )
    public Map<String, Object> serverInfo() {
        return Map.of(
                "name", "obsidian-mcp",
                "status", "ready",
                "timestamp", Instant.now().toString());
    }
}
