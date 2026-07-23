package io.github.christiangerman.obsidianmcp.security;

import io.github.christiangerman.obsidianmcp.config.McpSecurityProperties;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;

@Configuration(proxyBeanMethods = false)
public class SecurityConfiguration {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            McpSecurityProperties properties) throws Exception {

        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(
                                "/.well-known/oauth-protected-resource",
                                "/.well-known/oauth-protected-resource/mcp",
                                "/actuator/health",
                                "/actuator/health/**")
                        .permitAll()
                        .anyRequest()
                        .authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(Customizer.withDefaults())
                        .protectedResourceMetadata(metadata -> metadata
                                .protectedResourceMetadataCustomizer(builder -> builder
                                        .resource(properties.resourceUri().toString())
                                        .resourceName("obsidian-mcp")
                                        .authorizationServer(
                                                properties.authorizationServer().toString())
                                        .scopes(scopes -> {
                                            scopes.clear();
                                            scopes.addAll(properties.scopesSupported());
                                        })
                                        .bearerMethods(methods -> {
                                            methods.clear();
                                            methods.add("header");
                                        })
                                        .tlsClientCertificateBoundAccessTokens(false)))
                        .authenticationEntryPoint(mcpAuthenticationEntryPoint(properties)))
                .build();
    }

    private AuthenticationEntryPoint mcpAuthenticationEntryPoint(
            McpSecurityProperties properties) {
        var delegate = new BearerTokenAuthenticationEntryPoint();

        return (request, response, exception) -> {
            delegate.commence(request, response, exception);
            if (response.getStatus() == HttpServletResponse.SC_UNAUTHORIZED) {
                response.setHeader(
                        "WWW-Authenticate",
                        bearerChallenge(properties));
            }
        };
    }

    static String bearerChallenge(McpSecurityProperties properties) {
        var challenge = new StringBuilder("Bearer resource_metadata=\"")
                .append(properties.resourceMetadataUri())
                .append('"');
        if (!properties.scopesSupported().isEmpty()) {
            challenge.append(", scope=\"")
                    .append(String.join(" ", properties.scopesSupported()))
                    .append('"');
        }
        return challenge.toString();
    }
}
