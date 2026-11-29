# FutureBridge Web

Next.js server-rendered frontend for FutureBridge AI.

## Development system status

When `APP_ENV=development`:

- `GET /api/system/status` calls the backend server-to-server using `API_INTERNAL_URL`.
- `/system-status` displays live frontend, backend, AI, application database, and knowledge database states with loading, failure, last-success, and refresh behavior.

The backend URL is server-only and is never placed in a `NEXT_PUBLIC_*` variable. Requests use a bounded timeout, disable response caching, validate the response contract, and sanitize connection, timeout, HTTP, and malformed-response failures. No request parameter can override the upstream URL.

Both diagnostic routes return 404 outside the development environment. `/api/health` remains the independent frontend liveness endpoint.

## Commands

```bash
npm test
npm run lint
npm run typecheck
npm run build
npm run dev
```

The lightweight Node test suite covers successful and HTTP 503 responses, timeouts, malformed payloads, and unexpected HTTP failures.
