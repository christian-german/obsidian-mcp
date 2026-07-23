package io.github.christiangerman.obsidianmcp.security;

import java.util.List;

import io.github.christiangerman.obsidianmcp.config.McpSecurityProperties;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ProtectedResourceMetadataController {

    private final McpSecurityProperties properties;

    public ProtectedResourceMetadataController(McpSecurityProperties properties) {
        this.properties = properties;
    }

    @GetMapping("/.well-known/oauth-protected-resource/mcp")
    public ResponseEntity<ProtectedResourceMetadata> metadata() {
        var metadata = new ProtectedResourceMetadata(
                properties.resourceUri(),
                List.of(properties.authorizationServer()),
                List.of("header"),
                properties.scopesSupported());

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(metadata);
    }
}
