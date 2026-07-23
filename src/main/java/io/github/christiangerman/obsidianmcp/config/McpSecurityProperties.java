package io.github.christiangerman.obsidianmcp.config;

import java.net.URI;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("obsidian-mcp.security")
public record McpSecurityProperties(
        URI resourceUri,
        URI resourceMetadataUri,
        URI authorizationServer,
        List<String> scopesSupported) {

    public McpSecurityProperties {
        scopesSupported = scopesSupported == null ? List.of() : List.copyOf(scopesSupported);
    }
}
