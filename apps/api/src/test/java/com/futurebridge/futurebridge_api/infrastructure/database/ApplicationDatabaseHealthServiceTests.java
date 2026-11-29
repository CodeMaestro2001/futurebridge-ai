package com.futurebridge.futurebridge_api.infrastructure.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.time.Duration;
import java.util.Map;

import com.futurebridge.futurebridge_api.config.IntegrationProperties;
import com.futurebridge.futurebridge_api.system.DependencyStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

class ApplicationDatabaseHealthServiceTests {

    @Mock
    private JdbcTemplate jdbcTemplate;

    private ApplicationDatabaseHealthService service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        IntegrationProperties properties = new IntegrationProperties(
                "futurebridge_app",
                "futurebridge_api",
                URI.create("http://ai-service:8000"),
                Duration.ofSeconds(1),
                Duration.ofSeconds(1));
        service = new ApplicationDatabaseHealthService(jdbcTemplate, properties);
    }

    @Test
    void returnsUpForExpectedAuthenticatedDatabaseIdentity() {
        when(jdbcTemplate.queryForMap(org.mockito.ArgumentMatchers.anyString())).thenReturn(Map.of(
                "database_name", "futurebridge_app",
                "database_user", "futurebridge_api",
                "probe", 1));

        assertThat(service.check()).isEqualTo(DependencyStatus.UP);
    }

    @Test
    void returnsDownForUnexpectedDatabaseIdentity() {
        when(jdbcTemplate.queryForMap(org.mockito.ArgumentMatchers.anyString())).thenReturn(Map.of(
                "database_name", "postgres",
                "database_user", "futurebridge_admin",
                "probe", 1));

        assertThat(service.check()).isEqualTo(DependencyStatus.DOWN);
    }

    @Test
    void returnsDownWithoutExposingDatabaseFailure() {
        when(jdbcTemplate.queryForMap(org.mockito.ArgumentMatchers.anyString()))
                .thenThrow(new DataAccessResourceFailureException("sensitive internal detail"));

        assertThat(service.check()).isEqualTo(DependencyStatus.DOWN);
    }
}
