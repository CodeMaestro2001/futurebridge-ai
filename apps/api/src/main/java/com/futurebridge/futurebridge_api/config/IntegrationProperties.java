package com.futurebridge.futurebridge_api.config;

import java.net.URI;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "futurebridge.integration")
public record IntegrationProperties(
        String expectedDatabase,
        String expectedDatabaseUser,
        URI aiServiceBaseUrl,
        Duration aiConnectTimeout,
        Duration aiReadTimeout) {
}
