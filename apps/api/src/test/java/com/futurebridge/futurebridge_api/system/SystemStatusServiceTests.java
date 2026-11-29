package com.futurebridge.futurebridge_api.system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import com.futurebridge.futurebridge_api.infrastructure.ai.AiDependencyStatus;
import com.futurebridge.futurebridge_api.infrastructure.ai.AiServiceClient;
import com.futurebridge.futurebridge_api.infrastructure.database.ApplicationDatabaseHealthService;
import org.junit.jupiter.api.Test;

class SystemStatusServiceTests {

    private final ApplicationDatabaseHealthService database = mock(ApplicationDatabaseHealthService.class);
    private final AiServiceClient ai = mock(AiServiceClient.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-29T10:00:00Z"), ZoneOffset.UTC);
    private final SystemStatusService service = new SystemStatusService(database, ai, clock);

    @Test
    void aggregatesVerifiedDependenciesAsUp() {
        when(database.check()).thenReturn(DependencyStatus.UP);
        when(ai.checkReadiness()).thenReturn(AiDependencyStatus.up());

        SystemStatusResponse response = service.check();

        assertThat(response.status()).isEqualTo("UP");
        assertThat(response.services().api()).isEqualTo(DependencyStatus.UP);
        assertThat(response.services().applicationDatabase()).isEqualTo(DependencyStatus.UP);
        assertThat(response.services().aiService()).isEqualTo(DependencyStatus.UP);
        assertThat(response.services().knowledgeDatabase()).isEqualTo(DependencyStatus.UP);
        assertThat(response.checkedAt()).isEqualTo(Instant.parse("2026-11-29T10:00:00Z"));
    }

    @Test
    void reportsUnknownKnowledgeStatusWhenAiCannotBeReached() {
        when(database.check()).thenReturn(DependencyStatus.UP);
        when(ai.checkReadiness()).thenReturn(AiDependencyStatus.unavailable());

        SystemStatusResponse response = service.check();

        assertThat(response.status()).isEqualTo("DOWN");
        assertThat(response.services().aiService()).isEqualTo(DependencyStatus.DOWN);
        assertThat(response.services().knowledgeDatabase()).isEqualTo(DependencyStatus.UNKNOWN);
    }
}
