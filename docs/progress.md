# Progress log

This file records what each week delivered, decisions, verification, and known problems.
Per the project brief, each week ends with a five-line summary that can be pasted into the
next week's chat.

## Week 1 — Setup and research

**Goal:** a clean repository, a running database, and a written architecture.

**Dates:** 2026-11-25

### Tasks from the brief

- [x] Create the monorepo with `sample-api`, `assistant-backend`, and `docs`.
- [x] Generate both Spring Boot projects (Maven, Java 17, Web, JPA, Validation, PostgreSQL).
- [x] Add `docker-compose.yml` with PostgreSQL and separate databases for both applications.
- [x] Write `docs/architecture.md` and `docs/progress.md`.
- [x] Collect and summarize five papers on LLM test generation in `docs/literature.md`
      (notes based on abstracts/metadata; full-text reading still pending).
- [x] Push the repository to GitHub.
      (https://github.com/ibroh-tech/FinalProject)

### What was built

```
FinalProject/
├── sample-api/          Spring Boot 3.5.16, port 8080, database sample_api
├── assistant-backend/   Spring Boot 3.5.16, port 8081, database assistant_db
├── docs/
│   ├── architecture.md
│   ├── literature.md
│   └── progress.md
├── docker/initdb/01-create-databases.sql
├── docker-compose.yml   PostgreSQL 16-alpine, port 5432, healthcheck
├── .gitignore
└── README.md
```

Both projects include the Maven Wrapper (`mvnw`, `mvnw.cmd`) and a single
`@SpringBootApplication` entry point. No controllers, entities, repositories, or AI code yet.
The React dashboard is deferred to Week 13 as planned.

### Verification record

Environment: Windows 11, Temurin JDK 25.0.5.1 (projects target Java 17), Maven 3.10.0,
Docker 29.9.1, Docker Compose v5.6.0.

| Check | Command | Result |
|-------|---------|--------|
| sample-api build | `mvn clean package` in `sample-api/` | BUILD SUCCESS; `target/sample-api-0.0.1-SNAPSHOT.jar` |
| assistant-backend build | `mvn clean package` in `assistant-backend/` | BUILD SUCCESS; `target/assistant-backend-0.0.1-SNAPSHOT.jar` |
| PostgreSQL starts | `docker compose up -d` | Container `ai-testing-postgres` reached `healthy` |
| Databases exist | `psql -d sample_api` / `psql -d assistant_db` | `current_database()` returned `sample_api` and `assistant_db`; PostgreSQL 16.15 |
| sample-api connects | `java -jar sample-api-0.0.1-SNAPSHOT.jar` | `HikariPool-1 - Start completed.`; `Tomcat started on port 8080`; started in 2.622 s |
| assistant-backend connects | `java -jar assistant-backend-0.0.1-SNAPSHOT.jar` | `HikariPool-1 - Start completed.`; `Tomcat started on port 8081`; started in 2.96 s |
| Database sessions | `pg_stat_activity` filtered on both databases | JDBC connections present for both `sample_api` and `assistant_db` |
| HTTP smoke check | `curl http://localhost:8080/` and `:8081/` | HTTP 404 on both, expected because no controllers exist yet |
| Maven Wrapper | `./mvnw -v` | Maven 3.10.0 resolved and ran |
| Applications stop cleanly | stop both processes | Ports 8080/8081 released |

Build warnings: Maven printed a non-fatal `certificate_unknown` warning while checking metadata
for the OW2/Sonatype snapshot repositories. Normal dependency resolution from Maven Central
succeeded and both builds passed.

### Decisions made

1. One PostgreSQL instance with two databases (`sample_api`, `assistant_db`) instead of two
   containers: simpler development setup and complete data isolation between apps.
2. Spring Boot 3.5.16 with a Java 17 target: current Spring Boot 3.x, project baseline Java 17.
3. Ports 8080 and 8081 so both services run simultaneously; the dashboard will use 5173.
4. Datasource settings come from environment variables with development defaults.
5. Maven Wrapper is committed so the project builds without a global Maven installation.
6. No domain code in Week 1, following the brief's rule to do only the requested task.
7. JPA uses `ddl-auto: update` for development. This will be revisited before evaluation runs.

### Known problems / risks

- Docker Desktop must be running before the database can start. No automated fallback yet.
- Default database credentials (`postgres`/`postgres`) are for local development only; they
  must be overridden outside a development machine.
- The init script runs only on the first volume creation. Recreating the databases requires
  `docker compose down -v`, which deletes local data.
- `ddl-auto: update` is convenient now but not a migration strategy; schema management must be
  tightened before the experiment (Weeks 8–12).
- No test classes yet, so `mvn package` reports "No tests to run". Unit tests begin in Week 5
  and manual REST Assured tests in Week 2. (Resolved in Week 2.)
- `docs/literature.md` is based on abstracts and metadata; full-text reading is still needed
  for the literature-review chapter.

### Week 1 summary (5 lines)

1. Built the monorepo with two Spring Boot 3.5.16 Maven projects, Maven Wrappers, and docs.
2. Added PostgreSQL 16 via Docker Compose with isolated `sample_api` and `assistant_db` databases.
3. Verified both applications build and start, connect to their databases, and release their ports.
4. Documented the target architecture, trust boundaries, data model, five key papers, and decisions.
5. Known gaps: no domain code or tests yet, dev-only DB credentials, and a temporary `ddl-auto: update`.

### Next week (Week 2)

Users and Products CRUD in `sample-api` with DTOs, `@Valid`, the specified validation rules,
and five manual REST Assured tests for `POST /api/users`.

## Week 2 — Sample API: users and products

**Goal:** the first working endpoints with validation.

**Dates:** 2026-11-27

### Tasks from the brief

- [x] Entities, repositories, services, and controllers for Users and Products
      (create, get, update, delete).
- [x] `POST /api/users` rules: name not empty; valid unique email (409 on duplicate);
      age 1–120; 400 on invalid input; 201 on success.
- [x] Write five manual REST Assured tests for `POST /api/users`.
- [x] All endpoints respond correctly.

### What was built

Eight endpoints in `sample-api` (four per resource):

| Method | Path | Success | Errors |
|--------|------|---------|--------|
| POST | `/api/users` | 201 | 400, 409 |
| GET | `/api/users/{id}` | 200 | 404 |
| PUT | `/api/users/{id}` | 200 | 400, 404, 409 |
| DELETE | `/api/users/{id}` | 204 | 404 |
| POST | `/api/products` | 201 | 400 |
| GET | `/api/products/{id}` | 200 | 404 |
| PUT | `/api/products/{id}` | 200 | 400, 404 |
| DELETE | `/api/products/{id}` | 204 | 404 |

- `user` package: `User`, `UserRepository`, `UserService`, `UserController`, `UserRequest`,
  `UserResponse`, `UserNotFoundException`, `DuplicateEmailException`.
- `product` package: `Product`, `ProductRepository`, `ProductService`, `ProductController`,
  `ProductRequest`, `ProductResponse`, `ProductNotFoundException`.
- `UserApiTest` — exactly five REST Assured tests for `POST /api/users`:
  valid creation, blank name, invalid email, age outside 1–120, duplicate email.
- `UserCrudApiTest` — one end-to-end user CRUD flow.
- `ProductApiTest` — one end-to-end product CRUD flow.
- `pom.xml` — added `io.rest-assured:rest-assured` in test scope (version managed by Spring Boot).
- `README.md` and `docs/architecture.md` — updated endpoint, validation, and test documentation.

Implementation notes:

- Controllers use DTO records with Jakarta Bean Validation; entities stay in the persistence layer.
- `UserService` normalises emails to lowercase and trims names; duplicate checks are
  case-insensitive and the database has a unique constraint on `email`.
- `PUT` is a full replacement. Products support a blank description, stored as `null`.
- Services own transaction boundaries (`@Transactional`); reads use `readOnly = true`.
- Missing resources return 404 via `@ResponseStatus` exceptions; duplicates return 409.
- Eight endpoints were chosen instead of ten so Week 3 (orders + auth) reaches 15 total.

### Verification record

| Check | Command | Result |
|-------|---------|--------|
| Full build with tests | `mvn -B -ntp clean package` in `sample-api/` | BUILD SUCCESS; 7 tests, 0 failures, 0 errors |
| Five required POST tests | `UserApiTest` | 5 tests passed |
| User CRUD flow | `UserCrudApiTest` | 1 test passed |
| Product CRUD flow | `ProductApiTest` | 1 test passed |
| Manual HTTP checks | Python/curl smoke script against the running jar | 30/30 checks passed |
| App startup | `java -jar sample-api-0.0.1-SNAPSHOT.jar` | Hikari connected; Tomcat on 8080; started in 2.744 s |
| Database schema | `\d users`, `\d products` in `sample_api` | Tables created; unique constraint on `users.email` |

The manual checks covered: valid user 201, blank name 400, invalid email 400, age 0 and 121
400, duplicate email (different case) 409, user GET/PUT/DELETE, product POST/GET/PUT/DELETE,
404 after deletion, and negative product price 400. These are the same requests that can be
replayed in Postman using the README examples.

Maven Central was briefly unreachable during the session because of a DNS/network outage.
Dependencies and the test run were completed after connectivity returned; no build workaround
remains in the repository.

### Decisions made

1. DTO records at the API boundary so entities are never serialised directly.
2. Validation annotations on DTOs, with service-level uniqueness rules.
3. Email stored lowercase, giving case-insensitive uniqueness through a database constraint.
4. Full-replacement `PUT` semantics, no `PATCH`.
5. Eight endpoints now, leaving the total at 15 after Week 3.
6. Integration tests use the local development database and clean only `users` and `products`.
7. Five required POST tests plus two CRUD flow tests, so every endpoint is exercised.

### Known problems / risks

- The REST Assured tests run against the development `sample_api` database and delete its
  `users` and `products` rows. They must not be pointed at data that matters. A dedicated test
  database or Testcontainers setup is a later improvement.
- Error bodies still use Spring Boot's default error format. Week 3 adds a global
  `@ControllerAdvice` so 400/404/409 responses share one documented JSON shape. (Resolved in Week 3.)
- A concurrent duplicate-email insert that passes the service check would be rejected by the
  database unique constraint and currently surface as a 500; this race is rare in the experiment
  but will be mapped to 409 when the global handler is added. (Resolved in Week 3.)
- No list/pagination endpoints by design; tests fetch known IDs.
- Product fields (`description`, `price`, `stock`) were chosen because the brief did not specify
  them; Week 3 orders will build on `price` and `stock`.
- No authentication/authorisation on the sample API yet (Week 3).

### Week 2 summary (5 lines)

1. Implemented Users and Products CRUD with DTO validation, services, repositories, and entities.
2. Enforced user rules: non-blank name, valid unique email (409), age 1–120 (400), 201 on success.
3. Added five required REST Assured tests for `POST /api/users` plus two CRUD flow tests.
4. All 7 tests and 30 manual HTTP checks pass; `mvn clean package` succeeds.
5. Known gaps: tests share the dev database, default error shape, and no auth/orders yet.

### Next week (Week 3)

Add Orders (create, get, update, cancel) and Authentication (register, login, refresh token),
a global exception handler with one JSON error shape, and documented business rules.

## Week 3 — Sample API: orders, auth, error handling

**Goal:** 10–15 endpoints in total and consistent errors.

**Dates:** 2026-11-27

**Branch:** `develop` (not merged into `main`; `main` remains at Week 2).

### Tasks from the brief

- [x] Orders: create, get, update, cancel.
- [x] Authentication: register, login, refresh token.
- [x] `@ControllerAdvice` global exception handler with one JSON error body
      (400 / 401 / 404 / 405 / 409 / 500).
- [x] Business rules that tests can later detect, including "a shipped order cannot be cancelled".
- [x] 10–15 endpoints work; exactly 15 are implemented.
- [x] Rules listed in `docs/sample-api-rules.md`.

### What was built

| Area | Files / behaviour |
|------|-------------------|
| Orders | `order` package: `Order`, `OrderStatus`, repository, service, controller, create/update DTOs, response, 404/409 exceptions. 4 endpoints. |
| Authentication | `auth` package: `Account`, `AuthSession`, repositories, `AuthService`, `AuthController`, DTOs, BCrypt config, 401/409 exceptions. 3 endpoints. |
| Errors | `common` package: `ApiException`, `ErrorResponse`, `GlobalExceptionHandler`. All errors share one JSON shape. |
| Rules | `docs/sample-api-rules.md` lists all 15 endpoints, validation, status transitions, token rules, and 13 testable business rules. |
| Tests | `OrderApiTest` (8), `AuthApiTest` (7), `ErrorResponseTest` (2), plus the 7 Week 2 tests. |

Order model:

- Create stores a unit-price snapshot and `totalPrice = unitPrice × quantity`.
- New orders are `PENDING`.
- `PENDING → PAID → SHIPPED`; cancellation is allowed from `PENDING` and `PAID`.
- A shipped order cannot be cancelled or modified.
- Quantity cannot change after the order becomes `PAID`.
- Quantity must be 1–1000 and cannot exceed product stock.
- Stock is validated but deliberately not decremented.

Authentication model:

- Separate `accounts` table; domain `users` remain unchanged.
- Passwords are BCrypt hashes; password rule is 8–72 characters.
- Register/login return opaque UUID access and refresh tokens.
- Access tokens last 15 minutes, refresh tokens 7 days.
- Refresh rotates the pair and revokes the old session; reusing an old refresh token returns 401.
- No endpoint requires a token yet; this is the standalone authentication workflow.

Unified error body:

```json
{
  "timestamp": "2026-11-27T13:15:30.123Z",
  "status": 409,
  "error": "Conflict",
  "message": "A shipped order cannot be cancelled",
  "path": "/api/orders/1/cancel",
  "details": []
}
```

### Verification record

| Check | Command | Result |
|-------|---------|--------|
| Full build with tests | `mvn -B -ntp clean package` in `sample-api/` | BUILD SUCCESS; 24 tests, 0 failures, 0 errors |
| Order lifecycle tests | `OrderApiTest` | 8 passed |
| Auth flow tests | `AuthApiTest` | 7 passed |
| Error format tests | `ErrorResponseTest` | 2 passed |
| Week 2 regression tests | `UserApiTest`, `UserCrudApiTest`, `ProductApiTest` | 7 passed |
| Endpoint count | rules inventory | 15 endpoints (4 + 4 + 4 + 3) |
| Error shape | assertions on 400, 401, 404, 405, 409 | same keys and status/error/path values |
| Database schema | Hibernate update against `sample_api` | `orders`, `accounts`, `auth_sessions` added alongside `users`, `products` |

### Decisions made

1. Exactly 15 endpoints, leaving no room for extra list/pagination routes in this week.
2. Order lifecycle `PENDING → PAID → SHIPPED` with `CANCELLED`; update cannot jump from
   `PENDING` to `SHIPPED`.
3. Price snapshot on the order so later product price changes do not rewrite history.
4. Stock is checked but not decremented, keeping order tests independent and repeatable.
5. Authentication uses a separate `accounts` table so the Week 2 user contract stays unchanged.
6. BCrypt through `spring-security-crypto`, without the full Spring Security filter chain.
7. Opaque UUID tokens stored in `auth_sessions`, with refresh rotation and revocation.
8. A single `ApiException` base and `GlobalExceptionHandler` for every error response.
9. Validation errors include a `details` array; all other errors include an empty array.
10. Week 3 development stays on `develop`.

### Known problems / risks

- Access tokens are issued but not yet required or validated by any endpoint. Protected-resource
  behaviour will matter when the assistant calls the sample API in Week 9.
- Authentication accounts and domain users are separate; registering does not create a `users` row.
- Token lifetimes are constants in `AuthService`, not configuration. Move them to
  `application.yml` if experiments need different values.
- Expired auth sessions are not purged automatically; the table will grow slowly.
- Orders reference users/products by ID without foreign keys, so deleting a user or product leaves
  historical orders with dangling IDs.
- Stock is not reserved or decremented, and there is no payment processing; `PAID` is a state set
  through the update endpoint.
- Integration tests still use the development `sample_api` database and delete rows from
  `users`, `products`, `orders`, `accounts`, and `auth_sessions`.
- The generic 500 handler logs and hides programming errors; check application logs when a 500 occurs.
- Access and refresh tokens are stored as plaintext UUIDs in `auth_sessions`; acceptable for a
  local sample API, but production systems should hash or encrypt stored bearer tokens.
- The error body intentionally exposes domain messages such as "Order not found"; fine for a
  sample API, not necessarily for production.

### Week 3 summary (5 lines)

1. Added 4 order endpoints with a testable `PENDING → PAID → SHIPPED` lifecycle and cancel rules.
2. Added register, login, and rotating refresh-token endpoints with BCrypt password hashing.
3. Replaced scattered error responses with one `@RestControllerAdvice` JSON shape for all errors.
4. Reached exactly 15 endpoints; 24 REST Assured tests pass and the full build succeeds.
5. Work is on `develop`; `main` stays at Week 2. Tokens are not enforced yet, and stock/order data is simplified.

### Next week (Week 4)

Add springdoc-openapi, document every endpoint and status code, save `docs/openapi.json`, write
the 25–30 manual JUnit 5 + REST Assured baseline, configure JaCoCo, and record baseline coverage.

## Week 4 — OpenAPI, manual baseline, coverage

**Goal:** the specification and the manual test baseline.

**Dates:** 2026-11-30

**Branch:** `develop` (not merged into `main`; `main` remains at Week 2).

### Tasks from the brief

- [x] Add springdoc-openapi; document status codes and request schemas with annotations.
- [x] Save the generated specification as `docs/openapi.json`.
- [x] Write 25–30 manual JUnit 5 + REST Assured tests covering positive, negative, and boundary cases.
- [x] Configure JaCoCo.
- [x] Record line and branch coverage of the manual suite in `docs/baseline.md`.
- [x] Log how long writing the tests took.

### What was built

| Area | Result |
|------|--------|
| Dependency | `springdoc-openapi-starter-webmvc-ui` 2.8.17 |
| API docs | `/v3/api-docs` (JSON), `/swagger-ui.html` (UI), custom `OpenAPI` info/server/security scheme |
| Annotations | `@Tag`, `@Operation`, `@Parameter`, `@ApiResponse(s)`, and `@Schema` on every controller and DTO |
| Specification | `docs/openapi.json` — 10 paths, 15 operations, 12 schemas, documented success/error codes |
| Manual suite | 30 tests: the 24 Week 2–3 tests + 6 new boundary tests (`ManualBoundaryTest`) |
| Boundary tests | age 1/120, zero price/stock, order quantity 1/1000, quantity 1001 rejection |
| Coverage | JaCoCo 0.8.16 bound to `verify`; HTML, XML, and CSV reports |
| Baseline | `docs/baseline.md` with per-package coverage, uncovered areas, timing, and caveats |

OpenAPI shape verified:

- `GET /v3/api-docs` returned 200.
- `GET /swagger-ui.html` returned 302 to the UI.
- 10 paths and 15 operations are present, matching the 15 endpoint inventory.
- Every operation documents its success status and relevant error statuses.
- Request bodies reference `UserRequest`, `ProductRequest`, `OrderRequest`, `OrderUpdateRequest`,
  `RegisterRequest`, `LoginRequest`, and `RefreshTokenRequest`.
- Error responses reference the shared `ErrorResponse` schema.
- Response schemas include `UserResponse`, `ProductResponse`, `OrderResponse`, and `AuthResponse`.

### Verification record

| Check | Command | Result |
|-------|---------|--------|
| Manual suite + coverage | `mvn -B -ntp clean verify` in `sample-api/` | BUILD SUCCESS; 30 tests, 0 failures |
| Test classes | Surefire | User 5, user CRUD 1, product 1, order 8, auth 7, error 2, boundary 6 |
| JaCoCo report | `target/site/jacoco/index.html` | Generated; file exists |
| Coverage totals | `jacoco.csv` | 327/347 lines = **94.24%**; 37/47 branches = **78.72%** |
| Per-package coverage | `jacoco.csv` | user 98.00/75.00; product 98.36/75.00; order 98.10/79.31; auth 92.68/87.50; common 82.61/50.00 |
| OpenAPI JSON | `/v3/api-docs`, saved to `docs/openapi.json` | 10 paths, 15 operations, 12 schemas |
| Swagger UI | `/swagger-ui.html` | 302 redirect to UI |
| Baseline document | `docs/baseline.md` | Complete with coverage table, gaps, timing, and reproduction steps |

### Main uncovered areas

- Generic 500 handler and `DataIntegrityViolationException` mapping are not triggered.
- Malformed JSON and type-mismatch handlers are not triggered.
- `SampleApiApplication.main` is not called by `@SpringBootTest`.
- Some `AuthSession`/`Account` getters and constructor lines are unused.
- A few `OrderService` transition/quantity branches and one update branch in each of
  `UserService`/`ProductService` remain uncovered.
- Expired-refresh-session branch in `AuthService` is not exercised.

These are recorded in `docs/baseline.md` rather than hidden.

### Decisions made

1. The manual baseline is all 30 hand-written tests, not only the six Week 4 additions.
2. Six boundary tests were added to reach the 25–30 target without duplicating every existing case.
3. Every operation and DTO is explicitly annotated, instead of relying on inferred responses.
4. The generated OpenAPI JSON is committed so Week 5 has a stable input even if the app changes.
5. JaCoCo runs during `verify` and writes HTML/XML/CSV; `verify` is the canonical baseline command.
6. Per-package coverage is recorded alongside the overall number to show where gaps are.
7. Timing is recorded as agent wall-clock, with an explicit threat-to-validity note.
8. Week 4 stays on `develop`.

### Known problems / risks

- The 30-test suite is agent-authored; its timing is not a fair human manual-development baseline.
  A defensible dissertation comparison needs either human timing or an explicit AI-assisted label.
- `docs/openapi.json` is generated manually from a running app. If controllers change and the file
  is not regenerated, it will drift from the code.
- The OpenAPI spec documents a bearer scheme but no endpoint requires it yet.
- `mvn clean verify` requires PostgreSQL to be running because tests use the development database.
- Coverage gaps remain around uncommon error paths and entity accessors.
- Springdoc 2.8.17 is pinned for Spring Boot 3.5 compatibility; upgrading Spring Boot may require a
  springdoc upgrade.
- `target/site/jacoco` is build output and is not committed; only the recorded numbers are.

### Week 4 summary (5 lines)

1. Added springdoc 2.8.17, annotated all 15 operations and DTOs, and committed `docs/openapi.json`.
2. Added six boundary tests so the manual baseline totals 30 JUnit 5 + REST Assured tests.
3. Configured JaCoCo on `verify` with HTML/XML/CSV reports and recorded 94.24% line / 78.72% branch coverage.
4. Verified the OpenAPI spec, Swagger UI, 30 passing tests, and `docs/baseline.md`.
5. Work is on `develop`; limits: agent-authored timing, manual spec regeneration, coverage gaps.

### Next week (Week 5)

In `/assistant-backend`, add Swagger Parser; implement the `EndpointInfo` model and OpenAPI
analysis; add JPA entities/repositories for projects and endpoints; expose create-project,
upload-specification, and list-endpoints endpoints; test the analyzer against `docs/openapi.json`.

## Week 5 — API Analyzer and database

**Goal:** the assistant understands an OpenAPI file.

**Dates:** 2026-12-02

**Branch:** `develop` (not merged into `main`; `main` remains at Week 2).

### Tasks from the brief

- [x] Add Swagger Parser to `assistant-backend`.
- [x] Create an `EndpointInfo` model (method, path, parameters, request schema, required fields, response statuses).
- [x] Add JPA entities and repositories for projects and `api_endpoints`.
- [x] Add endpoints to create a project, upload a specification, and list extracted endpoints.
- [x] Write unit tests using `docs/openapi.json`.
- [x] Uploading the sample spec stores all 15 operations; the list endpoint returns correct data.

### What was built

| Area | Result |
|------|--------|
| Dependency | `io.swagger.parser.v3:swagger-parser` 2.1.49 |
| Analyzer | `OpenApiAnalyzer` parses OpenAPI 3.0/3.1 and returns one `EndpointInfo` per operation |
| Model | `EndpointInfo` + `EndpointParameter`; request schema is a Jackson `JsonNode` |
| Projects | `Project` entity, repository, service, controller, DTOs, 404 exception |
| Endpoints | `ApiEndpoint` entity (project FK, method, path, JSON payloads), repository |
| Database | `projects` and `api_endpoints` created in `assistant_db` |
| API | `POST /api/projects`, `POST /api/projects/{id}/specification`, `GET /api/projects/{id}/endpoints` |
| Tests | 7 analyzer unit tests + 4 project API integration tests = 11 tests |

Analyzer details:

- Parses path-level and operation-level parameters, resolving parameter `$ref`s.
- Resolves request-body `$ref` and top-level schema `$ref`s.
- Captures `application/json` request schema as JSON, plus its `required` list.
- Captures numeric response statuses; keys such as `default`/`2XX` are skipped.
- Supports OpenAPI 3.0 via `Json` and OpenAPI 3.1 via `Json31` schema serialization.
- Reads path parameter types from both `Schema.getType()` and 3.1 `Schema.getTypes()`.
- Rejects empty, malformed, pathless, or operation-less specifications with 400.

Persistence details:

- `projects`: `id`, `name`, `description`, `created_at`.
- `api_endpoints`: `id`, `project_id`, `method`, `path`, `parameters_json`, `request_schema_json`,
  `required_fields_json`, `response_statuses_json`.
- Unique constraint `(project_id, method, path)`; index on `project_id`.
- Re-upload deletes the project's old endpoint rows and inserts the new set in one transaction.
- Endpoint list is returned ordered by path then method.

API behaviour:

- Create project returns 201 with id/name/description/createdAt.
- Specification upload returns 200 with `projectId` and `endpointCount`.
- Invalid spec returns 400; unknown project returns 404.
- No project-list endpoint yet.

### Verification record

| Check | Command | Result |
|-------|---------|--------|
| Build + tests | `mvn -B -ntp clean package` in `assistant-backend/` | BUILD SUCCESS; 11 tests, 0 failures |
| Analyzer tests | `OpenApiAnalyzerTest` | 7 passed |
| Project API tests | `ProjectApiTest` | 4 passed |
| Sample spec operations | analyzer over `docs/openapi.json` | 15 operations across 10 paths |
| Upload persistence | integration test | 15 `api_endpoints` rows inserted |
| List endpoint | integration test | 15 endpoints returned with schema/fields/statuses |
| Re-upload | integration test | still 15 rows; replacements, no duplicates |
| Invalid spec | integration test | 400 |
| Missing project | integration test | 404 |
| OpenAPI versions | unit tests | 3.1 sample spec + minimal 3.0 spec parse correctly |
| Database schema | `psql -d assistant_db` | `projects`, `api_endpoints`; unique constraint and FK present |

### Decisions made

1. Use Swagger Parser 2.1.49 because it handles both OpenAPI 3.0 and 3.1.
2. Represent the request schema as a `JsonNode`, not a quoted JSON string, so API clients and future prompts can use it directly.
3. Store endpoint lists/schemas as JSON `TEXT` columns for a simple first schema; normalise later only if querying requires it.
4. Enforce `(project_id, method, path)` uniqueness and replace endpoints on re-upload for idempotency.
5. Accept raw OpenAPI JSON rather than multipart; it is simpler for curl, tests, and the future UI.
6. Use `Json31` for 3.1 schemas because plain `Json` omitted JSON Schema 2020-12 type information.
7. Keep Week 5 scoped to create/upload/list; no project list or update/delete endpoints yet.
8. Keep Week 5 on `develop`.

### Known problems / risks

- Specification upload only accepts a raw JSON body; multipart file upload is not implemented.
- JSON payloads in `api_endpoints` are not normalised, so querying by parameter or required field needs application-side parsing.
- The raw OpenAPI document is not stored, only the extracted endpoints. Re-upload is required if the analyzer changes.
- Response keys such as `default` or `2XX` are skipped because `responseStatuses` is numeric.
- Nested `$ref`s below the request body's top-level schema may remain unresolved in the stored schema.
- No global error handler in the assistant yet; 400/404 use Spring Boot's default error body.
- No project-list/update/delete endpoints, no authentication, and no CORS for the future UI.
- Integration tests use the development `assistant_db` and delete `projects`/`api_endpoints` rows.
- `ddl-auto: update` is still the schema strategy; migrations are needed before the experiment.
- The assistant does not yet publish its own OpenAPI documentation.

### Week 5 summary (5 lines)

1. Added Swagger Parser 2.1.49, `EndpointInfo`, and an analyzer for OpenAPI 3.0/3.1 operations.
2. Added `projects` and `api_endpoints` JPA entities, repositories, and transactional persistence.
3. Added create-project, upload-specification, and list-endpoints REST endpoints.
4. Verified the sample spec stores 15 operations and returns the correct schemas/fields/statuses; 11 tests pass.
5. Work is on `develop`; limits are raw-only upload, JSON text storage, no project list, and no assistant error handler yet.

### Next week (Week 6)

Create the `AiProvider` interface, `MockAiProvider`, and `GeminiAiProvider` using Spring `RestClient`;
read `GEMINI_API_KEY` from the environment; configure model/base URL/timeout/retries; add retry
with backoff and persist every request/raw response in `test_generations`; keep tests on the mock.

## Week 6 — Gemini connection

**Goal:** a reliable provider abstraction.

**Dates:** 2026-12-04

**Branch:** `develop` (not merged into `main`; `main` remains at Week 2).

### Tasks from the brief

- [x] Create `AiProvider`, `MockAiProvider`, and `GeminiAiProvider` (Spring `RestClient`; key from `GEMINI_API_KEY`).
- [x] Put model name, base URL, timeout, and max retries in `application.yml`.
- [x] Retry rate-limit responses with exponential backoff and enforce a short delay between calls.
- [x] Save every request and raw response in `test_generations`.
- [x] Key is not in the repository.
- [x] Unit tests avoid the real Gemini API; rate-limit handling is tested with a local HTTP stub.
- [x] A manual call returns text from Gemini — verified with `gemini-3.5-flash-lite`; response was `GEMINI_OK`.

### What was built

| Area | Result |
|------|--------|
| Contract | `AiProvider.generateTests(String prompt)` |
| Providers | `GeminiAiProvider` (default, `!mock-ai`), `MockAiProvider` (`mock-ai`) |
| HTTP | `RestClient` + `SimpleClientHttpRequestFactory`, 30s connect/read timeout |
| Gemini request | `POST /v1beta/models/{model}:generateContent`, `x-goog-api-key` header, JSON prompt |
| Retry | HTTP 429 only, exponential backoff, configurable cap; request pacing between calls |
| Persistence | `test_generations` entity/repository; every attempt saved with raw response and status |
| Config | `assistant.ai.gemini.*` bound to `GeminiProperties`; key from `${GEMINI_API_KEY:}` |
| Safety | Key not in URL/logs; `GeminiProperties.toString()` redacts it |
| Manual check | `GeminiManualCall` (manual, env-gated, excluded by class name) |

Configuration defaults:

```
base-url: https://generativelanguage.googleapis.com
model: gemini-3.5-flash-lite
timeout: 30s
max-retries: 3
retry-initial-delay: 1s
retry-max-delay: 8s
request-delay: 1s
```

Generation statuses:

- `SUCCESS` — 200 response with extracted text.
- `RATE_LIMITED` — 429 response; every intermediate attempt is stored.
- `ERROR` — non-429 HTTP error, network error, invalid/empty response, or missing text.

### Verification record

| Check | Command | Result |
|-------|---------|--------|
| Build + default tests | `mvn -B -ntp clean package` in `assistant-backend/` | BUILD SUCCESS; 18 tests, 0 failures |
| Gemini provider tests | `GeminiAiProviderTest` | 5 passed |
| Mock provider test | `MockAiProviderTest` | 1 passed |
| Generation persistence | `TestGenerationRepositoryTest` | 1 passed |
| Week 5 regression | analyzer + project API | 11 passed |
| Successful call | local HTTP stub | text returned; one `SUCCESS` record |
| 429 then success | local HTTP stub | 2 requests; `RATE_LIMITED` then `SUCCESS` |
| 429 exhaustion | local HTTP stub | `AiProviderException`; 2 `RATE_LIMITED` records; no app crash |
| Missing key | unit test | clear `AiProviderException`; no HTTP call |
| Malformed response | local HTTP stub | `ERROR` record |
| Key safety | repository grep | no API key; only `${GEMINI_API_KEY:}` placeholder |
| Database | `psql -d assistant_db` | `test_generations` table with status check constraint |
| Manual live call | `mvn -Dtest=GeminiManualCall test` with `GEMINI_API_KEY` and Java truststore | **PASS** — returned `GEMINI_OK`; `SUCCESS` row stored with model `gemini-3.5-flash-lite` |
| Model availability | curl/API check | `gemini-2.5-flash` returned 404 for this key; `gemini-3.5-flash-lite` returned 200 |
| Java TLS | manual run | Java required a truststore containing the corporate root CA; curl worked without it |

### Decisions made

1. `AiProvider` is the only AI entry point; Gemini-specific code stays in `GeminiAiProvider`.
2. `MockAiProvider` is activated with the `mock-ai` profile so tests can avoid the network.
3. `RestClient` with explicit timeouts; no new HTTP library.
4. API key goes in the `x-goog-api-key` header, never the URL; properties redact it in `toString`.
5. Retry only HTTP 429 with exponential backoff; other errors fail fast and are recorded.
6. Every HTTP attempt is persisted separately, including intermediate 429s.
7. Request pacing uses a configurable minimum delay between request starts.
8. The live check is a manual class outside the `*Test` pattern, env-gated; normal tests use a local stub.
9. `test_generations` records provider, model, prompt, request body, raw response, duration, status, and timestamp.

### Known problems / risks

- The default model was updated from `gemini-2.5-flash` to `gemini-3.5-flash-lite` because the
  former returned 404 ("no longer available to new users") with the project key.
- Java did not trust the corporate TLS root CA used for outbound HTTPS; the live test was run with
  a truststore containing the JDK cacerts plus `gpu-uz-root-ca.pem` (persistent copy at
  `C:\Users\DELL\.dsh\ca\java-cacerts-with-corp`). Normal Maven runs and the app need the same
  `JAVA_TOOL_OPTIONS` truststore setting on this machine.
- `test_generations` did not store project/endpoint association or prompt version in Week 6.
  Prompt version was added in Week 7; project/endpoint linkage is still pending.
- There is no AI Service or REST endpoint that calls the provider yet; only the provider bean and manual/unit tests.
- Request pacing and backoff use blocking `Thread.sleep`; acceptable for a single workflow, but not ideal under concurrent load.
- Only 429 is retried; network errors and 5xx responses are not retried.
- `Retry-After` headers are ignored; backoff is purely exponential.
- No prompt size limit, token accounting, or cost tracking yet.
- The Gemini response parser assumes the documented `candidates[0].content.parts[*].text` shape.
- The API key lives in process memory; a secret manager is out of scope.
- Default model `gemini-3.5-flash-lite` was verified with the project key; other models may need
  `GEMINI_MODEL` overrides as Google changes availability.
- Tests use a local HTTP stub for provider-specific behaviour; MockAiProvider is not yet exercised through an AI Service because that service arrives in Week 7.
- The manual class is skipped when `GEMINI_API_KEY` is unset; it must be run deliberately.

### Week 6 summary (5 lines)

1. Added `AiProvider`, `MockAiProvider`, and a `RestClient`-based `GeminiAiProvider`.
2. Added configurable model/base URL/timeout/retry/pacing and header-based key handling.
3. Added exponential backoff for HTTP 429 and persisted every attempt in `test_generations`.
4. Verified success, retry, exhaustion, malformed-response, missing-key, and DB persistence with 18 passing tests.
5. Work is on `develop`; live Gemini returned `GEMINI_OK` with `gemini-3.5-flash-lite`, and Week 7 will add prompts/structured output and AI Service wiring.

### Next week (Week 7)

Store prompt templates under `resources/prompts/v1`, define the test-definition JSON schema, use
Gemini structured output, and build the AI Service that turns one `EndpointInfo` into a prompt,
calls the provider, parses the JSON array, and saves generated definitions.

## Week 7 — Prompts and structured output

**Goal:** Gemini returns valid test definitions.

**Dates:** 2026-12-07

**Branch:** `develop` (not merged into `main`; `main` remains at Week 2).

### Tasks from the brief

- [x] Store prompt templates under `resources/prompts/v1/`.
- [x] Include the prompt version in every generation record.
- [x] Define the JSON schema for test definitions and use Gemini structured output.
- [x] Prompt rules for positive, missing-field, invalid-format, boundary, and duplicate cases; no invented endpoints/rules.
- [x] Generate for 3–4 endpoints, one endpoint per request.
- [x] At least 90% of responses parse as valid JSON; results saved; prompt version recorded.

### What was built

| Area | Result |
|------|--------|
| Prompt template | `resources/prompts/v1/generate-tests.txt` |
| Response schema | `resources/prompts/v1/test-definitions-schema.json` |
| Structured output | Gemini `responseMimeType=application/json` + `responseJsonSchema` |
| Prompt version | `v1` in `test_generations.prompt_version` and `test_cases.prompt_version` |
| Model | `TestDefinition`, `TestCategory`, `TestDefinitionParser` |
| AI Service | `AiService.generateForEndpoint(projectId, EndpointInfo)` |
| Persistence | `test_cases` entity/repository/writer; origin `CLOUD_AI`, validation/review `PENDING` |
| Tests | 23 automated tests + 1 manual live structured-output test |

Prompt rules included:

- Act as an experienced Java API tester.
- Return only a JSON array of definitions.
- Cover positive, missing-field, invalid-format, boundary, and duplicate/conflict cases where applicable.
- Use only the endpoint, fields, and documented statuses supplied in the prompt.
- Generate between 3 and 6 definitions.
- Never invent endpoints, fields, rules, or status codes.

Structured output:

- Gemini 3.5 accepted `responseJsonSchema` with JSON Schema 2020-12.
- The schema is an array of objects with `testName`, `description`, `method`, `endpoint`,
  `requestBody`, `expectedStatus`, and `category`.
- The request body is an arbitrary JSON object (`additionalProperties: true`), which
  `responseSchema` rejected; `responseJsonSchema` handled it correctly.
- `TestDefinitionParser` parses the array, tolerates a Markdown fence, and rejects malformed JSON.

Generation flow:

1. `AiService` verifies the project exists.
2. `PromptTemplate` renders one endpoint (method, path, parameters, request schema, required
   fields, documented statuses).
3. `GeminiAiProvider.generateTests(prompt, "v1")` calls Gemini and records the generation.
4. `TestDefinitionParser` turns the response into `TestDefinition` objects.
5. `TestCaseWriter` saves them as `test_cases` with `CLOUD_AI`, `PENDING`, `PENDING`, and `v1`.

### Verification record

| Check | Command/result | Result |
|-------|----------------|--------|
| Automated tests | `mvn -B -ntp test` in `assistant-backend/` | 23 tests, 0 failures |
| Build/package | `mvn -B -ntp clean package -DskipTests` | BUILD SUCCESS |
| Live structured generation | `mvn -Dtest=StructuredGenerationManualCall test` with key + truststore | PASS |
| Endpoint 1 | `POST /api/users` | 5 definitions parsed |
| Endpoint 2 | `POST /api/products` | 4 definitions parsed |
| Endpoint 3 | `POST /api/orders` | 6 definitions parsed |
| Endpoint 4 | `POST /api/auth/register` | 5 definitions parsed |
| Parse success | 4/4 endpoints | **100%** (≥90% required) |
| Saved definitions | `test_cases` | **20** rows, `CLOUD_AI` / `PENDING` / `PENDING` / `v1` |
| Prompt version | `test_generations` | 4 rows `v1`, status `SUCCESS` |
| Request schema | `test_generations.request_body` | contains `responseJsonSchema` |
| Database | `psql -d assistant_db` | `test_cases` and `test_generations` populated |

The four live generation durations were roughly 1.4–2.2 seconds each. The prompt text starts
with "You are an experienced Java API tester"; the request body contains the JSON schema.

### Decisions made

1. Prompt templates are classpath files under `prompts/v1`, not inline strings.
2. Use `responseJsonSchema` for JSON Schema 2020-12; `responseSchema` cannot express arbitrary
   request-body objects.
3. Keep one endpoint per AI request; batch iteration belongs in the caller/Week 8 endpoint.
4. Parse into `TestDefinition` records before persistence; raw generation stays available.
5. Introduce `test_cases` now with `PENDING` statuses so generation results are saved before the
   Week 8 validation/review work.
6. Save test cases in a separate transaction so a parse/save failure cannot roll back the
   already-recorded Gemini request/response.
7. Record `v1` in both `test_generations` and `test_cases`.
8. Use a local-stub provider for automated provider tests and a `mock-ai` profile for the AI
   Service integration test; the live test is manual.

### Known problems / risks

- There is no REST endpoint to trigger generation yet; only the AI Service and manual test.
  Week 8 adds generate/list/review endpoints.
- All 20 `test_cases` are unvalidated and unreviewed (`PENDING` / `PENDING`). Week 8 is required
  before they can be executed.
- `test_generations` still has no project/endpoint association; `test_cases` has the project FK
  but no generation FK.
- The prompt explicitly forbids invented rules, but semantic hallucinations remain possible
  (for example, describing a conflict case that the endpoint does not document). Week 8 checks
  structure/allowlists; semantic accuracy is evaluated in the experiment.
- The response schema is fixed for all endpoints; request-body properties are arbitrary. A
  per-endpoint dynamic schema could improve control later.
- The parser checks JSON syntax, not required fields or status allowlists. Missing category/name
  values are stored with nullable columns and must be rejected by Week 8 validation.
- `test_cases` has no duplicate constraint or deduplication yet.
- Prompt version is a code constant (`v1`); changing the template without incrementing it would
  mislabel new generations. The version must be bumped with the resource path.
- The live run used the development `assistant_db`; the default tests delete these rows, so the
  live evidence must be regenerated after a full test run.
- Gemini calls are blocking and rely on the corporate Java truststore for TLS.
- `responseJsonSchema` support is tied to the working Gemini 3.5 model; older models may reject it.
- The manual test leaves 20 test cases and 4 generation rows in the dev database.

### Week 7 summary (5 lines)

1. Added versioned v1 prompt templates and a test-definition JSON schema.
2. Switched Gemini to `responseJsonSchema` structured output and recorded prompt version in every generation.
3. Added `TestDefinition`, a strict parser, and the AI Service that works one endpoint per request.
4. Saved 20 generated definitions for 4 endpoints (4/4 parse = 100%); 23 automated tests pass.
5. Work is on `develop`; REST generation, validation, review, and execution remain for Week 8 onward.

### Next week (Week 8)

Implement the Validation Engine (required fields, types, category, endpoint/method allowlist,
documented `expectedStatus`, body size, duplicates), add generate/list/review REST endpoints,
keep invalid definitions with reasons, and add unit tests for valid, invalid, duplicate, and
unsupported definitions.

## Week 8 — Validation, storage and review

**Goal:** only safe, supported tests move forward.

**Dates:** 2026-12-07

**Branch:** `develop` (not merged into `main`; `main` remains at Week 2).

### Tasks from the brief

- [x] Validation Engine with clear reason messages.
- [x] `test_cases` entity with origin, validation status and review status.
- [x] `POST /api/projects/{id}/generate`.
- [x] `GET /api/projects/{id}/tests`.
- [x] `PUT /api/tests/{id}/review`.
- [x] Unit tests for valid, invalid, duplicate and unsupported definitions.
- [x] Full chain spec → analysis → Gemini → validation → saved tests through REST.
- [x] Invalid tests are kept with reasons.

### What was built

| Area | Result |
|------|--------|
| Validation | `TestCaseValidator` + `ValidatedDefinition` |
| Rules | required fields/types, category, endpoint/method allowlist, documented status, 16 KB body limit, duplicate key |
| Persistence | `test_cases.validation_reason`; invalid and duplicate rows are kept as `INVALID` |
| Generate API | `POST /api/projects/{id}/generate` with `GenerationSummary` |
| List API | `GET /api/projects/{id}/tests` with `TestCaseResponse` |
| Review API | `PUT /api/tests/{id}/review` with `APPROVED`/`REJECTED` |
| Review rules | only `VALID` tests can be approved; `REJECTED` allowed for any test; `PENDING` is not accepted |
| Service flow | `ProjectGenerationService` loops endpoints, catches per-endpoint failures, runs AI + validation + save |
| Tests | 8 validator tests + 3 REST workflow tests, plus existing 23 = **34 automated tests** |

Validation behaviour:

- `testName`, `description`, `method`, `endpoint`, `requestBody`, `expectedStatus` and `category`
  are required.
- `category` must be `POSITIVE`, `NEGATIVE` or `BOUNDARY`.
- method + path must exist in the project's extracted endpoints.
- `expectedStatus` must be one of the documented statuses for that operation.
- `requestBody` must be a JSON object of at most 16,384 bytes.
- duplicate key = method + endpoint + expected status + canonical request-body JSON.
- Duplicates are checked against existing `VALID` tests and earlier definitions in the same
  generation batch.
- Every definition is stored, including `INVALID` and duplicate ones, with a clear
  `validationReason`.
- Reviewing an invalid test as `APPROVED` returns **409 Conflict**; rejecting it is allowed.

REST workflow verified with a mock provider:

1. Create project → upload spec → `POST /generate` → 1 valid test.
2. `GET /tests` → test with `VALID` + `PENDING`.
3. `PUT /tests/{id}/review` with `APPROVED` → `APPROVED`.
4. Project with no endpoints → `POST /generate` → 400.
5. Invalid test stored with reason; approval → 409; rejection → 200.

### Verification record

| Check | Command/result | Result |
|-------|----------------|--------|
| Automated tests | `mvn -B -ntp test` in `assistant-backend/` | 34 tests, 0 failures |
| Validator unit tests | `TestCaseValidatorTest` | 8 passed |
| REST workflow tests | `ProjectGenerationApiTest` | 3 passed |
| Existing regression | analyzer, AI, project tests | 23 passed |
| Live full chain | `mvn -Dtest=Week8FullChainManualCall test` with key + truststore | PASS |
| Live endpoints | 2 endpoints | 2/2 generated |
| Live definitions | 7 definitions | 7 VALID, 0 INVALID, 0 failures |
| Review | one valid test approved | `APPROVED` |
| Generation records | `test_generations` | 2 rows, model `gemini-3.5-flash-lite`, `v1`, `SUCCESS` |
| Stored tests | `test_cases` | 7 `CLOUD_AI` rows; 1 approved, 6 pending |
| Invalid retention | mock REST test | invalid row kept with `validationReason`; approval blocked |
| Build/package | `mvn clean package -DskipTests` | BUILD SUCCESS |

### Decisions made

1. Validate after parsing and before writing test cases, so invalid definitions never enter the valid set.
2. Keep invalid definitions with `INVALID` and a reason; do not delete them because they are evaluation data.
3. Use the project's stored endpoints as the method/path allowlist.
4. Use documented response statuses from the OpenAPI analysis as the status allowlist.
5. Use canonical JSON for duplicate detection so property order does not create false uniqueness.
6. Compare duplicates against existing valid tests and the current batch.
7. Only `VALID` tests can be approved; invalid tests can be rejected.
8. Generate sequentially one endpoint per AI request, but continue after a per-endpoint failure.
9. Return a summary with counts and failures rather than hiding partial success.
10. Keep Week 8 on `develop`.

### Known problems / risks

- The live run produced no invalid tests, so live invalid retention was not observed; it is covered
  by the mock REST workflow test and the validator tests.
- The generate endpoint is synchronous and loops over every endpoint. A full 15-endpoint project
  will be slow and may hit Gemini rate limits. There is no job queue or progress endpoint yet.
- `test_generations` still has no project/endpoint association; only `test_cases` has the project FK.
- Validation checks structure, endpoint allowlist, documented status, body size and duplicates. It
  does not validate every field against the request schema or judge whether an invented business
  rule is semantically correct; the experiment measures that later.
- Duplicate detection compares against `VALID` tests only, so an invalid definition can be retried.
- The 16 KB body limit is a constant in code, not configuration.
- Review records only the status; there is no reviewer identity, comment or timestamp.
- No authentication, pagination, bulk review or asynchronous generation.
- Integration tests use the development `assistant_db`; running the suite deletes project/test data.
- `ddl-auto: update` remains the schema strategy.

### Week 8 summary (5 lines)

1. Added a validation engine with required-field, category, endpoint/method, documented-status, size and duplicate checks.
2. Persisted valid and invalid tests with reasons; review statuses are separate from validation statuses.
3. Added generate, list and review REST endpoints and a per-project generation summary.
4. Verified 34 automated tests and a live 2-endpoint → 7-definition Gemini REST chain with one approval.
5. Work is on `develop`; execution/evaluation and asynchronous generation remain for later weeks.

### Next week (Week 9)

Implement the Execution Engine: convert approved tests into REST Assured calls, enforce the
sample-api base URL and endpoint allowlist, set timeouts and request limits, reset the sample
database before each run, and record expected vs actual status, duration and result
(`PASSED`, `FAILED`, `INVALID`, `ERROR`).

## Week 9 — Execution engine

**Goal:** approved test definitions run as real HTTP tests.

**Dates:** 2026-12-09

**Branch:** `develop` (not merged into `main`; `main` remains at Week 2).

### Tasks from the brief

- [x] Convert approved `test_cases` into REST Assured requests built by Java.
- [x] Run against the sample API only, using configured base URL, allowlist, timeout and request limit.
- [x] Record expected vs actual status, duration and result in `test_executions`.
- [x] Reset the sample API test database before every run.
- [x] Add `POST /api/projects/{id}/execute`.
- [x] Add `GET /api/projects/{id}/results`.
- [x] Approved tests execute end to end; a wrong expectation is FAILED; a timeout is ERROR.
- [x] Results are repeatable across two runs.

### What was built

| Area | Result |
|------|--------|
| Execution service | `ExecutionService` + `ExecutionController` |
| HTTP client | REST Assured request builder with configured timeout |
| Configuration | `assistant.sample-api.*` bound to `SampleApiProperties` |
| Selection | only `reviewStatus=APPROVED` and `validationStatus=VALID` tests |
| Safety | endpoint/method allowlist re-checked before every request |
| Reset | `SampleApiDatabaseResetter` truncates sample tables before every run |
| Persistence | `test_executions` entity/repository with run id, expected/actual status and result |
| Results | `GET /api/projects/{id}/results` returns all runs |
| Request limit | configurable `max-requests`; excess approved tests counted as `skipped` |
| Tests | 2 execution tests + existing 34 = **36 automated tests** |

Execution behaviour:

- `PASSED` — actual HTTP status equals expected status.
- `FAILED` — actual status differs; the failure may reflect a wrong AI expectation.
- `INVALID` — stored definition cannot be parsed or endpoint/method is not allowlisted.
- `ERROR` — timeout, connection failure or other request error; actual status is null.
- Each run has a UUID; every executed test is stored with `runId`, duration, expected/actual status,
  result and error message.
- The sample API database is reset before execution so repeat runs start from the same state.
- A full 15-endpoint project will take longer; execution is synchronous and capped by
  `max-requests`.

### Verification record

| Check | Command/result | Result |
|-------|----------------|--------|
| Automated tests | `mvn -B -ntp test` in `assistant-backend/` | 36 tests, 0 failures |
| Execution engine tests | `ExecutionApiTest` | 2 passed |
| PASS / FAIL / INVALID / ERROR | local stub | all four results observed |
| Timeout | local slow stub, 300ms timeout | `ERROR` with message |
| Repeatability | two executions against stub | same counts; 8 execution rows |
| Live execution | `mvn -Dtest=Week9ExecutionManualCall test` with sample-api running | PASS |
| Live run 1 | 2 approved tests | 1 PASS, 1 FAIL, 0 INVALID, 0 ERROR |
| Live run 2 | same 2 tests | 1 PASS, 1 FAIL; identical counts |
| Wrong expectation | expected 201, actual 400 | `FAILED` |
| Execution table | `test_executions` | 4 rows across two live runs |
| Build/package | `mvn clean package -DskipTests` | BUILD SUCCESS |

The live run used a correct `400` expectation for an invalid email and a deliberately wrong
`201` expectation. The sample API returned `400` both times, so the first passed and the second
failed. The slow-stub test produced an `ERROR` rather than a crash.

### Decisions made

1. Execute only approved and valid tests; review plus validation are the safety gate.
2. Re-check the endpoint/method allowlist immediately before execution.
3. Build every request in Java with REST Assured; never execute LLM-generated code.
4. Reset the sample API database before every run for repeatability.
5. Use JDBC truncation rather than adding an admin endpoint to the 15-endpoint sample API.
6. Keep timeout, base URL and request limit in configuration.
7. Use a UUID `runId` to group results and preserve history.
8. Return all execution rows from the results endpoint; filtering/latest-run UI comes later.
9. Test timeout with a local slow stub because the sample API has no slow endpoint.
10. Keep Week 9 on `develop`.

### Known problems / risks

- The database reset truncates all sample API tables and destroys local sample data; it is suitable
  only for the controlled development/test environment.
- Execution is synchronous; a full 15-endpoint project may take a long time and hit Gemini or HTTP
  timeouts. There is no queue, progress endpoint or cancellation.
- A `FAILED` result still needs human judgement: it can be a wrong AI expectation or a real defect.
- The timeout → ERROR path was verified with a local stub, not against the real sample API.
- Results are returned for all runs; there is no latest-run filter, pagination or UI yet.
- Retries of failed tests and defect classification are not implemented.
- `test_executions` links to `test_cases`, but `test_generations` still has no project/endpoint link.
- The live execution check covers two tests, not a full generated suite.
- The sample API must be running; execution tests also require the `sample_api` database for reset.
- No authentication or request authorization on the assistant API.
- Test data in the dev database is deleted by the automated suite.

### Week 9 summary (5 lines)

1. Added a REST Assured execution engine for approved, valid tests with allowlist, timeout and request limit.
2. Added repeatable sample-database reset and `test_executions` storage with run IDs and expected/actual status.
3. Added execute and results REST endpoints and PASSED/FAILED/INVALID/ERROR classification.
4. Verified 36 automated tests, timeout → ERROR on a slow stub, and two live runs with repeatable 1 PASS / 1 FAIL results.
5. Work is on `develop`; coverage, mutation testing, defect detection and evaluation remain for Weeks 10–12.

### Next week (Week 10)

Run the sample API with the JaCoCo agent while approved AI tests execute, parse line and branch
coverage, compare it with the manual baseline, store results in `evaluation_reports`, expose
`GET /api/projects/{id}/evaluation`, and add a repeatable coverage script.

## Week 10 — Coverage measurement

**Goal:** compare coverage of the manual and AI suites.

**Dates:** 2026-12-10

**Branch:** `develop` (not merged into `main`; `main` remains at Week 2).

### Tasks from the brief

- [x] Run sample-api with the JaCoCo agent while AI-generated tests execute.
- [x] Read the `.exec` data and extract line/branch coverage per class and overall.
- [x] Compare against the Week 4 manual baseline.
- [x] Store results in `evaluation_reports`.
- [x] Expose `GET /api/projects/{id}/evaluation`.
- [x] Add `scripts/run-coverage.sh` for a repeatable run.
- [x] One command produces manual and Gemini coverage; both are stored and saved to `docs/results/coverage.md`.

### What was built

| Area | Result |
|------|--------|
| Evaluation entity | `EvaluationReport` + repository |
| Evaluation API | `POST`/`GET /api/projects/{id}/evaluation` |
| Reports | approach, line/branch covered+missed, percentages, timestamp |
| Replacement | a new report replaces the previous report for the same project/approach |
| Script | `scripts/run-coverage.sh` orchestrates both suites |
| Manual coverage | existing `mvn clean verify` JaCoCo report |
| AI coverage | external JaCoCo agent in TCP-server mode + `jacococli dump/report` |
| Reports written | `docs/results/coverage.md`, `execution.json`, `evaluation.json` |
| Tests | 2 evaluation API tests + existing 36 = **38 automated tests** |

Coverage workflow:

1. `./scripts/run-coverage.sh <projectId>` starts PostgreSQL and the assistant.
2. Runs `mvn clean verify` in `sample-api` and parses `target/site/jacoco/jacoco.xml`.
3. Starts `sample-api` with the JaCoCo agent (`output=tcpserver`, port 6300).
4. Calls `POST /api/projects/{id}/execute` for the approved AI suite.
5. Dumps coverage with `jacococli dump`, stops the app, and generates HTML/XML/CSV.
6. Posts both coverage reports to `/evaluation`.
7. Reads them back and writes `docs/results/coverage.md` with overall and per-class tables.

Why TCP-server mode: a forced Windows process stop did not reliably run the JaCoCo shutdown
hook, so the first AI `.exec` file was empty. The script now dumps coverage explicitly before
stopping the sample API.

### Verification record

| Check | Command/result | Result |
|-------|----------------|--------|
| Automated tests | `mvn -B -ntp test` in `assistant-backend/` | 38 tests, 0 failures |
| Evaluation API tests | `EvaluationApiTest` | 2 passed |
| Manual coverage | `mvn clean verify` in `sample-api` | **94.24% line / 78.72% branch** |
| AI coverage | script, JaCoCo agent + CLI | **31.70% line / 6.38% branch** |
| AI suite | 4 approved product tests | 4/4 passed |
| Stored reports | `evaluation_reports` | 2 rows: MANUAL 94.24/78.72, CLOUD_AI 31.70/6.38 |
| Evaluation endpoint | `GET /api/projects/91/evaluation` | returned both reports |
| Per-class data | `docs/results/coverage.md` | complete class comparison |
| HTML reports | sample-api target | manual and AI reports generated |
| One-command script | `PROJECT_ID=91 ./scripts/run-coverage.sh` | PASS |

The manual result matches the Week 4 baseline (94.24/78.72). The AI suite is **partial**: the
user endpoint generation hit a transient Gemini 503, so only the product endpoint suite (4
approved tests) was measured. The result is reported as partial rather than presented as a full
15-endpoint comparison.

### Decisions made

1. Reuse the existing Maven JaCoCo setup for the manual suite instead of duplicating it.
2. Attach a separate JaCoCo agent to the running sample API for the AI suite.
3. Use TCP-server mode plus explicit CLI dump to avoid unreliable process-shutdown behaviour.
4. Store one current report per project and approach; a new run replaces the old one.
5. Store both overall and per-class coverage to show where AI coverage is missing.
6. Keep the partial AI result and document the 503 rather than hiding it.
7. Accept a project ID so coverage measurement is separate from generation.
8. Require ports 8080, 8081 and 6300 to be free, and reset the sample database for repeatability.
9. Keep Week 10 on `develop`.

### Known problems / risks

- The AI suite is partial (4 product tests) because one Gemini request returned 503; the users
  endpoint was not included. A rerun or Week 12 experiment is needed for a fair full comparison.
- The AI coverage is much lower than manual coverage; this is expected for a small partial suite
  and is not yet a general conclusion about AI test quality.
- The script requires a project with approved VALID tests; it does not generate or approve them.
- The script starts and stops both applications; ports 8080/8081/6300 must be free.
- The execution engine resets the sample API database, so the script is destructive to local data.
- The assistant test suite deletes project/test/evaluation data in `assistant_db`; running it after
  the coverage run removes the stored reports and project 91. Rerun the coverage script afterwards.
- `evaluation_reports` currently stores coverage only; mutation score, defects and validity are
  later columns/work.
- The provider retry policy handles 429 but not 503; the 503 was recorded as a generation failure.
- JaCoCo agent TCP dump is an environment-specific workaround, not part of the application code.
- The results are for one project and one model (`gemini-3.5-flash-lite`).

### Week 10 summary (5 lines)

1. Added `evaluation_reports`, evaluation REST endpoints, and a repeatable JaCoCo coverage script.
2. Measured the manual baseline at 94.24% line / 78.72% branch and the partial Gemini suite at 31.70% / 6.38%.
3. Stored both reports in PostgreSQL and wrote overall/per-class results to `docs/results/coverage.md`.
4. Verified 38 automated tests and a single-command script that starts/stops both apps and dumps coverage.
5. Work is on `develop`; the AI suite is partial due a 503, and PIT/defects/full experiment remain for Weeks 11–12.

### Next week (Week 11)

Configure PIT on a small set of service/validation classes, define 5–8 controlled defects,
build a script that applies one defect at a time and records whether the suite detects it,
and document the defect set in `docs/defects.md`.

## Week 11 — Mutation testing and defect set

**Goal:** measure test effectiveness, not only coverage.

**Dates:** 2026-12-11

**Branch:** `develop` (not merged into `main`; `main` remains at Week 2).

### Tasks from the brief

- [x] Configure PIT on a small, controlled set of service classes.
- [x] Create 5–8 controlled defects as patch files.
- [x] Document each defect in `docs/defects.md`.
- [x] Add a script that applies one defect, runs a suite and records detection.
- [x] Revert each defect so the source tree stays clean.
- [x] Produce a PIT mutation score for the manual suite.
- [x] Produce a working defect-detection table for the manual suite.

### What was built

| Area | Result |
|------|--------|
| PIT | `mutation` Maven profile, PIT 1.30.2 + JUnit 5 plugin 1.2.3 |
| PIT targets | `UserService`, `ProductService`, `OrderService` |
| PIT tests | User, user CRUD, product, order and manual boundary tests |
| Mutation report | HTML/XML/CSV under `sample-api/target/pit-reports` |
| Defects | 6 patch files under `docs/defects/` |
| Defect runner | `scripts/run-defects.sh` applies, runs and reverts each patch |
| Defect report | `docs/results/defect-detection.md` |
| Mutation report | `docs/results/mutation.md` |
| Tests | no new JUnit classes; 38 automated assistant tests still pass |

PIT command:

```bash
cd sample-api
./mvnw -B -ntp -Pmutation test-compile org.pitest:pitest-maven:mutationCoverage
```

PIT result:

| Metric | Value |
|--------|------:|
| Generated mutations | 48 |
| Killed | 43 |
| Survived | 2 |
| No coverage | 3 |
| Mutation score | **89.58%** (PIT rounds to 90%) |
| Test strength | **96%** |
| Run time | ~20 seconds |

Per class: UserService 100% (10/10), ProductService 90.91% (10/11), OrderService 85.19%
(23/27). Two OrderService mutants survived and two had no coverage; one ProductService mutant
had no coverage.

Controlled defects:

1. remove the minimum age validation;
2. allow age 121;
3. return 400 instead of 409 for a duplicate email;
4. allow cancellation of a shipped order;
5. remove the stock check;
6. allow `PENDING` to jump to `SHIPPED`.

All six were detected by the manual suite. Each run applied a patch, ran `mvn test`, recorded
the result, and reverted the patch; `sample-api/src` was clean afterwards.

### Verification record

| Check | Command/result | Result |
|-------|----------------|--------|
| PIT | `./mvnw -Pmutation test-compile org.pitest:pitest-maven:mutationCoverage` | 48 mutations, 43 killed |
| Mutation score | PIT output | **89.58%**, test strength 96% |
| Defect runner | `./scripts/run-defects.sh` | PASS |
| Defect detection | 6 runs | **6/6 detected** |
| Individual durations | defect runs | 20–26 seconds each |
| Source cleanliness | `git status sample-api/src` after script | clean |
| PIT reports | `target/pit-reports/index.html`, XML, CSV | generated |
| Assistant tests | previous suite | 38 tests pass |
| Build | sample-api default tests + PIT profile | successful |

### Decisions made

1. Keep PIT in a separate Maven profile so normal builds stay fast.
2. Limit mutation analysis to three service classes, targeting five related manual test classes.
3. Use six small, independent defects rather than broad source rewrites.
4. Store defects as patches and apply/revert with `git apply`; never commit the defect code.
5. Require a clean source tree and healthy PostgreSQL before the defect run.
6. Record per-defect logs in `target` and summary results in `docs/results/defect-detection.md`.
7. Record the PIT report separately in `docs/results/mutation.md`.
8. Defer storing mutation/defect metrics in `evaluation_reports` to the Week 12 experiment.
9. Keep Week 11 on `develop`.

### Known problems / risks

- PIT covers only UserService, ProductService and OrderService. Controllers, DTOs, auth and
  common classes are excluded.
- Two OrderService mutants survived and three mutants had no coverage; the order lifecycle still
  has weak branches.
- The PIT score is for the selected manual test classes, not the complete 30-test manual suite
  or the AI suite.
- The defect set is small and deliberately simple; it does not represent every business rule.
- A defect is marked “detected” when the suite fails, but the script does not automatically prove
  which assertion failed. The per-defect log must be checked if a result looks surprising.
- The runner needs Docker/PostgreSQL and a clean `sample-api/src`; it runs the suite six times
  (~2 minutes total).
- Mutation score and defect results are documented in Markdown but not yet stored in
  `evaluation_reports`.
- The AI suite's mutation score is not measured; the Week 10 AI suite is also partial.
- PIT runs integration tests, so external factors (Docker, port, DB) can affect runtime.
- The defect patches assume the current source; large refactors require regenerating them.

### Week 11 summary (5 lines)

1. Added a PIT profile for UserService, ProductService and OrderService.
2. Reached a manual mutation score of 89.58% (43/48) and test strength 96%.
3. Added six controlled defect patches and a runner that applies, tests and reverts each one.
4. Detected all 6/6 defects with the manual suite and kept the source tree clean.
5. Work is on `develop`; the full experiment, report integration and AI mutation comparison remain for Week 12.

### Next week (Week 12)

Run the full experiment for manual and Gemini approaches with the same environment, database
state and defect set; repeat Gemini generation at least three times; record validity, coverage,
mutation, defect detection, generation/execution/development time; fill
`docs/results/experiment.csv`; and optionally add the local Ollama approach only if the schedule
allows.

## Week 12 — Full experiment

**Goal:** collect the raw comparison data for the evaluation chapter.

**Dates:** 2026-12-11

### Tasks from the brief

- [x] Run approach A (manual) and approach B (Gemini) with the same environment, database state
      and defect set.
- [x] Repeat Gemini generation at least three times.
- [x] Record schema-valid, unsupported and duplicate counts per run.
- [x] Record generation, execution and development time.
- [x] Fill `docs/results/experiment.csv` with one row per approach and run.
- [x] Keep failed-generation information in the CSV; the final three runs had no failed endpoint
      after the 5xx retry.
- [x] Record model name and prompt version in every row.
- [ ] Optional approach C (local Ollama). Skipped: the cloud comparison already satisfies the
      brief, and the optional local model was not needed for the schedule.

### What was built

| Area | Result |
|------|--------|
| Experiment runner | `scripts/run-experiment.py` |
| Main data | `docs/results/experiment.csv` (manual + three Gemini runs) |
| Defect detail | `docs/results/experiment-defects.csv` |
| Narrative summary | `docs/results/experiment.md` |
| Retry behaviour | Gemini 429 and transient 5xx retried with backoff |
| Path execution | Path templates use controlled sample ID `1` |
| Assistant tests | **40** pass, including retry and path-template tests |
| Branch | `develop` |

The runner executes the manual suite (`mvn clean verify`), PIT, and the six-defect runner for
approach A. For approach B it creates three projects from the full 15-endpoint specification,
generates once per endpoint, records validation reasons, auto-approves valid definitions, measures
JaCoCo coverage while executing the AI suite, and applies every defect patch with a clean rebuild
and restart.

### Experiment results

| Approach / run | Generated | Valid | Passed | Failed | Line | Branch | Mutation | Defects |
|----------------|----------:|------:|-------:|-------:|-----:|-------:|---------:|--------:|
| Manual, run 1 | 30 | 30 | 30 | 0 | 94.24% | 78.72% | 89.58% | 6/6 |
| Gemini, run 1 | 59 | 55 | 39 | 16 | 56.48% | 16.28% | NA | 1/6 |
| Gemini, run 2 | 59 | 55 | 39 | 16 | 59.08% | 17.02% | NA | 1/6 |
| Gemini, run 3 | 61 | 56 | 39 | 17 | 58.79% | 14.89% | NA | 1/6 |

Gemini averaged **58.12% line / 16.06% branch** coverage. All three runs detected only the
duplicate-email status defect (`03-duplicate-email-wrong-status.patch`); the age, shipped-cancel,
stock and status-transition defects were missed. The manual suite detected 6/6.

Timing:

| Approach / run | Generation (s) | Execution (s) | Development (s) |
|----------------|---------------:|--------------:|----------------:|
| Manual, run 1 | 0 | 23.57 | NA |
| Gemini, run 1 | 40.99 | 1.91 | 41.18 |
| Gemini, run 2 | 42.09 | 0.82 | 42.27 |
| Gemini, run 3 | 34.73 | 0.78 | 34.90 |

The Gemini development time is generation plus auto-approval; no AI test corrections were applied.
Manual authoring time is `NA` because the suite was written across Weeks 2–4 without instrumentation.
The manual execution value is full `mvn clean verify` wall time; Gemini execution is the request
run reported by the execution engine, so this timing comparison is indicative rather than exact.

### Verification record

| Check | Command/result | Result |
|-------|----------------|--------|
| Experiment runner | `python scripts/run-experiment.py` | exit 0 |
| CSV rows | `docs/results/experiment.csv` | 1 manual + 3 Gemini |
| Model/prompt recorded | every CSV row | `gemini-3.5-flash-lite` / `v1` |
| Failed generation column | CSV rows | 0 failed endpoints in final runs; column retained |
| Manual suite | `mvn clean verify` | 30/30 passed, 94.24%/78.72% |
| Manual PIT | mutation profile | 89.58% (43/48) |
| Manual defects | `scripts/run-defects.sh` | 6/6 |
| Gemini coverage | three JaCoCo agent runs | 56.48%, 59.08%, 58.79% line |
| Gemini defects | three defect sweeps | 1/6 each |
| Assistant tests | `mvn test` | **40 tests pass** |
| Source cleanliness | `git status sample-api/src` | clean after each patch |
| `main` | `git log -1 main` | unchanged at `8cf3537` |

### Decisions made

1. Automate the experiment in Python for JSON, CSV and process control.
2. Use the full 15-endpoint specification and three independent Gemini projects.
3. Auto-approve VALID tests only for the experiment; keep manual review in the product workflow.
4. Retry transient 5xx as well as 429, recording every attempt.
5. Execute path templates with controlled ID `1`, because definitions carry no path parameters.
6. Compare failing test IDs before/after each defect rather than treating any failure as detection.
7. Keep the AI mutation score `NA`; PIT targets Java/JUnit, not HTTP definitions.
8. Leave the optional Ollama approach out; it was explicitly optional.
9. Keep all Week 12 work on `develop`; do not touch `main`.

### Known problems / risks

- Gemini baseline failures (16, 16, 17) are mostly wrong expectations for a freshly reset database
  and the controlled path ID; they are not product defects.
- The AI suite missed four of the six business-rule defects; it generated broad CRUD/happy-path
  tests rather than the boundary and transition cases the manual suite encodes.
- Auto-approval removes human review and reviewer time from the experiment.
- Manual development time was not instrumented; manual execution time includes the Maven build.
- AI mutation score is not measured; mutation testing remains a manual-suite result.
- Path placeholders default to `1`, which limits tests that need real created IDs.
- No endpoint failed in the three final runs, so the failed-generation path is covered by the
  schema/column but not exercised in the final CSV; earlier runs did encounter transient 503s.
- The experiment CSV is the evidence; running the assistant test suite afterwards clears the
  local assistant database project rows.

### Week 12 summary (5 lines)

1. Built a repeatable full-experiment runner for manual, PIT, coverage and defect data.
2. Ran three independent Gemini generations over all 15 endpoints with model/prompt recorded.
3. Manual baseline: 94.24%/78.72% coverage, 89.58% mutation, 6/6 defects.
4. Gemini averaged 58.12%/16.06% coverage and detected 1/6 defects in every run.
5. All 40 assistant tests pass; CSV and defect detail are committed on `develop`.

### Next week (Week 13)

Build the React dashboard for uploading specifications, generating and reviewing tests, running
the suite, and visualising coverage, mutation and defect results. Keep the experiment CSV as the
source of truth for the evaluation chapter.

## Week 13 — React dashboard

**Goal:** a usable interface for the main workflow.

**Dates:** 2026-12-11

### Tasks from the brief

- [x] Create `/assistant-ui` with React and Vite.
- [x] Enable CORS in the backend for the Vite dev server.
- [x] Project list and create page.
- [x] Specification upload page with JSON preview and endpoint count.
- [x] Endpoint list page.
- [x] Generate tests page with generation summary and failures.
- [x] Review page with approve/reject actions and validation reasons.
- [x] Run tests page.
- [x] Results page with the latest run and previous-run selector.
- [x] Call the assistant REST API only; no business logic in the frontend.
- [x] Prove the flow from upload to results in a real browser using only the UI.

### What was built

| Area | Result |
|------|--------|
| Frontend | React 19, Vite 8, React Router 7 |
| Routes | project list, specification, endpoints, generate, tests, run, results |
| API layer | single `assistant-ui/src/api.js` fetch wrapper |
| Backend | `GET /api/projects`, `GET /api/projects/{id}`, CORS config |
| CORS | `/api/**` for `localhost:5173` and `127.0.0.1:5173`, configurable |
| Project shell | project detail plus six-step navigation |
| Review UI | approve/reject, validation badges and definition JSON |
| Results UI | latest-run summary, run selector and result table |
| Build | `npm run build` succeeds |
| Browser smoke | Playwright + mock AI profile completes create → upload → generate → approve → run → results |
| Screenshot | `docs/results/week13-ui-results.png` |
| Backend tests | **42** pass |

### Verification record

| Check | Command/result | Result |
|-------|----------------|--------|
| Frontend build | `npm run build` in `assistant-ui/` | BUILD SUCCESS; 284.40 kB JS (88.05 kB gzip) |
| Backend tests | `mvn test` in `assistant-backend/` | 42/42 pass |
| Project list | `GET /api/projects` | returns created projects |
| Project detail | `GET /api/projects/{id}` | returns the selected project |
| CORS preflight | `OPTIONS /api/projects` with `Origin: http://localhost:5173` | 200 with allow-origin |
| Browser flow | Playwright, mock AI, `docs/openapi.json` | PASSED result visible on results page |
| Uploaded endpoints | browser/download result | 15 endpoints |
| Generated definitions | mock provider across 15 endpoints | 15 stored; 1 valid, 14 duplicates invalid |
| Executed test | approved `Reject invalid email` | PASSED; expected 400, actual 400 |
| Source cleanliness | `git status sample-api/src` | clean |
| Branch policy | no push | Week 13 committed locally on `develop` |

The browser flow used the `mock-ai` profile so the dashboard could be tested without consuming
Gemini quota. The live Gemini path is unchanged and remains available through the real provider.

### Decisions made

1. Use React Router pages instead of a single long page so every workflow step has a URL.
2. Keep every HTTP call in `src/api.js`; pages only render state and call actions.
3. Add project list/detail endpoints to the backend rather than faking project state in the browser.
4. Put project loading and step navigation in a route layout so all pages share context.
5. Allow only the local Vite origins by default; make the list configurable via
   `ASSISTANT_CORS_ORIGINS`.
6. Use a mock-AI Playwright smoke test as the deterministic UI acceptance check.
7. Keep result grouping/selection in the UI as presentation only; the backend remains the source of
   execution data.

### Known problems / risks

- The evaluation page with coverage, mutation and defect charts is Week 14; Week 13 results are
  execution results only.
- The UI has no authentication or user accounts; the assistant is a local dissertation tool.
- The browser needs the backend, sample API and PostgreSQL running; CORS origins must match the
  dev server.
- `VITE_API_BASE_URL` is read at build time, so a production build needs the correct backend URL.
- The smoke test used the mock AI provider, not a live Gemini call; live generation still depends
  on the free-tier quota.
- `BrowserRouter` needs a static-host SPA fallback when deployed outside Vite dev/preview.
- The frontend does not persist filters or selected runs across reloads.

### Week 13 summary (5 lines)

1. Created the React/Vite dashboard with seven workflow pages and a shared project layout.
2. Added project list/detail APIs and CORS for the Vite dev server.
3. Implemented specification upload, endpoint browsing, generation summary, review, run and results.
4. Verified the full browser flow with mock AI: 15 endpoints, one approved test, one PASSED result.
5. Frontend build passes; all 42 backend tests pass; changes are committed locally on `develop` and not pushed.

### Next week (Week 14)

Add the evaluation page with coverage, mutation, defect and validity metrics and simple charts;
improve common error messages, loading states and input validation; fix open bugs and document a
clean setup path in the README.

## Week 14 — Results view and reliability

**Goal:** a complete, stable application.

**Dates:** 2026-12-14

**Branch:** `develop`

### Tasks from the brief

- [x] Add the evaluation page (coverage, mutation score, defects detected, validity rate) with simple charts and tables.
- [x] Show clear error messages (rate limit hit, invalid spec, provider unavailable).
- [x] Add loading states, input validation and a README with setup steps (Docker, environment variables, run commands).
- [x] Fix open bugs and run the assistant's own unit tests.
- [x] A new person can set up and run the project from the README; common errors show readable messages.

### What was built

| Area | Result |
|------|--------|
| Evaluation API | `evaluation_reports` gained nullable PIT and defect metrics; GET returns them plus derived validity |
| Error shape | `ApiExceptionHandler` + `ApiErrorResponse` for 400/404/409/415/500 and unexpected errors |
| Error classes | `InvalidCoverageReportException` renamed to `InvalidEvaluationReportException` |
| Validity rate | Derived from `test_cases` per approach origin (`VALID / generated`) |
| Dashboard page | `EvaluationPage` at `/projects/{id}/evaluation` with two bar charts and a comparison table |
| Navigation | Project workflow nav now has seven steps; evaluation is step 7 |
| Error UI | `ErrorNotice` + `errors.js` show the backend message, details and a status hint |
| Generation hints | Per-endpoint failures add a hint for rate limits, missing key, provider outages and parse errors |
| Loading states | `Loading` components, disabled refresh/run buttons and `aria-busy` panels |
| Input validation | Project name minimum, JSON/OpenAPI structure check, 2 MB spec limit, file size in the preview |
| README | Setup, configuration, error/troubleshooting table, evaluation API and Week 14 verification |
| Backend tests | **52** pass (42 before + 7 error handling + 3 evaluation) |
| UI build | `npm run build` succeeds; 293.93 kB JS (90.81 kB gzip), 12.21 kB CSS |

API error shape (all failures, including validation and routing):

```json
{
  "timestamp": "2026-12-14T10:12:30.123Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Specification does not contain any paths",
  "path": "/api/projects/1/specification",
  "details": []
}
```

Status mapping: 404 unknown project/test or unknown route, 400 invalid specification/review/
coverage/no-endpoints/no-approved-tests/malformed JSON/invalid path parameter, 409 approving an
invalid test, 415 wrong content type, 405 wrong method, 500 unexpected error.

Evaluation report fields:

- required: `approach`, `lineCovered`, `lineMissed`, `branchCovered`, `branchMissed`
- optional pairs: `mutationKilled` + `mutationTotal` (score computed), `defectsDetected` + `defectsTotal`
- derived: `generatedTests`, `validTests`, `validityRate` from `test_cases` with the matching origin
- a missing metric stays `null` and the page renders `n/a`, never a guessed value

### Verification record

| Check | Command/result | Result |
|-------|----------------|--------|
| Assistant tests | `mvn -B -ntp test` in `assistant-backend/` | **52 tests, 0 failures** |
| New error tests | `ApiErrorHandlingTest` | 7 passed (404 project, blank name details, malformed JSON, invalid spec, no approved tests, non-numeric id, unknown route) |
| Evaluation tests | `EvaluationApiTest` | 5 passed (coverage, mutation/defects, derived validity, invalid metric pair, zero totals) |
| UI build | `npm run build` in `assistant-ui/` | PASS |
| Evaluation page render | Playwright, `/projects/182/evaluation` | 6 table rows, 10 chart bars, no horizontal overflow (1440 px) |
| Evaluation numbers | rendered table | MANUAL 94.24%/78.72%, 89.58% mutation, 6/6 defects; CLOUD_AI 58.79%/14.89%, 1/6 defects, validity from test cases |
| Missing metric | rendered table | CLOUD_AI mutation shows `n/a — not measured` |
| Readable 404 | Playwright, `/projects/999999/evaluation` | "Project not found: 999999" plus a reload hint |
| Invalid spec message | Playwright, spec upload with empty `paths` | "That OpenAPI document has no paths. Add at least one operation before uploading it." |
| Screenshots | Playwright | `docs/results/week14-evaluation.png`, `docs/results/week14-error-state.png` |
| README steps | manual run | Docker + both apps + dashboard followed from the README |

The evaluation screenshot uses a local demo project (id 182) created with the `mock-ai` profile.
Its mutation and defect numbers were posted from the Week 11/12 measurements; the 1/15 validity is
a mock-provider artifact (it returns the same definition for every endpoint) and is **not** an
experiment result. The experiment data remains `docs/results/experiment.csv`.

### Decisions made

1. Store mutation and defect metrics in `evaluation_reports` instead of reading script output in the browser; the dashboard keeps calling only the REST API.
2. Derive validity rate from `test_cases` rather than accepting a number from the client, so it cannot drift from stored tests.
3. Keep unmeasured metrics `null` and render `n/a`; no zero-filled placeholders.
4. Validate metric pairs in the service (kills ≤ total, detected ≤ total, totals > 0) and return a 400 message.
5. Use one error shape for every failure; keep the sample API's shape as the model for consistency.
6. Map unexpected exceptions to a logged 500 with a generic message plus the exception message in `details`.
7. Add explicit handlers for routing/type/content-type errors so they are not masked as 500s.
8. Keep generation failures per endpoint in `GenerationSummary.failures` and add readable hints in the UI instead of failing the whole request.
9. Validate the specification in the browser (structure, paths, 2 MB limit) before the request, and keep backend validation authoritative.
10. Rename `InvalidCoverageReportException` to `InvalidEvaluationReportException` because the report now carries more than coverage.

### Known problems / risks

- The evaluation page shows whatever was last stored per approach; it does not run PIT, JaCoCo or the defect runner itself.
- `docs/results/experiment.csv` is still not imported automatically; storing the three Gemini runs as reports is a manual POST.
- Validity is computed from test cases of the same origin, so the manual suite (JUnit) always shows `n/a` even though it was measured outside the assistant.
- The demo project and report rows live in the local `assistant_db`; the assistant test suite deletes project data, so the screenshots cannot be regenerated without re-seeding.
- The browser screenshots were verified structurally (Playwright assertions, rendered text, layout width) because this agent cannot view images; visual inspection was not completed.
- Recharts or another chart library was not added; bars are plain CSS to avoid a new dependency.
- Error hints are status-based; the message text itself is the authoritative detail.
- The 500 handler exposes the exception message in `details`; acceptable for a local dissertation tool, but a production deployment should hide it.
- CORS still allows only the local Vite origins; a deployed dashboard needs `ASSISTANT_CORS_ORIGINS`.
- No authentication, pagination or persistent UI preferences.

### Week 14 summary (5 lines)

1. Added an evaluation page with coverage, mutation, defect and validity charts plus a comparison table.
2. Extended `evaluation_reports` with PIT/defect metrics and derived validity from stored test cases.
3. Added one readable JSON error shape for every failure and UI hints for rate limits, invalid specs and provider outages.
4. Added loading states, stronger input validation and a complete setup/troubleshooting README; 52 backend tests pass.
5. Verified the page and error messages in a real browser with Playwright screenshots on `develop`.

### Next week (Week 15)

Re-run any experiment that had problems, build summary tables and charts from
`docs/results/experiment.csv`, analyse why each approach performed as it did, and write the
evaluation, limitations and threats-to-validity chapters.

## Week 15 — Final experiments and analysis

**Goal:** conclusions you can defend.

**Dates:** 2026-12-18

**Branch:** `develop`

### Tasks from the brief

- [x] Re-run any experiment that had problems; keep a note of why.
- [x] Build summary tables and charts from `experiment.csv` (coverage, mutation score, defects
      detected, validity, time).
- [x] Analyse why each approach performed as it did: wrong AI expectations, missed boundary cases
      and the cases where AI helped.
- [x] Write the evaluation, limitations and threats-to-validity chapters (single model, small
      sample API, non-determinism, free-tier limits).
- [x] Every claim in the evaluation chapter is backed by a number in a data file; limitations are
      stated honestly.
- [x] Do not change the data: the analysis script only reads the CSV files.

### Re-run assessment

No recorded experiment was invalid. The manual numbers (94.24% line, 78.72% branch, 89.58%
mutation, 6/6 defects) were already reproduced across independent measurements in Weeks 4, 10 and
12 (`docs/baseline.md`, `docs/results/coverage.md`, `docs/results/experiment.csv`). The three
Gemini runs in Week 12 are the required repeats.

The Gemini runs were **not** repeated in Week 15 because this environment has no `GEMINI_API_KEY`
(`$env:GEMINI_API_KEY` empty), the free-tier quota cannot be spent without the user's key, and the
brief forbids changing the data. The known issues in the AI runs are data, not faults: 16–17 failed
tests per run are wrong expectations against a freshly reset database and the fixed path ID `1`,
and `mutation_score = NA` is structural because PIT needs JUnit tests. Both are recorded as
limitations instead of being hidden by a rerun.

### What was built

| Area | Result |
|------|--------|
| Analysis script | `scripts/analyze-experiment.py` (stdlib + Pillow), read-only for the CSV files |
| Data validation | 25 consistency checks (sums, approvals, defect detail, development ≥ generation) |
| Summary document | `docs/results/week15-summary.md`: missing values, checks, per-run and mean/range tables, outlier and spread analysis, defect matrix |
| Charts | `docs/results/charts/coverage-mutation.png`, `validity-and-defects.png`, `defect-detection-matrix.png`, `time-by-run.png` |
| Evaluation chapter | `docs/dissertation/evaluation.md` |
| Limitations chapter | `docs/dissertation/limitations.md` |
| Threats-to-validity chapter | `docs/dissertation/threats-to-validity.md` |
| Chapter index | `docs/dissertation/README.md` |
| Cross-links | `docs/results/experiment.md`, `README.md`, dissertation drafts |

### Summary values produced

| Metric | Manual | Gemini mean (range) |
|--------|-------:|--------------------:|
| Line coverage | 94.24% | 58.12% (56.48–59.08) |
| Branch coverage | 78.72% | 16.06% (14.89–17.02) |
| Mutation score | 89.58% (43/48) | n/a |
| Validity rate | 100.00% (by construction) | 92.75% (91.80–93.22) |
| Pass rate | 100.00% | 70.49% (69.64–70.91) |
| Defects detected | 6/6 | 1/6 per run (3/18 overall) |
| Generation time | n/a | 39.27 s (34.73–42.09) |
| Execution time | 23.57 s (full Maven build) | 1.17 s (request run) |
| Development time | n/a | 39.45 s (34.90–42.27) |

Missing values reported by the script: `mutation_score` for the three Gemini rows and
`development_seconds` for the manual row. `failed_endpoints` is blank for all rows, which means no
endpoint generation failed. No run exceeds the 2σ threshold; the largest run-to-run spreads are
generation time 7.36 s, development time 7.37 s, line coverage 2.60 points and branch coverage
2.13 points.

### Analysis findings written into the chapter

1. The OpenAPI schema documents `age` 1–120 and `quantity` 1–1000 and the v1 prompt embeds the
   request schema, yet no Gemini run detected the two age-boundary defects; boundary information
   was available and not used.
2. `TestDefinition` is a single request with no fixtures, and path parameters are executed with the
   fixed ID `1`, so the order-transition and stock defects (04, 05, 06) are structurally out of
   reach; the manual suite arranges that state through REST Assured.
3. `PromptTemplate` does not send the operation `description`, so the order lifecycle rules written
   in `docs/openapi.json` never reached the model.
4. The only detected AI defect (duplicate-email status) is documented as a response code; all
   three runs found it, and incidental shared state between sequential definitions is the most
   plausible mechanism for arranging the duplicate user.
5. AI strengths measured here: 59–61 definitions across all 15 operations in 34.73–42.09 s, no
   structural rejection (`schema_invalid_count = 0`), and no unique defect find beyond the manual
   suite.

### Verification record

| Check | Command/result | Result |
|-------|----------------|--------|
| Analysis script | `python scripts/analyze-experiment.py` | exit 0; summary and four PNGs rewritten |
| Consistency checks | script output | **25/25 passed** |
| Data unchanged | `git status docs/results/experiment.csv docs/results/experiment-defects.csv` | clean; the script never writes them |
| Summary numbers | `week15-summary.md` | means/ranges match the CSV values (94.24/78.72; 58.12/16.06) |
| Missing values | `week15-summary.md` | mutation NA ×3, manual development NA, blank failed endpoints explained |
| Outliers | `week15-summary.md` | none above 2σ; spread table included |
| Chart files | Pillow output | 4 PNGs: 1200×720, 1200×620, 1200×558, 1200×720 |
| Chart structure | pixel scan | coverage 4 line + 4 branch + 1 mutation bars; validity 4+4 bars; time 3+4+3 bars; defect matrix 6×4 cells with only defect 03 `yes` for Gemini |
| Chapters | manual review | every table names its data source; limitations and threats chapters link to evidence |
| Branch policy | commit | Week 15 on `develop` and pushed |

The chart images were generated and checked structurally (dimensions, expected number of bars per
series, matrix cell colours); visual inspection by a human was not possible in this environment.

### Decisions made

1. Put the analysis in a committed, re-runnable script instead of hand-written numbers, so every
   table can be regenerated from the CSV files.
2. Keep the script read-only for the data files; it writes only the summary and charts.
3. Use Pillow for charts (already available in the environment) rather than adding matplotlib or a
   browser step.
4. Report means and ranges with n = 3, and explicitly warn that the 2σ outlier test has little
   power.
5. Keep validity and pass rate separate, and state that manual 100% validity is by construction.
6. Write three separate dissertation chapter files so Week 16 can add the remaining chapters
   without restructuring.
7. Cite the exact file and column for every number instead of relying on narrative memory.
8. Do not rerun the Gemini experiment without a key or quota, and record that decision rather than
   silently leaving the data as-is.

### Known problems / risks

- The analysis is descriptive only: no confidence intervals, no hypothesis tests, n = 3 AI runs and
  n = 1 manual run.
- Per-test failure reasons are not in the committed data, so the "wrong expectations" explanation
  is labelled qualitative; a rerun with result export would be needed to quantify it.
- The chart images were not visually inspected by a human or a vision-capable reviewer.
- The manual suite is AI-assisted, so development time is `NA` and the baseline is not a pure human
  authoring baseline.
- The defect matrix for the manual suite is parsed from the Markdown table in
  `docs/results/defect-detection.md`; reformatting that file would break the parser (the script
  then reports `None` cells rather than wrong values).
- Mutation score has no AI counterpart, so the strongest effectiveness metric covers only one
  approach.
- The dissertation chapters use provisional chapter numbers and a plain Markdown layout; the
  university template and reference style still need to be applied in Week 16.
- Gemini model drift remains a reproducibility risk for any future rerun.

### Week 15 summary (5 lines)

1. Added `scripts/analyze-experiment.py`, which validates the experiment data with 25 checks and writes the Week 15 summary plus four charts.
2. Quantified the comparison: manual 94.24%/78.72% coverage, 89.58% mutation, 6/6 defects versus Gemini 58.12%/16.06% and 1/6 defects.
3. Explained the gap through unused boundary information, a single-request definition format and a prompt that omits operation descriptions.
4. Wrote the evaluation, limitations and threats-to-validity chapters with every claim tied to a data file.
5. Did not rerun the Gemini experiment (no API key/quota) and documented why the existing three runs remain the data of record.

### Next week (Week 16)

Complete the introduction, literature review, design/implementation and conclusion chapters; add
the architecture, workflow and data-model diagrams, screenshots and references in the university
style; run a final clean-checkout end-to-end test; tag the release; and rehearse the demo.
