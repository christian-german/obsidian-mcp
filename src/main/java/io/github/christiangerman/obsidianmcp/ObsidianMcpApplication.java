package io.github.christiangerman.obsidianmcp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ObsidianMcpApplication {

    public static void main(String[] args) {
        SpringApplication.run(ObsidianMcpApplication.class, args);
    }
}
