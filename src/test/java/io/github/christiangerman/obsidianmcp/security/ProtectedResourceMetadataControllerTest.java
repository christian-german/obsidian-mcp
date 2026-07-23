package io.github.christiangerman.obsidianmcp.security;

import java.net.URI;
import java.util.List;

import io.github.christiangerman.obsidianmcp.config.McpSecurityProperties;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ProtectedResourceMetadataControllerTest {

    @Test
    void exposesRfc9728Metadata() {
        var properties = new McpSecurityProperties(
                URI.create("https://mcp.example.com/mcp"),
                URI.create("https://mcp.example.com/.well-known/oauth-protected-resource"),
                URI.create("https://login.example.com"),
                List.of("obsidian.read", "obsidian.write"));

        var response = new ProtectedResourceMetadataController(properties).metadata();

        assertThat(response.getBody()).isEqualTo(new ProtectedResourceMetadata(
                URI.create("https://mcp.example.com/mcp"),
                List.of(URI.create("https://login.example.com")),
                List.of("header"),
                List.of("obsidian.read", "obsidian.write")));
        assertThat(response.getHeaders().getCacheControl()).isEqualTo("no-store");
    }

    @Test
    void buildsMcpBearerChallenge() {
        var properties = new McpSecurityProperties(
                URI.create("https://mcp.example.com/mcp"),
                URI.create("https://mcp.example.com/.well-known/oauth-protected-resource"),
                URI.create("https://login.example.com"),
                List.of("obsidian.read", "obsidian.write"));

        assertThat(SecurityConfiguration.bearerChallenge(properties))
                .isEqualTo("Bearer resource_metadata=\"https://mcp.example.com/.well-known/"
                        + "oauth-protected-resource\", scope=\"obsidian.read obsidian.write\"");
    }
}
