# Service-to-Service Integration Final Acceptance Report

**Project:** FutureBridge AI  
**Phase:** Sprint 00 - Engineering Foundation  
**Task:** Step 07 - Service-to-Service Integration  
**Validation date:** 2026-11-29 (Asia/Colombo)  
**Git branch:** `chore/service-integration`  
**Overall status:** **PASS WITH WARNINGS**  
**Readiness decision:** **READY for Sprint 00 - Step 08** (Step 08 was not started)

No secret values are included in this report. PostgreSQL, its named volume, and existing persistent data were not deleted or reset. The validated environment remains running.

## 1. Executive summary

Step 07 is complete. The web application now obtains a typed aggregate status from the Spring API, the Spring API validates its application database and calls the internal AI service, and the AI service validates its knowledge database and pgvector capability. All cross-service calls use Docker DNS and internal ports.

The implementation has bounded connection pools, explicit network and query timeouts, sanitized failure responses, separate liveness and readiness semantics, least-privilege database identities, and development-only diagnostic routes. Automated tests, image builds, Compose validation, live endpoints, real database sessions, role isolation, pgvector, non-root execution, and persistent-volume preservation were verified.

The final environment has four healthy containers with zero restarts. There are no blocking failures. Six non-blocking warnings and one intentionally untested destructive scenario are documented below.

## 2. Validated architecture

```text
Browser
  -> web:3000
     -> api:8080
        -> futurebridge_app as futurebridge_api
        -> ai-service:8000
           -> futurebridge_knowledge as futurebridge_ai
              -> pgvector
```

The browser does not call the internal AI service or PostgreSQL directly. The AI service is not published on a host port. Container-to-container requests use `api:8080`, `ai-service:8000`, and `postgres:5432` rather than host loopback addresses.

## 3. Implementation summary

### Web

- Added a typed server-side API client with response validation, a four-second abort timeout, and disabled response caching.
- Added a development-only `/api/system/status` proxy with sanitized error handling.
- Added a development-only `/system-status` diagnostic page showing each dependency, loading/failure states, last successful refresh, and manual refresh.
- Added Node tests and made tests, linting, type checking, and the production build part of the image build.

### Spring API

- Added the PostgreSQL JDBC driver, Spring JDBC, Hikari pool configuration, and statement/network timeouts.
- Added a database readiness probe that validates the active database, active user, and a live query.
- Added a typed AI readiness client that distinguishes dependency degradation, HTTP failure, timeout, malformed data, and unexpected contracts.
- Added `/api/v1/system/status`, returning `200` only when all required dependencies are UP and `503` otherwise.
- Kept liveness process-focused and made readiness include database connectivity.

### AI service

- Added psycopg and psycopg-pool with a bounded pool and explicit connect/statement timeouts.
- Added lifespan-managed pool startup and cleanup.
- Added `/ready`, validating the active knowledge database/user, a live query, the pgvector extension, and a vector-distance operation.
- Kept `/health` independent of external dependencies.

### Compose and configuration

- Passed only service-specific database credentials to each application.
- Passed the AI internal URL only to the Spring API and the API internal URL only to the web service.
- Added dependency ordering on PostgreSQL health without changing or recreating its persistent volume.
- Documented safe example pool/timeout configuration without modifying the local `.env` file.

## 4. Files changed

The implementation changes are contained in:

- `docker-compose.yml`, `.env.example`, and the root `README.md`
- `apps/web`: Dockerfile, package metadata/lockfile, status client, proxy route, diagnostic page, tests, and README
- `apps/api`: Maven metadata, application configuration, HTTP/database configuration, AI and database infrastructure, aggregate status API, tests, and README
- `apps/ai-service`: dependencies, database infrastructure, application lifecycle, health/readiness API, tests, and README
- this acceptance report

No local secret file is tracked. The real `.env` remains ignored.

## 5. Dependency changes

| Service | Added dependency | Purpose |
|---|---|---|
| Web | `tsx` 4.23.15 | Execute TypeScript Node tests |
| API | Spring JDBC starter | JDBC integration and managed pooling |
| API | PostgreSQL driver | PostgreSQL runtime connectivity |
| AI | `psycopg[binary]` 3.3.9 | PostgreSQL client |
| AI | `psycopg-pool` 3.3.3 | Bounded connection pooling |

Lockfiles and pinned Python requirements were updated through their package managers. No package installation was performed manually inside a running application container.

## 6. API contracts

### Spring aggregate status

`GET /api/v1/system/status`

- Returns `200` when the API database, AI service, AI knowledge database, and pgvector are all UP.
- Returns `503` when a required dependency is unavailable or its contract cannot be trusted.
- Returns stable component statuses without exception text, credentials, SQL, host internals, or stack traces.

### AI readiness

`GET /ready`

- Returns `200` with `knowledgeDatabase=UP` and `pgvector=UP` when all readiness checks pass.
- Returns `503` with sanitized component states when the knowledge store is unavailable or invalid.

### Liveness

- Web `/api/health`, API `/actuator/health/liveness`, and AI `/health` remain process-level checks.
- API `/actuator/health/readiness` includes its required database dependency.

## 7. Database validation

Live database sessions proved that each application used the intended identity and database:

| Application | Database role | Active database | Result |
|---|---|---|---|
| Spring API | `futurebridge_api` | `futurebridge_app` | PASS |
| AI service | `futurebridge_ai` | `futurebridge_knowledge` | PASS |

Privilege checks returned `t|f|t|f`:

- API role can connect to `futurebridge_app` and cannot connect to `futurebridge_knowledge`.
- AI role can connect to `futurebridge_knowledge` and cannot connect to `futurebridge_app`.
- Neither application role is superuser, database creator, or role creator.
- pgvector version `0.8.7` was present and the vector-distance result was `1`.

## 8. Service communication validation

| Path | Mechanism | Result |
|---|---|---|
| Web -> API | `api:8080` via Docker DNS | PASS |
| API -> PostgreSQL | `postgres:5432`, application role/database | PASS |
| API -> AI | `ai-service:8000` via Docker DNS | PASS |
| AI -> PostgreSQL | `postgres:5432`, knowledge role/database | PASS |
| AI -> pgvector | SQL extension and vector operation | PASS |

The live aggregate response reported every component UP.

## 9. Automated verification

| Suite | Passed | Failed | Skipped | Result |
|---|---:|---:|---:|---|
| Spring API | 14 | 0 | 0 | PASS |
| AI service | 9 | 0 | 0 | PASS |
| Web | 5 | 0 | 0 | PASS |
| **Total** | **28** | **0** | **0** | **PASS** |

Additional build gates passed:

- Web ESLint, TypeScript checking, and Next.js production build
- Spring executable JAR build
- AI dependency installation and image build
- `docker compose config --quiet`
- Full `docker compose build`
- Repository whitespace validation with `git diff --check`

## 10. Live end-to-end validation

| Endpoint | Expected | Observed | Result |
|---|---:|---:|---|
| `http://127.0.0.1:3000/api/health` | 200 | 200 | PASS |
| `http://127.0.0.1:3000/api/system/status` | 200 | 200 | PASS |
| `http://127.0.0.1:3000/system-status` | 200 | 200 | PASS |
| `http://127.0.0.1:8080/api/v1/system/status` | 200 | 200 | PASS |
| `http://127.0.0.1:8080/actuator/health/liveness` | 200 | 200 | PASS |
| `http://127.0.0.1:8080/actuator/health/readiness` | 200 | 200 | PASS |
| Internal AI `/health` | 200 | 200 | PASS |
| Internal AI `/ready` | 200 | 200 | PASS |

All four Compose services were running and healthy with zero restarts. Recent logs contained no unexpected error, fatal, traceback, unhealthy, or exception event.

## 11. Failure handling

Automated tests cover database errors, pgvector errors, timeouts, non-success HTTP responses, malformed payloads, unexpected contracts, sanitized `503` responses, and pool cleanup. A valid AI `503` is represented as dependency degradation; transport or contract failure marks the AI dependency unavailable.

A destructive live PostgreSQL outage was not injected because the acceptance constraints require preserving the shared database and leaving the successfully validated environment running. This is the sole NOT TESTED item. The equivalent application behavior is covered by controlled automated tests.

## 12. Security and secret isolation

- No real `.env` file is tracked; `.env` is ignored by repository policy.
- No private-key material was found in the repository scan.
- Bootstrap administrator credentials are not injected into application containers.
- Each application receives only its own database credentials and the internal URL it requires.
- Application containers run as non-root users (`nextjs`, `spring`, and `app`).
- The AI service has no published host port.
- Error payloads and logs do not expose credentials or raw exceptions.

## 13. Data preservation

- The pre-existing PostgreSQL container was not recreated during the final application rollout.
- The named `futurebridge_postgres_data` volume remains mounted read-write at the PostgreSQL data path.
- The initialization directory remains a read-only bind mount.
- No volume deletion, database reset, schema drop, data truncation, or destructive migration was performed.

## 14. Warnings and limitations

1. **Disk headroom:** drive D had approximately 1.26 GB free after validation. Future image builds may require cleanup or additional capacity.
2. **Production authentication:** internal service requests rely on network isolation and do not yet use workload identity or request authentication.
3. **Production controls:** TLS, managed secrets, centralized monitoring, alerting, and a formal migration runner remain production-hardening work.
4. **Image reproducibility:** base images use mutable tags rather than immutable digest pins.
5. **Toolchain warnings:** the build reports upstream Starlette/httpx, Mockito dynamic-agent, and ESLint deprecation warnings; all required tests and builds pass.
6. **Build infrastructure:** one transient Docker BuildKit EOF occurred during an initial web build. The engine remained healthy and the unchanged retry passed.

## 15. Acceptance criteria

| Status | Count |
|---|---:|
| PASS | 45 |
| FAIL | 0 |
| WARNING | 6 |
| SKIPPED | 0 |
| NOT TESTED | 1 |
| **Total** | **52** |

The 45 passing checks cover configuration validity, dependency resolution, all automated tests, all three production builds, container health, public and internal endpoints, typed contracts, service discovery, database identity, database isolation, pgvector, pooling, timeouts, liveness/readiness separation, non-root execution, secret isolation, documentation, and persistent-data preservation.

The six warnings correspond exactly to Section 14. The one NOT TESTED check is destructive live outage injection described in Section 11. There are no failed, skipped, or blocking checks.

## 16. Final decision

Sprint 00 Step 07 is accepted with non-blocking warnings. The service-to-service integration is implemented, tested, documented, and running successfully.

**Final decision: READY for Sprint 00 - Step 08.**

Step 08 was not started during this work.
