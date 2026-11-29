package com.futurebridge.futurebridge_api.system;

import java.time.Clock;
import java.time.Instant;

import com.futurebridge.futurebridge_api.infrastructure.ai.AiDependencyStatus;
import com.futurebridge.futurebridge_api.infrastructure.ai.AiServiceClient;
import com.futurebridge.futurebridge_api.infrastructure.database.ApplicationDatabaseHealthService;
import org.springframework.stereotype.Service;

@Service
public class SystemStatusService {

    private final ApplicationDatabaseHealthService databaseHealthService;
    private final AiServiceClient aiServiceClient;
    private final Clock clock;

    public SystemStatusService(
            ApplicationDatabaseHealthService databaseHealthService,
            AiServiceClient aiServiceClient,
            Clock clock) {
        this.databaseHealthService = databaseHealthService;
        this.aiServiceClient = aiServiceClient;
        this.clock = clock;
    }

    public SystemStatusResponse check() {
        DependencyStatus applicationDatabase = databaseHealthService.check();
        AiDependencyStatus ai = aiServiceClient.checkReadiness();
        boolean allDependenciesUp = applicationDatabase == DependencyStatus.UP
                && ai.aiService() == DependencyStatus.UP
                && ai.knowledgeDatabase() == DependencyStatus.UP;

        return new SystemStatusResponse(
                allDependenciesUp ? "UP" : "DOWN",
                new SystemStatusResponse.Services(
                        DependencyStatus.UP,
                        applicationDatabase,
                        ai.aiService(),
                        ai.knowledgeDatabase()),
                Instant.now(clock));
    }
}
