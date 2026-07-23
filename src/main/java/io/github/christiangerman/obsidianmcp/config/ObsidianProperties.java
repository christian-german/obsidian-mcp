package io.github.christiangerman.obsidianmcp.config;

import java.nio.file.Path;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("obsidian-mcp")
public record ObsidianProperties(Path vault) {
}
