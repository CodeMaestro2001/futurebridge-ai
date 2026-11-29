# FutureBridge AI

AI-Powered Student Opportunity & Education Pathway Intelligence Platform.

## Overview

FutureBridge AI is an education intelligence platform designed to help Sri Lankan students discover educational pathways, scholarships, competitions, vocational qualifications, and career development opportunities.

The platform uses Retrieval-Augmented Generation (RAG) to provide reliable, evidence-based guidance grounded in trusted educational sources.

## Project Status

Early development — Engineering Foundation.

## Core Features

- Education pathway discovery
- Scholarship intelligence
- Student opportunity matching
- Eligibility assessment
- Personalized education roadmaps
- Source-grounded AI assistance
- Application and deadline management
- Multilingual support

## Architecture

The project follows a monorepo architecture consisting of three independently deployable applications.

| Application | Technology | Directory |
|---|---|---|
| Frontend | Next.js, TypeScript | apps/web |
| Backend | Java, Spring Boot | apps/api |
| AI Service | Python, FastAPI | apps/ai-service |

The proposed architecture uses a modular monolith backend, an independent RAG service, PostgreSQL, and pgvector.

The Step 07 development diagnostics path performs real application-level checks:

```text
Browser
  -> Next.js GET /api/system/status
  -> Spring Boot GET /api/v1/system/status
     -> futurebridge_app as futurebridge_api
     -> FastAPI GET /ready
        -> futurebridge_knowledge as futurebridge_ai
        -> pgvector distance operation
```

Container-to-container calls use Compose service names and internal ports. The browser never receives Docker-internal URLs or database credentials.

## Engineering Principles

- Clean architecture and modular design
- Privacy and security by design
- Evidence-based AI responses
- Automated testing
- Continuous integration and delivery
- Accessibility and multilingual support
- Maintainability and scalability

## Development

### Docker prerequisites

- Docker Desktop with the Linux container engine running
- Docker Compose v2 or later (`docker compose version`)
- Git
- Available localhost ports for the web application, API, and PostgreSQL
- At least 10 GB of free space on the drive that stores Docker Desktop data and build cache

Node.js, Java, Maven, and Python are not required on the host when the full environment is run with Docker. Docker Desktop should have enough memory and CPU available to build Next.js, Spring Boot, and FastAPI images concurrently.

### Environment configuration

Create the local environment file once and replace every required blank password with a strong, unique value:

```powershell
Copy-Item .env.example .env
```

On Bash-compatible shells:

```bash
cp .env.example .env
```

Never commit `.env`. The file is ignored by Git. Do not change credentials for an already initialized PostgreSQL volume unless the matching database roles are intentionally rotated; changing `.env` alone does not alter existing PostgreSQL credentials.

`DB_HOST` and `DB_PORT` describe access from applications running directly on the host. This Windows development machine uses `DB_PORT=5434` because host port 5432 is unavailable. Containers must use the Compose service name `postgres` and internal port `5432`; they must not use `localhost:5434` for container-to-container traffic.

Spring Boot uses only `DB_NAME`, `DB_USERNAME`, and `DB_PASSWORD`. FastAPI uses only `KNOWLEDGE_DB_NAME`, `KNOWLEDGE_DB_USERNAME`, and `KNOWLEDGE_DB_PASSWORD`. Neither application receives the PostgreSQL bootstrap administrator credentials. Pool sizes and bounded connection/query timeouts have documented defaults in `.env.example`.

### Start the complete environment

Build and start the frontend, API, AI service, and PostgreSQL:

```bash
docker compose up -d --build
```

The AI service is internal-only by default. To publish it on localhost for development testing, include the opt-in override:

```bash
docker compose -f docker-compose.yml -f docker-compose.ai-access.yml up -d --build
```

### URLs and ports

| Service | Host URL | Docker-network URL | Exposure |
|---|---|---|---|
| Web | `http://127.0.0.1:3000` | `http://web:3000` | Localhost |
| Web health | `http://127.0.0.1:3000/api/health` | `http://web:3000/api/health` | Localhost |
| API health | `http://127.0.0.1:8080/actuator/health` | `http://api:8080/actuator/health` | Localhost |
| API liveness | `http://127.0.0.1:8080/actuator/health/liveness` | `http://api:8080/actuator/health/liveness` | Localhost |
| API readiness | `http://127.0.0.1:8080/actuator/health/readiness` | `http://api:8080/actuator/health/readiness` | Localhost |
| AI health | Not published by default | `http://ai-service:8000/health` | Internal |
| AI readiness | Not published by default | `http://ai-service:8000/ready` | Internal |
| Backend system status | `http://127.0.0.1:8080/api/v1/system/status` | `http://api:8080/api/v1/system/status` | Localhost/internal |
| Frontend status proxy | `http://127.0.0.1:3000/api/system/status` | `http://web:3000/api/system/status` | Development only |
| System status page | `http://127.0.0.1:3000/system-status` | `http://web:3000/system-status` | Development only |
| PostgreSQL | `127.0.0.1:${DB_PORT}` | `postgres:5432` | Localhost/internal |

The displayed host ports use the values in `.env`; the defaults are web 3000, API 8080, optional AI 8000, and PostgreSQL 5432.

### Verify container health

```bash
docker compose ps
docker compose logs --tail 100 web api ai-service postgres
```

PowerShell host checks:

```powershell
Invoke-RestMethod http://127.0.0.1:3000/api/health
Invoke-RestMethod http://127.0.0.1:8080/actuator/health
Invoke-RestMethod http://127.0.0.1:8080/actuator/health/liveness
Invoke-RestMethod http://127.0.0.1:8080/actuator/health/readiness
```

Check the internal-only AI endpoint from the Docker network:

```bash
docker compose exec web node -e "fetch('http://ai-service:8000/health').then(r => r.text()).then(console.log)"
```

Verify the live end-to-end dependency chain:

```powershell
Invoke-RestMethod http://127.0.0.1:3000/api/system/status
Invoke-RestMethod http://127.0.0.1:8080/api/v1/system/status
```

The aggregate endpoints return HTTP 200 only when the application database, AI service, knowledge database, and pgvector check are all verified. A required dependency failure returns sanitized HTTP 503 data. Liveness remains independent of downstream availability. A dependency that cannot be independently determined is reported as `UNKNOWN`.

### Automated tests

Tests run inside their respective Docker image builds. They can also be run directly in suitable local toolchains:

```bash
cd apps/api && ./mvnw clean verify
cd apps/ai-service && python -m pytest -q
cd apps/web && npm test && npm run lint && npm run typecheck && npm run build
```

Spring and frontend downstream-failure tests use controlled test doubles. FastAPI readiness tests use a fake database adapter, while the final Compose verification exercises real authenticated database connections.

### Schema migration policy

No domain tables or automatic schema generation are enabled. Flyway must be introduced before the Spring-owned application schema receives persistent tables. The AI-owned knowledge schema must receive a separate, explicitly owned migration path before document or embedding tables are added. The bootstrap initialization script is not an application migration mechanism.

### Useful Docker commands

```bash
docker compose config --quiet
docker compose build
docker compose up -d
docker compose ps
docker compose logs -f api
docker compose restart api
```

### Troubleshooting

- If Docker reports a missing `dockerDesktopLinuxEngine` pipe, start or restart Docker Desktop and wait for the Linux engine to become ready.
- If BuildKit reports `read-only file system` or Docker Desktop cannot start, check free disk space first. Free sufficient host space and restart Docker Desktop; never delete the PostgreSQL volume as a disk-space workaround.
- If a host port cannot be bound, identify the existing listener before changing the matching value in `.env`. Do not terminate unrelated processes.
- On this Windows host PostgreSQL is intentionally published as `127.0.0.1:5434`; its container port remains 5432.
- If a service is unhealthy, inspect `docker compose ps` and `docker compose logs <service>` before recreating it.
- Validate environment interpolation without printing resolved secrets by running `docker compose config --quiet`.
- Existing PostgreSQL initialization scripts run only when the data directory is empty. Do not delete the volume to force them to rerun.

### Safe shutdown

Stop and remove application containers and the Compose network while retaining the named database volume:

```bash
docker compose down
```

Never use `docker compose down -v` for the existing development database. To stop containers without removing them, use `docker compose stop`.

### Known limitations

- The AI service has no RAG, LLM, or embedding pipeline dependencies at this stage.
- The system-status page and its frontend proxy are development diagnostics and return 404 when `APP_ENV` is not `development`.
- Live destructive dependency-failure injection is intentionally excluded from the shared database environment; controlled automated tests cover failure contracts.
- Service-to-service authentication is not implemented yet. Production requires workload authentication, TLS, private network policy, managed secrets, and monitoring.
- Local Docker Compose is a development environment and is not a production deployment model.
- Base image tags must be reviewed and pinned through the project's dependency-update process before production use.

## Project Management

- Jira — Project planning and issue tracking
- Confluence — Project documentation
- GitHub — Version control and code reviews

## License

No open-source license has been selected. All rights are reserved.
