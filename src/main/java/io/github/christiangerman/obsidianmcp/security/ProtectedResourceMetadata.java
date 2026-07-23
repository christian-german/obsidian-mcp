package io.github.christiangerman.obsidianmcp.security;

import java.net.URI;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ProtectedResourceMetadata(
        URI resource,
        @JsonProperty("authorization_servers") List<URI> authorizationServers,
        @JsonProperty("bearer_methods_supported") List<String> bearerMethodsSupported,
        @JsonProperty("scopes_supported") List<String> scopesSupported) {
}
