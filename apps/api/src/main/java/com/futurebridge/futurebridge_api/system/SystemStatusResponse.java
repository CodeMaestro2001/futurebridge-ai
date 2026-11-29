package com.futurebridge.futurebridge_api.system;

import java.time.Instant;

public record SystemStatusResponse(String status, Services services, Instant checkedAt) {

    public record Services(
            DependencyStatus api,
            DependencyStatus applicationDatabase,
            DependencyStatus aiService,
            DependencyStatus knowledgeDatabase) {
    }
}
