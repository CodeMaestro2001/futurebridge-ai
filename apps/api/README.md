# FutureBridge API

Spring Boot 4.2 / Java 21 backend for FutureBridge AI.

## Service integration

`GET /api/v1/system/status` performs bounded, real dependency checks against:

- `futurebridge_app` through Spring JDBC, HikariCP, and the `futurebridge_api` role;
- FastAPI `/ready` through Spring `RestClient`;
- the knowledge database indirectly through FastAPI's typed readiness contract.

HTTP 200 means every required dependency was verified. HTTP 503 is sanitized and uses `DOWN` or `UNKNOWN` without returning topology, credentials, stack traces, or raw exceptions.

Actuator liveness stays dependency-independent. Actuator readiness includes the datasource health contributor.

## Configuration

| Variable | Local default | Docker value |
|---|---|---|
| `DB_HOST` | `localhost` | `postgres` |
| `DB_PORT` | `5432` or local override | `5432` |
| `DB_NAME` | `futurebridge_app` | From `.env` |
| `DB_USERNAME` | `futurebridge_api` | From `.env` |
| `DB_PASSWORD` | Empty; must be supplied | Service-specific secret |
| `AI_SERVICE_URL` | `http://localhost:8000` | `http://ai-service:8000` |

Pool and timeout defaults are defined in `application.properties`. PostgreSQL bootstrap administrator credentials must never be supplied to this service.

## Tests

```bash
./mvnw clean verify
```

The suite covers database identity/connectivity logic, AI success, timeout, HTTP failure, malformed responses, aggregate status, status codes, and error sanitization. The context test does not require a live database.

No JPA entities or automatic schema generation are enabled. Introduce Flyway before persistent application tables are implemented.
