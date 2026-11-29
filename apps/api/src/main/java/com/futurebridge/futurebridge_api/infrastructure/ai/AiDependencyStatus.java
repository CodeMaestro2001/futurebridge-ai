package com.futurebridge.futurebridge_api.infrastructure.ai;

import com.futurebridge.futurebridge_api.system.DependencyStatus;

public record AiDependencyStatus(DependencyStatus aiService, DependencyStatus knowledgeDatabase) {

    public static AiDependencyStatus up() {
        return new AiDependencyStatus(DependencyStatus.UP, DependencyStatus.UP);
    }

    public static AiDependencyStatus knowledgeDatabaseDown() {
        return new AiDependencyStatus(DependencyStatus.UP, DependencyStatus.DOWN);
    }

    public static AiDependencyStatus unavailable() {
        return new AiDependencyStatus(DependencyStatus.DOWN, DependencyStatus.UNKNOWN);
    }
}
