# FutureBridge AI Service

FastAPI service responsible for the future AI/RAG boundary and the knowledge database.

## Health contracts

- `GET /health` is lightweight liveness and does not query downstream dependencies.
- `GET /ready` authenticates to `futurebridge_knowledge` as `futurebridge_ai`, verifies `SELECT 1`, the active database/role, pgvector availability, and a vector distance operation.
- `/ready` returns HTTP 503 with a sanitized response when the required database or pgvector check fails.

## Database configuration

| Variable | Local default | Docker value |
|---|---|---|
| `DB_HOST` | `localhost` | `postgres` |
| `DB_PORT` | `5432` or local override | `5432` |
| `KNOWLEDGE_DB_NAME` | `futurebridge_knowledge` | From `.env` |
| `KNOWLEDGE_DB_USERNAME` | `futurebridge_ai` | From `.env` |
| `KNOWLEDGE_DB_PASSWORD` | Empty; must be supplied | Service-specific secret |

Psycopg 3 uses a bounded pool owned by the FastAPI lifespan. Connection and query timeouts are configurable, and the pool is closed during application shutdown.

## Tests

```bash
python -m pytest -q
```

Tests distinguish liveness from readiness, cover success and query/connection/vector failures, verify sanitized 503 responses, and confirm pool cleanup.

No persistent document or embedding tables exist. Add an AI-owned migration mechanism before introducing the knowledge schema. RAG, embedding, and LLM dependencies remain out of scope.
