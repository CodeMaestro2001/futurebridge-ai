package com.futurebridge.futurebridge_api.system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class SystemStatusControllerTests {

    private final SystemStatusService service = mock(SystemStatusService.class);
    private final SystemStatusController controller = new SystemStatusController(service);

    @Test
    void returnsHttp200WhenEveryRequiredDependencyIsUp() {
        when(service.check()).thenReturn(response("UP", DependencyStatus.UP));

        ResponseEntity<SystemStatusResponse> result = controller.status();

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody().status()).isEqualTo("UP");
    }

    @Test
    void returnsSanitizedHttp503WhenDependencyIsDown() {
        when(service.check()).thenReturn(response("DOWN", DependencyStatus.DOWN));

        ResponseEntity<SystemStatusResponse> result = controller.status();

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(result.getBody().toString()).doesNotContain("password", "jdbc", "exception");
    }

    private SystemStatusResponse response(String status, DependencyStatus databaseStatus) {
        return new SystemStatusResponse(
                status,
                new SystemStatusResponse.Services(
                        DependencyStatus.UP,
                        databaseStatus,
                        DependencyStatus.UP,
                        DependencyStatus.UP),
                Instant.parse("2026-11-29T10:00:00Z"));
    }
}
