# Roster frontend

React, TypeScript, and Vite frontend for the roster management API.

## Requirements

- Node.js 20.19+ (or 22.12+)
- The Spring Boot backend running on `http://localhost:8081`
- MySQL configured for the backend; Flyway loads sample reference data

## Run locally

From this directory:

```powershell
npm ci
npm run dev
```

Open the URL Vite prints (normally `http://localhost:5173`). Requests to `/api`
are proxied to the backend at `http://localhost:8081`; see `vite.config.ts` if
the backend runs on a different port.

## Validate

```powershell
npm test
npm run build
```

The UI includes the dashboard, monthly roster, brand coverage, conflicts,
employee and process setup, pods, holidays, coverage overrides, and leave
management. Roster changes and reference-data forms save through the backend
API.
