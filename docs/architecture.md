# Architecture

Status: **Week 13 baseline**. This document describes the target architecture and clearly marks
what exists today. The monorepo, PostgreSQL environment, and both Spring Boot applications exist.
`sample-api` has 15 documented endpoints, 30 manual tests, and a JaCoCo baseline. The assistant
backend creates projects, analyses OpenAPI specifications, generates/validates structured test
definitions with Gemini, supports review, and executes approved tests with REST Assured while
recording `test_executions`. Week 10 added a JaCoCo coverage pipeline; Week 11 added PIT mutation
testing for three service classes (43/48 killed, 89.58%, test strength 96%) and six controlled
defect patches, all detected by the manual suite. Week 12 added the repeatable full experiment;
Week 13 adds the React/Vite dashboard, project listing/detail and CORS. Week 14 adds the
evaluation page (coverage, mutation, defects, validity), a single readable API error shape,
PIT/defect metrics in `evaluation_reports` and setup/troubleshooting documentation. Weeks 3–14
are on the `develop` branch; `main` contains Weeks 1–2.

## 1. Purpose

The system generates API tests with an LLM and measures whether they are any good. It reads
an OpenAPI specification, asks Google Gemini for structured JSON test definitions, validates
them, converts approved definitions into REST Assured requests, executes them against a
sample API, and reports coverage, mutation score, detected defects, validity, and timing.

Research question: how effective is AI-assisted test generation compared with manual test
generation for Java REST APIs, in terms of coverage, fault detection, test validity, and
development time?

## 2. System context

```
User
 │  uploads OpenAPI spec, reviews tests, starts runs
 ▼
Browser dashboard (React/Vite, :5173)  ──HTTP/CORS──►
Assistant backend (Spring Boot, :8081) ──► Gemini API (external, free tier)
 │                                          returns JSON test definitions
 │  builds REST Assured requests
 ▼
Sample API (Spring Boot, :8080)  ◄── tests execute against it
 │
 ├── JaCoCo agent  → line/branch coverage
 └── PIT           → mutation score
```

The LLM never produces Java code that the system executes. It only returns data (test
definitions). Java code validates that data and builds the HTTP requests itself.

## 3. Components

| # | Component | Responsibility | Status |
|---|-----------|----------------|--------|
| 1 | React dashboard (`assistant-ui`) | Upload spec, generate, review, run, view results | Implemented Week 13 |
| 2 | Assistant backend | Projects, workflow coordination, REST API | Projects, list/detail, generate/review/execute, CORS |
| 3 | API Analyzer | Parse OpenAPI into endpoint models (Swagger Parser) | Implemented, Week 5 |
| 4 | AI Service | Prompt building, provider call, response parsing | Implemented Week 7 |
| 5 | Validation Engine | Schema check, endpoint/method allowlist, sanity checks | Implemented Week 8 |
| 6 | Execution Engine | Build REST Assured calls, run, record results | Implemented Week 9 |
| 7 | Evaluation Engine | JaCoCo, PIT, defect detection, timings | Coverage + PIT + defects + full experiment |
| 8 | PostgreSQL | Projects, endpoints, generations, tests, executions, reports | Running; `projects`/`api_endpoints` added Week 5 |
| 9 | Sample API | 10–15 endpoints used as the system under test | 15 documented endpoints, Weeks 2–4 |

## 4. Target data flow

1. **Create project** — `POST /api/projects`.
2. **Upload specification** — `POST /api/projects/{id}/specification`; the analyzer extracts
   endpoints, parameters, request schemas, required fields, and documented response statuses.
3. **Generate** — `POST /api/projects/{id}/generate`; the AI Service builds a prompt for one
   endpoint, calls the configured `AiProvider`, parses the JSON array, and stores the raw
   request/response in `test_generations`.
4. **Validate** — the Validation Engine checks required fields, types, category, endpoint and
   method allowlist, documented `expectedStatus`, body size, and duplicates. Invalid or
   duplicate definitions are stored with `INVALID` status and a reason, never deleted.
5. **Review** — `PUT /api/tests/{id}/review`; a human approves or rejects each valid test.
6. **Execute** — `POST /api/projects/{id}/execute`; the Execution Engine builds a REST Assured
   request from each approved definition, enforces the base URL allowlist, method allowlist,
   timeout, and request limit, then records expected vs actual status, duration, and result
   (`PASSED`, `FAILED`, `INVALID`, `ERROR`).
7. **Evaluate** — coverage (JaCoCo), mutation score (PIT), defect detection, validity rate,
   and timings are stored in `evaluation_reports` and exposed through
   `GET /api/projects/{id}/evaluation`.
8. **Report** — the dashboard displays results.

## 5. Monorepo layout

```
FinalProject/
├── sample-api/                  System under test (Spring Boot, :8080)
│   ├── src/main/java/com/example/sampleapi/
│   ├── src/main/resources/application.yml
│   └── pom.xml
├── assistant-backend/           Testing assistant (Spring Boot, :8081)
│   ├── src/main/java/com/example/assistant/
│   ├── src/main/resources/application.yml
│   └── pom.xml
├── assistant-ui/                React + Vite dashboard (:5173)
│   ├── src/api.js
│   ├── src/components/
│   └── src/pages/
├── docs/                        Architecture, literature notes, progress, later results
│   ├── architecture.md
│   ├── literature.md
│   └── progress.md
├── docker/
│   └── initdb/01-create-databases.sql
├── docker-compose.yml           PostgreSQL 16 with two databases
├── .gitignore
└── README.md
```

### 5.1 Sample API internals (implemented in Weeks 2–3)

Each resource follows the same structure:

```
HTTP request
   ▼
Controller  →  DTO validation (@Valid)
   ▼
Service (@Transactional)  →  business rules / uniqueness
   ▼
Repository (Spring Data JPA)  →  Entity
   ▼
PostgreSQL (sample_api)
```

- DTOs are Java records; entities never leave the service layer.
- Bean Validation rejects malformed input with `400 Bad Request`.
- Services own transaction boundaries and throw `ApiException` subclasses carrying the HTTP status.
- A single `@RestControllerAdvice` (`GlobalExceptionHandler`) renders every error with the same
  JSON body: `timestamp`, `status`, `error`, `message`, `path`, `details`.
- `PUT` is a full replacement; there is no `PATCH`.
- Exactly 15 endpoints are implemented: 4 users, 4 products, 4 orders, 3 authentication.
- Orders model `PENDING → PAID → SHIPPED`, with cancellation allowed before shipping.
- Authentication uses BCrypt password hashes and rotating opaque access/refresh tokens stored in
  `auth_sessions`; access tokens last 15 minutes, refresh tokens 7 days.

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
| POST | `/api/orders` | 201 | 400, 404, 409 |
| GET | `/api/orders/{id}` | 200 | 404 |
| PUT | `/api/orders/{id}` | 200 | 400, 404, 409 |
| POST | `/api/orders/{id}/cancel` | 200 | 404, 409 |
| POST | `/api/auth/register` | 201 | 400, 409 |
| POST | `/api/auth/login` | 200 | 400, 401 |
| POST | `/api/auth/refresh` | 200 | 400, 401 |

User rules: name not blank (≤120 characters); valid unique email (≤254 characters, stored
lowercase); age 1–120. Product rules: name not blank (≤120); optional description (≤500);
price ≥ 0 with at most 8 integer and 2 decimal digits; stock ≥ 0. Order rules: quantity 1–1000;
quantity cannot exceed stock; shipped orders cannot be cancelled or modified; quantity cannot
change after payment; status transitions are restricted. Authentication rules: unique account
email; password 8–72 characters hashed with BCrypt; invalid login or refresh token returns 401;
refresh tokens rotate. Full details are in `docs/sample-api-rules.md`.

Tests: `UserApiTest` covers the five required `POST /api/users` cases; `UserCrudApiTest` and
`ProductApiTest` cover user/product CRUD; `OrderApiTest` covers order lifecycle and conflict
rules; `AuthApiTest` covers register/login/refresh; `ErrorResponseTest` covers unified 404/405
responses; `ManualBoundaryTest` adds six boundary cases. The suite has 30 tests and runs against
the local `sample_api` database, cleaning its tables around each test.

### 5.2 API documentation and baseline (Week 4)

- `springdoc-openapi` 2.8.17 publishes `/v3/api-docs` and Swagger UI at `/swagger-ui.html`.
- Every controller and DTO is annotated with OpenAPI metadata: operation summaries, path
  parameters, request schemas, success responses, error status codes, and the shared
  `ErrorResponse` schema. A bearer-token security scheme is documented for future use.
- The generated specification is committed as `docs/openapi.json` (10 paths, 15 operations,
  12 schemas).
- The manual baseline is 30 JUnit 5 + REST Assured tests: the 24 Week 2–3 tests plus six
  boundary tests (age 1/120, zero price/stock, order quantity 1/1000, quantity 1001 rejection).
- JaCoCo 0.8.16 is bound to `verify` and generates HTML, XML, and CSV reports. The baseline is
  **94.24% line / 78.72% branch** coverage; see `docs/baseline.md` for per-package numbers and
  the uncovered-path list.
- Timing caveat: recorded authoring time is agent wall-clock, not human effort, and earlier
  Weeks 2–3 authoring durations were not instrumented.

### 5.3 Assistant API Analyzer (Week 5)

`assistant-backend` now has three cooperating pieces:

```
project package                       analyzer package                 endpoint package
Project / ProjectRepository           EndpointInfo                    ApiEndpoint
ProjectService  ───────────────────►  EndpointParameter               ApiEndpointRepository
ProjectController                     OpenApiAnalyzer
```

Upload flow:

1. `POST /api/projects` creates a project row.
2. `POST /api/projects/{id}/specification` receives the raw OpenAPI JSON.
3. `OpenApiAnalyzer` parses it with Swagger Parser 2.1.49 (`ParseOptions` default, custom
   `$ref` resolution) and returns one `EndpointInfo` per operation.
4. `ProjectService` deletes the project's previous endpoint rows and inserts the new ones in one
   transaction, so re-uploading a spec replaces rather than duplicates.
5. `GET /api/projects/{id}/endpoints` reads the rows and reconstructs `EndpointInfo` objects.

`EndpointInfo` contains `method`, `path`, `parameters` (name, location, required, schema type),
`requestSchema` (JSON node), `requiredFields`, and `responseStatuses`. OpenAPI 3.1 schemas are
serialized with `Json31`; 3.0 schemas use `Json`.

Persistence:

- `projects`: `id`, `name`, `description`, `created_at`.
- `api_endpoints`: `id`, `project_id`, `method`, `path`, `parameters_json`,
  `request_schema_json`, `required_fields_json`, `response_statuses_json`.
- Unique constraint on (`project_id`, `method`, `path`).
- JSON payloads are stored as PostgreSQL `TEXT`; the service serialises/deserialises with Jackson.

API surface: create project, upload specification, list endpoints. Invalid specifications return
400; an unknown project returns 404. There is no project-list endpoint yet.

Tests: 7 analyzer unit tests (4 parse `docs/openapi.json`; the others cover malformed/empty input
and a minimal OpenAPI 3.0 spec) plus 4 project API integration tests covering create → upload →
list, replacement on re-upload, 404, and 400.

## 6. Runtime topology (development)

| Service | Port | Database | Notes |
|---------|------|----------|-------|
| PostgreSQL | 5432 | — | Docker container `ai-testing-postgres` |
| sample-api | 8080 | `sample_api` | Spring Boot |
| assistant-backend | 8081 | `assistant_db` | Spring Boot |
| assistant-ui | 5173 | — | Vite dev server; calls the API at :8081 |

Both applications read connection details from environment variables, with local development
defaults. The Gemini API key is read from `GEMINI_API_KEY`; it is never committed.

## 7. Data model (partially implemented)

The schema follows the project documentation:

| Table | Main information | Status |
|-------|------------------|--------|
| `users` | Application users | Planned |
| `projects` | Testing projects | Implemented Week 5 |
| `api_endpoints` | Extracted method, path, parameters, schemas, responses | Implemented Week 5 |
| `test_generations` | Provider, model name, prompt version, raw response, duration, status | Implemented Weeks 6–7 |
| `test_cases` | Definition JSON, category, origin (`MANUAL` / `CLOUD_AI` / `LOCAL_AI`), validation/review status and reason | Implemented Weeks 7–8 |
| `test_executions` | Expected vs actual status, result, duration, run id | Implemented Week 9 |
| `evaluation_reports` | Line/branch coverage, mutation score, defects detected, validity rate, times | Coverage stored Week 10; PIT/defects in CSV Week 12; evaluation page Week 14 |

Relations: `users → projects → api_endpoints → test_cases → test_executions → evaluation_reports`.

The sample API keeps its own tables in the separate `sample_api` database: `users`,
`products`, `orders`, `accounts`, and `auth_sessions`. They are not part of the assistant
schema above. Orders store `userId` and `productId` values to keep the sample API simple; no
foreign keys are declared for those two columns.

`projects`, `api_endpoints`, `test_generations`, and `test_cases` JPA entities are implemented.
The remaining tables will be added in later weeks; `ddl-auto: update` manages the development
schema.

## 8. AI provider abstraction (implemented Week 6)

```java
public interface AiProvider {
    String generateTests(String prompt);
}
```

- `GeminiAiProvider` — the default provider (`@Profile("!mock-ai")`); all Gemini-specific code
  stays here.
- `MockAiProvider` — fixed JSON test definitions (`@Profile("mock-ai")`); used where a provider
  is needed without the network.
- `OllamaAiProvider` — optional local provider, later.

Gemini call:

```
POST {base-url}/v1beta/models/{model}:generateContent
Header: x-goog-api-key: <GEMINI_API_KEY>
Body:   {"contents":[{"parts":[{"text":"<prompt>"}]}]}
```

Behaviour:

- Default model: `gemini-3.5-flash-lite`; the older `gemini-2.5-flash` returned 404 for the
  project key, so the default was updated after a live check.
- Model, base URL, timeout, max retries, retry delays, and inter-request delay come from
  `assistant.ai.gemini.*` in `application.yml`; the key is `${GEMINI_API_KEY:}`.
- `RestClient` with connect/read timeouts; no API key in URLs or logs; `GeminiProperties.toString`
  redacts the key.
- HTTP 429 is retried with exponential backoff, capped by `retry-max-delay`; every attempt is
  saved in `test_generations` with status `RATE_LIMITED`.
- Transient HTTP 5xx responses are retried with the same backoff; attempts are saved with status
  `ERROR`, and a recovered call ends with a later `SUCCESS` row.
- Other HTTP errors, network errors, empty/invalid responses, and missing text are saved with
  status `ERROR` and surface as `AiProviderException`.
- Successful attempts are saved with status `SUCCESS`; the response text is returned.
- A minimum `request-delay` is enforced between request starts across calls.
- A live manual test (`GeminiManualCall`, not matching Surefire's `*Test` pattern) is tagged
  `manual`, excluded from the normal suite, and gated on `GEMINI_API_KEY`. It was run
  successfully with `gemini-3.5-flash-lite` and returned `GEMINI_OK`. The default suite never
  calls Google.
- On this machine, Java also needed a truststore containing the corporate root CA; curl worked
  without it. The truststore is environment configuration, not project code.

Recording table `test_generations`: provider, model name, prompt version, prompt, request body,
raw response, duration, status (`SUCCESS` / `RATE_LIMITED` / `ERROR`), created timestamp.
Project/endpoint association is still pending.

### 8.1 Prompting and structured generation (Week 7)

```
AiService.generateForEndpoint(projectId, endpoint)
   │
   ├─ PromptTemplate (v1) ── prompts/v1/generate-tests.txt
   ├─ AiProvider.generateTests(prompt, "v1")
   │     └─ Gemini request: responseMimeType=application/json
   │                        responseJsonSchema=prompts/v1/test-definitions-schema.json
   ├─ TestDefinitionParser → List<TestDefinition>
   └─ TestCaseWriter → test_cases (origin CLOUD_AI, validation/review PENDING)
```

- One endpoint per AI request; no whole-project prompts.
- The v1 prompt instructs the model to act as an experienced Java API tester, cover positive,
  missing-field, invalid-format, boundary, and duplicate/conflict cases, and avoid inventing
  endpoints, fields, rules, or statuses.
- The response schema is an array of test-definition objects with `testName`, `description`,
  `method`, `endpoint`, `requestBody`, `expectedStatus`, and `category`.
- Gemini 3.5 uses `responseJsonSchema` (JSON Schema 2020-12), which supports arbitrary request
  body objects; `responseSchema` rejected `additionalProperties`.
- `test_generations.prompt_version` is set to `v1` for every attempt.
- `test_cases` stores the definition JSON, denormalised name/method/endpoint/category, origin
  `CLOUD_AI`, prompt version `v1`, and the validation/review status.
- If parsing fails, the raw generation remains stored and no test cases are written.
- Live verification: 4 endpoints → 4/4 parsed (100%), 20 definitions saved.

### 8.2 Validation and review (Week 8)

```
POST /api/projects/{id}/generate
   │
   ├─ for each stored ApiEndpoint (one Gemini request each)
   │     PromptTemplate → Gemini → TestDefinitionParser
   ├─ TestCaseValidator
   │     required fields / types / category
   │     method + path allowlist from api_endpoints
   │     expectedStatus from documented responseStatuses
   │     request body object + 16 KB limit
   │     duplicate key over existing VALID tests and current batch
   └─ TestCaseWriter → test_cases
         VALID or INVALID + validationReason; review PENDING
```

Validation rules:

- required fields and types: `testName`, `description`, `method`, `endpoint`, `requestBody`,
  `expectedStatus`, `category`
- `category` must be `POSITIVE`, `NEGATIVE`, or `BOUNDARY`
- method + endpoint must exist in the project's analysed endpoints
- `expectedStatus` must be documented for that operation
- `requestBody` must be a JSON object and at most 16 KB
- duplicates are compared by method, endpoint, expected status and canonical request-body JSON
  against existing VALID tests and earlier definitions in the same batch
- invalid and duplicate definitions are stored with `validationStatus=INVALID` and a clear
  `validationReason`; they are never deleted
- review can set `APPROVED` or `REJECTED`; only `VALID` tests can be approved, while `REJECTED`
  is allowed for any test; `PENDING` is not an allowed review decision

REST workflow:

| Method | Path | Result |
|--------|------|--------|
| POST | `/api/projects/{id}/generate` | `GenerationSummary` with endpoint/generated/valid/invalid counts and failures |
| GET | `/api/projects/{id}/tests` | list of `TestCaseResponse` with definition, statuses and reason |
| PUT | `/api/tests/{id}/review` | updated `TestCaseResponse` |

The generate endpoint processes all stored endpoints sequentially and catches per-endpoint
failures, so a Gemini error on one endpoint does not discard tests generated for the others.
The live two-endpoint run generated 7 definitions, all VALID, with no failures; one test was
approved. Invalid retention and blocked approval are covered by the REST integration test.

### 8.3 Execution engine (Week 9)

```
POST /api/projects/{id}/execute
   │
   ├─ select test_cases where review = APPROVED and validation = VALID
   ├─ reject if none
   ├─ reset sample_api database (TRUNCATE ... RESTART IDENTITY CASCADE)
   ├─ re-check method + path against api_endpoints
   ├─ build a REST Assured request (Java, not AI code)
   │     base URL, JSON body, request timeout, request limit
   ├─ compare actual status with expected status
   └─ save TestExecution
         expectedStatus, actualStatus, result, durationMs, errorMessage, runId
```

Configuration:

| Property | Default | Purpose |
|----------|---------|---------|
| `assistant.sample-api.base-url` | `http://localhost:8080` | target sample API |
| `assistant.sample-api.db-url` | `jdbc:postgresql://localhost:5432/sample_api` | reset database |
| `assistant.sample-api.request-timeout` | `10s` | connect/read timeout |
| `assistant.sample-api.max-requests` | `100` | maximum tests per run |

Rules:

- only approved and valid tests execute; pending, rejected or invalid tests are excluded
- the execution engine never runs LLM-generated code; it builds every HTTP request itself
- endpoint/method allowlist is re-checked before each request
- the sample database is reset before every run for repeatability
- tests beyond `max-requests` are counted as `skipped`
- `PASSED` means actual status equals expected; `FAILED` means a different status;
  `INVALID` means the stored definition or allowlist failed; `ERROR` means timeout/network/other
  request failure
- `GET /api/projects/{id}/results` returns all execution rows across runs with their `runId`

Live verification: two approved tests (correct 400 expectation and deliberately wrong 201
expectation) were executed twice. Both runs returned 1 PASS and 1 FAIL, with actual status 400;
the timeout → ERROR path was verified against a local slow stub with a 300 ms timeout.
The database reset is destructive for the sample API tables, so it must not target data that
needs to be retained.

### 8.4 Coverage measurement (Week 10)

`scripts/run-coverage.sh` is the repeatable pipeline:

```
manual suite:  mvn clean verify
               └─ target/site/jacoco/jacoco.xml
AI suite:      sample-api + JaCoCo agent (output=tcpserver)
               └─ POST /api/projects/{id}/execute
               └─ jacococli dump
               └─ jacococli report → HTML/XML/CSV
both:          POST /api/projects/{id}/evaluation
               GET  /api/projects/{id}/evaluation
               docs/results/coverage.md
```

Why TCP-server mode: the sample API is stopped after the AI run, and a normal agent shutdown
hook did not fire reliably on Windows when the process was killed. The script dumps coverage
explicitly while the agent is still running.

`evaluation_reports` stores approach, covered/missed lines, covered/missed branches, percentages
and timestamp. Since Week 14 it also accepts optional PIT kills/total and detected/total defect
counts, and GET derives validity (`validTests / generatedTests`) from `test_cases` of the same
origin. A new report for the same project and approach replaces the previous one; GET returns the
current manual and AI reports. The script also writes overall and per-class tables to
`docs/results/coverage.md`.

Current comparison:

| Suite | Line | Branch |
|-------|-----:|-------:|
| Manual (30 tests) | 94.24% | 78.72% |
| Gemini (4 approved product tests) | 31.70% | 6.38% |

The AI suite is partial: one endpoint generation hit a transient Gemini 503, so the users
endpoint was not included. This is documented as a limitation rather than treated as a valid
full-suite comparison. The manual result matches the Week 4 baseline.

Prerequisites: project with approved VALID tests, Docker/PostgreSQL, ports 8080/8081/6300 free,
and a clean sample API database state. The execution engine resets the sample database, so the
script is for the controlled test environment only.

### 8.5 Mutation testing and controlled defects (Week 11)

PIT is isolated in the `mutation` Maven profile so normal builds do not pay the cost:

```bash
cd sample-api
./mvnw -B -ntp -Pmutation test-compile org.pitest:pitest-maven:mutationCoverage
```

Target classes: `UserService`, `ProductService`, `OrderService`.
Target tests: user, product, order and manual boundary REST Assured tests.

| Metric | Result |
|--------|-------:|
| Generated mutations | 48 |
| Killed | 43 |
| Survived | 2 |
| No coverage | 3 |
| Mutation score | 89.58% (PIT rounds to 90%) |
| Test strength | 96% |
| Run time | ~20 seconds |

Per class: UserService 100% (10/10), ProductService 90.91% (10/11), OrderService 85.19% (23/27).
Two OrderService mutants survived and two had no coverage; one ProductService mutant had no
coverage. The full report is `docs/results/mutation.md`.

Controlled defects are stored as six patch files in `docs/defects/`, documented in
`docs/defects.md`. `scripts/run-defects.sh`:

1. verifies a clean `sample-api/src` and healthy PostgreSQL;
2. applies one patch with `git apply`;
3. runs the manual suite;
4. records `Detected: Yes/No` and duration;
5. reverts the patch with `git apply -R`.

Result: **6/6 defects detected** (age minimum, age maximum, duplicate-status code, shipped-order
cancellation, stock check, invalid status transition). The table is in
`docs/results/defect-detection.md`; per-defect logs are in `sample-api/target/defect-*.log`.
Defects are never committed as application code.

Limitations: PIT covers only three service classes, the mutation result is for the selected
manual tests (not the AI suite), and mutation/defect metrics are recorded in the Week 12 CSV. Since
Week 14 they can also be stored in `evaluation_reports` (optional `mutationKilled`/`mutationTotal`
and `defectsDetected`/`defectsTotal`) and shown on the dashboard; the experiment CSV remains the
per-run source of truth because a report keeps only the latest value per approach.

### 8.6 Full experiment runner (Week 12)

`scripts/run-experiment.py` orchestrates the whole comparison rather than relying on separate
manual commands:

```
Approach A (manual)
  mvn clean verify             → 30 tests, JaCoCo XML
  PIT mutation profile         → mutation score
  scripts/run-defects.sh       → six controlled defects

Approach B (Gemini, 3 runs)
  create project + upload full docs/openapi.json
  POST /generate               → raw definitions, failures and timings
  classify VALID / duplicate / unsupported / schema-invalid
  auto-approve VALID rows      → experiment-only review policy
  start sample-api + JaCoCo agent
  POST /execute                → passed/failed/error + line/branch coverage
  for each defect patch:
    git apply → mvn package → POST /execute → compare failing test IDs
    git apply -R → clean rebuild
  write row to docs/results/experiment.csv
```

The runner writes one row per approach and run. It records model name and prompt version,
generation/execution/development seconds, schema-valid/unsupported/duplicate counts, execution
results, coverage, mutation (manual only), defect count and failed generation endpoints. Failed
generations are retained as data rather than dropped. Per-defect detail is written incrementally
to `docs/results/experiment-defects.csv`.

Two execution details matter for interpretation:

- Gemini transient 5xx responses are retried, so a run can recover instead of losing an endpoint.
- Test definitions contain endpoint templates, not path-parameter values. The execution engine
  substitutes `1` for path placeholders (for example `/api/users/{id}` becomes `/api/users/1`).
  This gives every generated test a deterministic request while keeping the spec allowlist on the
  original template.

The experiment uses full 15-endpoint generation and auto-approval only for the experiment; the
normal workflow still requires manual review. Mutation is not measured for the AI suite because
the generated tests are HTTP-level definitions, not JUnit targets for PIT.

Result: manual 94.24% line / 78.72% branch, 89.58% mutation and 6/6 defects; Gemini averaged
58.12% line / 16.06% branch and 1/6 defects across three runs.

### 8.7 React dashboard (Week 13)

`assistant-ui/` is a React 19 + Vite 8 application. Routing uses React Router; all HTTP calls go
through one `src/api.js` module. The browser never validates definitions, builds requests or
decides pass/fail.

Pages:

```
/                                  project list + create
/projects/:id/specification        file upload, JSON preview, endpoint count
/projects/:id/endpoints            extracted method/path/required/parameters/responses
/projects/:id/generate             generation summary, failures, link to review
/projects/:id/tests                filter, approve/reject, definition JSON
/projects/:id/run                  approved count, execute action, execution summary
/projects/:id/results              latest/previous run, result table and counts
```

The project shell fetches project detail and shows a six-step navigation. Error bodies from the
backend are displayed through a reusable status component. The Vite dev server runs on port 5173.
The backend `WebConfig` allows the two local Vite origins for `/api/**`, configurable with
`ASSISTANT_CORS_ORIGINS`.

The UI is verified in two ways: `npm run build` produces the production bundle, and a Playwright
smoke flow (mock AI profile) creates a project, uploads `docs/openapi.json`, browses 15 endpoints,
generates, approves the valid definition, runs it against the sample API and sees a PASSED result.
A screenshot is stored at `docs/results/week13-ui-results.png`.

## 9. Trust boundaries and safety rules

| Risk | Control |
|------|---------|
| LLM returns executable code | Output is data only; Java builds every request |
| Hallucinated endpoints | Analyzer allowlist of method + path from the uploaded spec |
| Invalid/non-JSON model output | Response schema, strict parser, raw generation retained on parse failure |
| Hallucinated business rules | Prompt forbids invention; structural validation is implemented; semantic accuracy is measured in the experiment |
| Undocumented status codes | `expectedStatus` must be documented for that operation |
| Huge or malformed payloads | JSON object check, 16 KB body limit, request timeout |
| Duplicate tests | Canonical method/endpoint/status/body key against VALID tests and current batch; duplicates stored INVALID |
| Unsafe approval | Only VALID tests can be approved; any test can be rejected |
| Unsafe execution | Only approved + valid tests; endpoint allowlist; configured base URL; timeout; request limit |
| Destructive reset | Sample API tables are truncated before every run; documented as dev-only |
| Browser access | CORS allows only configured Vite origins; no credentials; API still validates every input |
| Secrets exposure | API key from environment variable only; header-based; `.env` ignored |
| Rate limits / transient failures | HTTP 429 and 5xx retried with exponential backoff; every attempt recorded |
| Silent data loss | Invalid/duplicate definitions persisted with status and reason |
| Unrepeatable runs | Database reset before execution; raw generations stored; 3+ runs |
| Password leakage | Passwords stored only as BCrypt hashes and never returned by any endpoint |
| Refresh-token replay | Refresh tokens rotate; the old session is revoked and reuse returns 401 |
| Error leakage | One error format; unexpected 500s return a generic message and log the stack trace |

A failed test is not automatically a product defect: it may be a wrong AI expectation.
Results are classified as `PASSED`, `FAILED` (needs review), `INVALID`, or `ERROR`.

## 10. Evaluation design (implemented Week 12)

Compare A manual tests and B Gemini-generated tests on the same sample API, database state and
six injected defects. Metrics: JaCoCo line/branch coverage, PIT mutation score (manual only),
defects detected, test validity, failed generations, and generation/execution/development time.
Gemini generation was repeated three times because output varies. The optional local Ollama
approach (C) was not implemented because the cloud comparison already met the brief and the
schedule did not require it.

The raw result is `docs/results/experiment.csv`; the narrative summary and limitations are in
`docs/results/experiment.md`; per-defect detail is in `docs/results/experiment-defects.csv`.

## 11. Week 1 decisions

| Decision | Rationale |
|----------|-----------|
| One PostgreSQL instance, two databases | Keeps the sample API's test data isolated from assistant data while using one Docker service. |
| Spring Boot 3.5.16, Java 17 target | Current Spring Boot 3.x line; Java 17 is the project baseline and runs on newer JDKs. |
| Ports 8080 (sample) and 8081 (assistant) | Both can run at the same time during development. |
| Environment variables with dev defaults | Local setup works immediately; production secrets can override without code changes. |
| Maven Wrapper committed | Build works on machines without a global Maven installation. |
| No controllers/entities in Week 1 | Matches the Week 1 brief; domain code begins in Week 2. |
| Human review before execution | AI output is untrusted; review is part of the research design. |

## 12. Week 2 decisions

| Decision | Rationale |
|----------|-----------|
| DTO records at the controller boundary | Keeps entities out of the API and makes validation rules explicit. |
| Services own transactions and uniqueness checks | Controllers stay thin; business rules are testable in one place. |
| Emails normalised to lowercase | Makes uniqueness case-insensitive and consistent with the database constraint. |
| `PUT` performs a full replacement | Simple, predictable semantics for generated tests. |
| Eight endpoints in Week 2, not ten | Leaves room for orders and auth to reach the required 10–15 endpoints in Week 3. |
| Integration tests against local PostgreSQL | Exercises the real database constraint; a dedicated test database is a later improvement. |
| Five required POST tests plus two CRUD flow tests | Matches the brief and verifies every endpoint, not only creation. |

## 13. Week 3 decisions

| Decision | Rationale |
|----------|-----------|
| Exactly 15 endpoints | Meets the 10–15 target: 4 users, 4 products, 4 orders, 3 auth. |
| Order status model `PENDING → PAID → SHIPPED`, plus `CANCELLED` | Gives testable lifecycle rules, especially "a shipped order cannot be cancelled". |
| No stock decrement on order creation/cancellation | Keeps order tests independent and repeatable; stock is only validated. |
| Order stores a unit-price snapshot | Totals stay stable if the product price later changes. |
| Separate `accounts` table for authentication | Week 2 domain users do not have passwords or a login flow; separating avoids weakening their contract. |
| BCrypt via `spring-security-crypto` | Standard password hashing without pulling in the full security filter chain. |
| Opaque UUID access/refresh tokens stored in `auth_sessions` | No JWT library needed; refresh rotation and revocation are easy to demonstrate. |
| Single `GlobalExceptionHandler` and `ApiException` base | Guarantees one error shape for validation, 404, 409, 401, 405, and 500. |
| Validation `details` array | Gives clients field-level reasons while keeping the top-level shape stable. |
| Week 3 on `develop` | Keeps `main` at the verified Week 2 state until review/merge. |

## 14. Week 4 decisions

| Decision | Rationale |
|----------|-----------|
| springdoc-openapi 2.8.17 | Compatible with Spring Boot 3.5 and generates OpenAPI 3 + Swagger UI. |
| Explicit annotations on every operation and DTO | Status codes, request schemas, and the error schema are documented rather than guessed by the generator. |
| Commit `docs/openapi.json` | The API Analyzer in Week 5 needs a stable specification to parse and test against. |
| Reference `ErrorResponse` from every error response | Keeps the published contract aligned with the runtime error shape. |
| 30-test manual baseline (24 existing + 6 boundary tests) | Reaches the 25–30 target and covers positive, negative, and boundary cases. |
| JaCoCo bound to `verify` with HTML/XML/CSV | One command produces the coverage evidence; CSV is easy to parse for later reports. |
| Record coverage and timing caveats in `docs/baseline.md` | The baseline must be reproducible and honest about agent-authored timing. |
| No mutation testing yet | PIT is scheduled for Week 11; keep the Week 4 baseline focused on coverage. |

## 15. Week 5 decisions

| Decision | Rationale |
|----------|-----------|
| Swagger Parser 2.1.49 | Handles both OpenAPI 3.0 and 3.1, including the committed 3.1 sample spec. |
| `EndpointInfo` with a `JsonNode` request schema | Keeps the schema structured for the API response and later AI prompts instead of a quoted string. |
| Store list/schema fields as JSON `TEXT` columns | Avoids extra join tables for parameters, required fields, and statuses at this stage. |
| Unique (`project_id`, `method`, `path`) constraint | Guarantees no duplicate operations per project. |
| Upload replaces existing endpoints in one transaction | Re-uploading a changed spec is idempotent and cannot leave stale operations. |
| Raw OpenAPI JSON body instead of multipart | The spec is already JSON and is easy to send from curl, tests, and the future UI. |
| 3.1 schemas serialized with `Json31` | Preserves JSON Schema 2020-12 type information that plain `Json` dropped. |
| 7 analyzer tests + 4 project API tests | Unit coverage of parsing (3.0 and 3.1) and end-to-end coverage of database persistence and REST responses. |
| No project-list endpoint yet | Week 5 asks only for create, upload, and list endpoints; the UI will need a list later. |

## 16. Week 6 decisions

| Decision | Rationale |
|----------|-----------|
| `AiProvider` as the only AI entry point | Keeps Gemini-specific code isolated and allows a mock/local provider later. |
| `GeminiAiProvider` default, `MockAiProvider` under `mock-ai` | The normal suite can use a stub profile without changing production wiring. |
| Spring `RestClient` with explicit timeouts | Standard Spring HTTP client; no extra HTTP library; timeouts are configuration. |
| API key sent in `x-goog-api-key` header | Avoids putting the secret in URLs/logs; key is redacted from `toString`. |
| Retry only HTTP 429 with exponential backoff | Matches the free-tier rate-limit failure mode without hiding real request errors. |
| Persist every attempt in `test_generations` | Captures raw request/response and status for reproducibility and evaluation, including failures. |
| Enforce a configurable inter-request delay | Reduces rate-limit bursts and makes request pacing explicit. |
| Manual live test tagged `manual` and env-gated | Keeps the normal suite offline while providing a real-call check when a key is available; verified with `gemini-3.5-flash-lite`. |

## 17. Week 7 decisions

| Decision | Rationale |
|----------|-----------|
| Prompt templates as classpath files under `prompts/v1` | Versioned, reviewable prompts; the version is recorded with every generation. |
| Explicit v1 prompt rules | Covers positive, missing-field, invalid-format, boundary, and duplicate cases while forbidding invented endpoints/rules. |
| `responseJsonSchema` instead of `responseSchema` | Gemini 3.5 accepted JSON Schema 2020-12 with arbitrary request-body objects; `responseSchema` rejected `additionalProperties`. |
| Fixed test-definition array schema | Predictable shape for parsing and later validation; the request body remains an arbitrary JSON object. |
| One endpoint per AI request | Keeps prompts small and matches the weekly brief; the service loops in the caller. |
| `TestDefinition` + strict parser | Converts Gemini text into typed objects; code-fence tolerance is a small robustness measure. |
| Introduce `test_cases` with `PENDING` statuses | Persists results immediately; Week 8 adds validation/review transitions without changing the schema. |
| Separate `TestCaseWriter` transaction | A parse/save failure cannot roll back the already-recorded `test_generations` evidence. |
| Prompt version stored in both tables | Makes generated test cases traceable to the exact prompt version. |
| Live 4-endpoint run | 4/4 responses parsed (100%), 20 definitions saved; meets the ≥90% criterion. |

## 18. Week 8 decisions

| Decision | Rationale |
|----------|-----------|
| Validation after parsing, before persistence | Prevents unsupported or malformed definitions from entering the valid test set. |
| Store invalid tests with `INVALID` and a reason | Keeps the failure in the evaluation data instead of silently dropping it. |
| Endpoint/method allowlist from `api_endpoints` | Tests cannot target operations outside the uploaded specification. |
| Documented-status allowlist | Prevents the model from inventing response codes. |
| Canonical JSON duplicate key | Catches duplicates even when object property order differs. |
| Compare duplicates against VALID tests and the current batch | Avoids duplicate valid work while allowing correction of previously invalid tests. |
| Only VALID tests can be approved | Review cannot move an unsupported test into the executable set. |
| Sequential generate endpoint with per-endpoint failure list | A single Gemini failure does not discard results from other endpoints. |
| Separate test-case response with definition JSON | The UI can show the original definition, validation reason and review status. |
| Live REST chain | 2 endpoints → 7 definitions, all VALID; one approved. |

## 19. Week 9 decisions

| Decision | Rationale |
|----------|-----------|
| Execute only approved + valid tests | Review and validation are the safety gate; pending/rejected/invalid tests never run. |
| Re-check endpoint/method allowlist at execution | Defends against stale or manually altered test cases. |
| Build requests in Java with REST Assured | The LLM supplies data only; no generated code is executed. |
| Truncate sample API tables before every run | Makes data-dependent results repeatable; documented as destructive. |
| Use JDBC for the reset | The assistant owns the sample DB URL and can reset it without adding an admin endpoint to the sample API. |
| Configurable timeout and request limit | Protects the assistant from slow or excessive runs. |
| Store a run UUID and result per execution | Groups runs and supports PASSED/FAILED/INVALID/ERROR reporting. |
| Return all executions from the results endpoint | Preserves history for repeatability and evaluation; UI filtering comes later. |
| Timeout test uses a local slow stub | Proves timeout → ERROR without adding a slow endpoint to the 15-endpoint sample API. |
| Live two-run check | Both runs produced 1 PASS and 1 FAIL, demonstrating repeatability. |

## 20. Week 10 decisions

| Decision | Rationale |
|----------|-----------|
| Measure manual coverage through the existing Maven JaCoCo setup | Reuses the verified 30-test baseline instead of duplicating it. |
| Measure AI coverage with a separate JaCoCo agent | Keeps coverage collection independent of the manual test lifecycle. |
| Run the agent in TCP-server mode and dump explicitly | A Windows process kill did not reliably run the agent shutdown hook; explicit dump produced valid `.exec` data. |
| Store line and branch coverage per approach | Supports direct manual versus AI comparison in `evaluation_reports`. |
| Replace the previous report for the same project/approach | Avoids stale duplicate reports after a failed or repeated run. |
| Generate overall and per-class tables | Shows where the AI suite misses coverage, not just one headline number. |
| Keep the partial AI suite result | The users endpoint hit a transient 503; reporting only the successful product suite would overstate the result. |
| Script accepts a project ID | Generation is a separate step; coverage measures an approved suite rather than mixing concerns. |
| Require ports 8080/8081/6300 to be free | The script starts/stops the apps and agent deterministically. |
| Current result | Week 10 partial: AI 31.70%/6.38% (4 product tests); Week 12 full experiment: Gemini average 58.12%/16.06%. |

## 21. Week 11 decisions

| Decision | Rationale |
|----------|-----------|
| Put PIT in a separate Maven profile | Keeps normal builds/tests fast; mutation runs are explicit. |
| Target three service classes only | Gives a meaningful score in ~20 seconds instead of mutating the whole application. |
| Use JUnit 5 PIT plugin | The manual suite is JUnit 5 + REST Assured. |
| Keep the manual suite as target tests | The brief asks for a manual-suite mutation score. |
| Six small, independent defect patches | Each maps to a known test and can be applied/reverted safely. |
| Apply/revert with `git apply` in a script | Reproducible, auditable and leaves the source clean. |
| Require a clean source tree and healthy DB | Prevents a failed run from being mistaken for a detected defect. |
| Document PIT and defect results in `docs/results/` | Makes the evidence visible without storing misleading summary data. |
| Record experiment metrics in CSV; keep `evaluation_reports` coverage-only | The Week 12 runner needs per-run detail that the report schema did not model then; Week 14 added optional mutation/defect columns for the dashboard while the CSV stays the per-run record. |

## 22. Week 12 decisions

| Decision | Rationale |
|----------|-----------|
| Automate the experiment in Python | JSON, CSV, process control and XML parsing are clearer than a large shell script. |
| Run the full 15-endpoint specification three times | Meets the repeated-generation requirement and exposes transient provider failures. |
| Auto-approve VALID tests in the experiment | Removes reviewer variance and makes repeated runs comparable; the normal workflow still requires review. |
| Keep failed generations in the CSV | The brief asks for failed generations; hiding them would bias the validity result. |
| Retry 5xx as well as 429 | A transient Gemini 503 was already observed; retrying recovered the endpoint where possible. |
| Substitute `1` for path placeholders | Test definitions have no path-parameter values; this keeps requests executable and deterministic. |
| Rebuild and restart the sample API per defect | A source patch must be compiled before its effect can be measured. |
| Compare failing test IDs before/after a patch | More precise than treating any failure as detection when the AI suite already has baseline failures. |
| Leave AI mutation score as `NA` | PIT mutates Java classes and needs JUnit tests, not HTTP definitions. |
| Write defect detail incrementally | A long run can be interrupted without losing already measured defect results. |

## 23. Week 13 decisions

| Decision | Rationale |
|----------|-----------|
| React + Vite rather than a heavier framework | Matches the brief, starts fast and keeps the build small. |
| One `api.js` fetch layer | Keeps HTTP/error handling in one place and prevents business logic leaking into pages. |
| Add project list/detail endpoints | The list page needs them; detail keeps a direct project URL usable. |
| Enable CORS only for Vite origins | The browser needs cross-origin access, but arbitrary sites must not call the API. |
| Auto-load project detail in a route layout | Every workflow page has the project name and a consistent step navigation. |
| Use a mock-AI smoke flow for UI verification | Proves the complete browser workflow without depending on Gemini quota. |
| Keep error text from the backend | Users see validation, conflict and provider messages rather than generic failures. |
| Keep result filtering/grouping client-side | It is presentation only; execution data stays authoritative in the backend. |

## 24. Deliberately not implemented yet

- Importing `docs/results/experiment.csv` into the dashboard; reports are posted per approach and
  keep only the latest value.
- Mutation testing for the AI suite.
- Asynchronous generation/execution jobs, progress, cancellation and a run queue.
- Automatic retries of failed tests and classification of a failure as a product defect versus a wrong AI expectation.
- Server-side result pagination and latest-run-only endpoints; the UI groups results client-side.
- Generation-to-test-case linkage and project/endpoint association in `test_generations`.
- Semantic validation of AI-invented business rules beyond structural checks; the experiment measures this.
- Local Ollama provider (bonus, only if schedule allows).
- Corporate TLS truststore setup: environment-specific and not part of the application code.
- Token validation on protected endpoints: authentication is a standalone workflow for now.
- Stock reservation/decrement and payment processing: deliberately simplified.
