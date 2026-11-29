package com.futurebridge.futurebridge_api.infrastructure.database;

import com.futurebridge.futurebridge_api.config.IntegrationProperties;
import com.futurebridge.futurebridge_api.system.DependencyStatus;
import java.util.Map;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class ApplicationDatabaseHealthService {

    private static final String IDENTITY_QUERY =
            "SELECT current_database() AS database_name, current_user AS database_user, 1 AS probe";

    private final JdbcTemplate jdbcTemplate;
    private final IntegrationProperties properties;

    public ApplicationDatabaseHealthService(JdbcTemplate jdbcTemplate, IntegrationProperties properties) {
        this.jdbcTemplate = jdbcTemplate;
        this.properties = properties;
    }

    public DependencyStatus check() {
        try {
            Map<String, Object> identity = jdbcTemplate.queryForMap(IDENTITY_QUERY);

            if (!Integer.valueOf(1).equals(identity.get("probe"))
                    || !properties.expectedDatabase().equals(identity.get("database_name"))
                    || !properties.expectedDatabaseUser().equals(identity.get("database_user"))) {
                return DependencyStatus.DOWN;
            }
            return DependencyStatus.UP;
        } catch (DataAccessException exception) {
            return DependencyStatus.DOWN;
        }
    }

}
