# Smart Roster Management System

A Spring Boot REST API for generating and managing monthly employee rosters. It includes roster validation and publishing, leave-impact analysis, and CRUD endpoints for employee, team, process, holiday, and coverage reference data.

## Features

- Generate and view monthly rosters; validate, edit, and publish them.
- Add or remove cover assignments for a roster.
- Create, list, and update employee leave and see its impact on affected rosters.
- Read and manage employees, pods, brands, processes, employee assignments, holidays, and coverage overrides.
- Return consistent JSON error messages for common client errors.
- Seed a local database with sample records using Flyway migrations.

## Technology

- Java 17+
- Spring Boot 4.2
- Spring MVC, Spring Data JPA, Bean Validation
- MySQL 8+
- Flyway
- Maven Wrapper

## Prerequisites

Install a JDK (17 or later) and MySQL 8 or later. The Maven Wrapper is included, so a separate Maven installation is not required.

## Configure the database

Create the database in MySQL:

```sql
CREATE DATABASE roster_db;
```

By default, the application connects to `localhost:3306/roster_db` as `roster` with password `roster`. These are local development defaults only. Configure the connection for your environment with Spring Boot environment variables rather than committing credentials:

```powershell
$env:SPRING_DATASOURCE_URL = "jdbc:mysql://localhost:3306/roster_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
$env:SPRING_DATASOURCE_USERNAME = "roster"
$env:SPRING_DATASOURCE_PASSWORD = "your-local-password"
```

Make sure the MySQL user exists and has privileges on `roster_db`. On startup, Flyway creates the schema and loads the sample data. Hibernate validates the mapped entities against that schema.

## Run the application

From the project root in PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

The API listens on `http://localhost:8081`. The default CORS origins are `http://localhost:5173`, `http://127.0.0.1:5173`, and `http://localhost:3000`; configure `APP_CORS_ALLOWED_ORIGINS` when using a different frontend origin.

## Build and test

Run the complete test suite:

```powershell
.\mvnw.cmd clean test
```

Build the application JAR:

```powershell
.\mvnw.cmd package
```

Run the packaged application:

```powershell
java -jar target/roster-0.0.1-SNAPSHOT.jar
```

## Local Docker smoke test

The Compose setup runs the API and an isolated MySQL 8 database. On first
startup, Flyway creates the schema and loads the sample data. The database is
private to the Docker network, and the API is bound to localhost.

From the project root in PowerShell, copy the example environment file, replace
both placeholder passwords with local-only values, and start the services:

```powershell
Copy-Item .env.example .env
notepad .env
docker compose up --build
```

In another terminal, confirm the API responds:

```powershell
curl.exe -i http://localhost:8081/api/employees
```

Stop the containers with `docker compose down`. The named MySQL volume is kept
so the local database remains available for the next run. Do not use real
employee data or these local credentials in a public deployment.

## REST API

All endpoints are under `/api`. JSON request and response bodies use ISO dates (`YYYY-MM-DD`). Enum values are case-sensitive.

### Rosters

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/rosters/{year}/{month}/generate` | Generate a roster for a month |
| `GET` | `/api/rosters/{year}/{month}` | Get a roster by month |
| `GET` | `/api/rosters/{rosterId}/validation` | Validate a roster |
| `PUT` | `/api/rosters/{rosterId}/entries` | Edit an employee's roster entry |
| `POST` | `/api/rosters/{rosterId}/covers` | Add a cover assignment |
| `DELETE` | `/api/rosters/{rosterId}/covers/{coverId}` | Remove a cover assignment |
| `POST` | `/api/rosters/{rosterId}/publish` | Publish a roster |

Example entry update:

```json
{
  "employeeId": 1,
  "date": "2026-12-01",
  "status": "OFF"
}
```

Entry statuses are `WORK`, `OFF`, `LEAVE`, `HOLIDAY`, and `COMP_OFF`.

### Leave

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/leaves` | Create leave and return its roster impact |
| `GET` | `/api/leaves` | List leaves; optionally filter with `?employeeId={id}` |
| `PUT` | `/api/leaves/{leaveId}` | Update leave and return its roster impact |

Example leave request:

```json
{
  "employeeId": 1,
  "startDate": "2026-12-10",
  "endDate": "2026-12-12",
  "type": "LEAVE",
  "reason": "Personal leave"
}
```

Leave types are `LEAVE` and `COMP_OFF`. Impact responses report validation changes for affected months; creating or updating leave does not automatically regenerate or rewrite rosters.

### Reference data

| Resource | Read | Create | Update | Delete behavior |
|---|---|---|---|---|
| Employees | `GET /api/employees` | `POST /api/employees` | `PUT /api/employees/{employeeId}` | `DELETE /api/employees/{employeeId}` deactivates |
| Pods | `GET /api/pods` | `POST /api/pods` | `PUT /api/pods/{podId}` | `DELETE /api/pods/{podId}` |
| Brands | `GET /api/brands` | `POST /api/brands` | `PUT /api/brands/{brandId}` | `DELETE /api/brands/{brandId}` deactivates |
| Processes | `GET /api/processes` | `POST /api/processes` | `PUT /api/processes/{processId}` | `DELETE /api/processes/{processId}` |
| Assignments | — | `POST /api/assignments` | `PUT /api/assignments/{assignmentId}` | `DELETE /api/assignments/{assignmentId}` |
| Holidays | `GET /api/holidays` | `POST /api/holidays` | `PUT /api/holidays/{holidayId}` | `DELETE /api/holidays/{holidayId}` |
| Coverage overrides | `GET /api/coverage-overrides` | `POST /api/coverage-overrides` | `PUT /api/coverage-overrides/{overrideId}` | `DELETE /api/coverage-overrides/{overrideId}` |

Holiday and coverage-override lists accept optional `from` and `to` date query parameters, for example `/api/holidays?from=2026-01-01&to=2026-12-31`.

Employees and brands are deactivated rather than hard-deleted. Deletion of pods, processes, and assignments is guarded when related records still depend on them.

### Example requests

Fetch employees:

```powershell
Invoke-RestMethod http://localhost:8081/api/employees
```

Generate a roster for December 2026:

```powershell
Invoke-RestMethod -Method Post http://localhost:8081/api/rosters/2026/12/generate
```

### Error responses

Errors use a JSON body with a `message` field:

```json
{
  "message": "Description of the error"
}
```

Common status codes are `400` for invalid requests, `404` when a requested record is not found, and `409` when an operation conflicts with the current state or related data.

## Project layout

```text
src/
  main/
    java/com/datastraw/roster/
      api/          REST controllers, DTOs, and exception handling
      entity/       JPA entities
      repository/   Spring Data repositories
      service/      Roster, leave, and reference-data workflows
      validation/   Roster validation
    resources/
      db/migration/ Flyway schema and seed-data migrations
  test/             Automated tests
```

## Deploy with Vercel and Render

The frontend can be deployed from the `frontend` directory to Vercel. Set its
build command to `npm run build`, output directory to `dist`, and configure
`VITE_API_BASE_URL` to the Render API URL ending in `/api`, for example
`https://roster-api.example.onrender.com/api`. `frontend/vercel.json` enables
direct navigation to client-side routes.

The backend has a Dockerfile and Render Blueprint in the repository root.
Configure `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and
`SPRING_DATASOURCE_PASSWORD` in Render with credentials for an external managed
MySQL database. Set `APP_CORS_ALLOWED_ORIGINS` to the exact HTTPS Vercel
production origin. Render supplies `PORT`; Spring Boot uses it automatically.

On its first connection, Flyway creates the schema and loads the repository's
sample records. The API currently has no authentication: use only demo data and
do not expose real employee information until access control is implemented.
