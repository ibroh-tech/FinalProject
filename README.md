# AI-Powered Software Testing Assistant

Dissertation project by Ibrohim. The assistant reads an OpenAPI specification, asks an LLM
(Google Gemini) for structured JSON test definitions, validates them, executes them with
REST Assured against a sample Spring Boot API, and evaluates the result with JaCoCo and PIT.

**Current status: Week 15 complete on the `develop` branch** — the experiment has been analysed
and written up. `scripts/analyze-experiment.py` validates the raw CSV files (25 consistency checks),
writes `docs/results/week15-summary.md` with mean/range tables plus missing-value and outlier
analysis, and renders four charts under `docs/results/charts/`. The dissertation drafts in
`docs/dissertation/` cover the evaluation chapter, limitations and threats to validity, with every
number traced to a data file. Headline results: manual **94.24% line / 78.72% branch** coverage,
**89.58%** mutation and **6/6** defects; Gemini **58.12% / 16.06%** coverage and **1/6** defects in
each of three runs. All **52 backend tests** pass; the UI production build and a browser flow pass.
`main` contains Weeks 1–2, and Weeks 3–15 are on `develop`.

## Repository layout

```
FinalProject/
├── sample-api/          Spring Boot app under test (port 8080)
├── assistant-backend/   Spring Boot testing assistant (port 8081)
├── assistant-ui/        React + Vite dashboard (port 5173)
├── docs/                architecture, literature notes, weekly progress
├── docker/initdb/       PostgreSQL init script (creates both databases)
├── docker-compose.yml   PostgreSQL 16 development database
└── README.md
```

The dashboard calls only the assistant REST API; no validation, generation or execution logic lives
in the browser. See [`assistant-ui/README.md`](assistant-ui/README.md) for its local setup.

## Prerequisites

| Tool           | Version used |
|----------------|--------------|
| JDK            | 17 or newer (built and verified with JDK 25) |
| Docker Desktop | with Docker Compose v2+ |
| Git            | any recent version |
| Node.js        | 20.19+ (built with Node 26) and npm |
| Maven          | optional — Maven Wrapper (`mvnw` / `mvnw.cmd`) is included in both projects |
| Python         | 3.10+ for the experiment and analysis scripts; `pillow` is needed for the Week 15 charts |

## 1. Start PostgreSQL

From the repository root:

```bash
docker compose up -d
docker compose ps
```

The init script creates two databases on the same PostgreSQL instance:

| Database         | Used by           | Local URL |
|------------------|-------------------|-----------|
| `sample_api`     | sample-api        | `jdbc:postgresql://localhost:5432/sample_api` |
| `assistant_db`   | assistant-backend | `jdbc:postgresql://localhost:5432/assistant_db` |

Check the databases:

```bash
docker compose exec postgres psql -U postgres -d sample_api -c "SELECT current_database();"
docker compose exec postgres psql -U postgres -d assistant_db -c "SELECT current_database();"
```

The init script only runs the first time the volume is created. To recreate the databases
from scratch (this deletes local development data):

```bash
docker compose down -v
docker compose up -d
```

## 2. Build both applications

Windows (PowerShell or cmd):

```powershell
cd sample-api
.\mvnw.cmd clean package

cd ..\assistant-backend
.\mvnw.cmd clean package
```

Bash / Git Bash / macOS / Linux:

```bash
cd sample-api && ./mvnw clean package
cd ../assistant-backend && ./mvnw clean package
```

## 3. Run both applications

Open two terminals.

```powershell
# Terminal 1
cd sample-api
.\mvnw.cmd spring-boot:run

# Terminal 2
cd assistant-backend
.\mvnw.cmd spring-boot:run
```

Expected startup evidence:

- `HikariPool-1 - Start completed.` — the app connected to PostgreSQL.
- `Tomcat started on port 8080 (http)` for sample-api.
- `Tomcat started on port 8081 (http)` for assistant-backend.

There are no endpoints on `/`, so it returns a 404. The API lives under `/api/users`,
`/api/products`, `/api/orders`, and `/api/auth` (see below).

Stop the applications with `Ctrl+C`. Stop the database with `docker compose down`
(add `-v` only if you also want to delete the data volume).

## 4. Run the dashboard

With PostgreSQL, `sample-api` and `assistant-backend` running:

```bash
cd assistant-ui
npm install
npm run dev
```

Open `http://localhost:5173`. The browser calls `http://localhost:8081`; the backend CORS
defaults allow `http://localhost:5173` and `http://127.0.0.1:5173`. Override the API URL with
`VITE_API_BASE_URL` and the backend origins with `ASSISTANT_CORS_ORIGINS` when needed.

The complete UI flow is: create project → upload `docs/openapi.json` → browse endpoints →
generate → approve valid tests → run approved tests → inspect results → compare coverage,
mutation, defect and validity metrics on the evaluation page. For a local UI check without a
Gemini key, start the backend with `--spring.profiles.active=mock-ai`.

Dashboard-facing project endpoints:

| Method | Path | Purpose |
|--------|------|---------|
| GET | `/api/projects` | List projects for the project page |
| GET | `/api/projects/{id}` | Load one project directly by URL |
| POST | `/api/projects` | Create a project |
| GET | `/api/projects/{id}/evaluation` | Load coverage, mutation, defect and validity metrics |

Production build:

```bash
cd assistant-ui
npm run build
```

The output is written to `assistant-ui/dist/`. See [`assistant-ui/README.md`](assistant-ui/README.md)
for details.

## Sample API endpoints (Week 3)

| Method | Path | Success | Errors |
|--------|------|---------|--------|
| POST | `/api/users` | 201 | 400 invalid body, 409 duplicate email |
| GET | `/api/users/{id}` | 200 | 404 not found |
| PUT | `/api/users/{id}` | 200 | 400, 404, 409 duplicate email |
| DELETE | `/api/users/{id}` | 204 | 404 not found |
| POST | `/api/products` | 201 | 400 invalid body |
| GET | `/api/products/{id}` | 200 | 404 not found |
| PUT | `/api/products/{id}` | 200 | 400, 404 |
| DELETE | `/api/products/{id}` | 204 | 404 not found |
| POST | `/api/orders` | 201 | 400, 404 unknown user/product, 409 insufficient stock |
| GET | `/api/orders/{id}` | 200 | 404 not found |
| PUT | `/api/orders/{id}` | 200 | 400, 404, 409 invalid transition/quantity/stock |
| POST | `/api/orders/{id}/cancel` | 200 | 404, 409 shipped/already cancelled |
| POST | `/api/auth/register` | 201 | 400, 409 duplicate account |
| POST | `/api/auth/login` | 200 | 400, 401 invalid credentials |
| POST | `/api/auth/refresh` | 200 | 400, 401 invalid/expired/reused token |

The full rule set is in [`docs/sample-api-rules.md`](docs/sample-api-rules.md). The 15 count
excludes springdoc's `/v3/api-docs` and `/swagger-ui.html` documentation endpoints.

### Validation rules

**User**

- `name`: required, not blank, at most 120 characters.
- `email`: required, valid address, at most 254 characters, unique. Email is stored in
  lowercase, so duplicates are rejected case-insensitively with `409 Conflict`.
- `age`: required, integer from 1 to 120 inclusive.
- Invalid input returns `400 Bad Request`; successful creation returns `201 Created`.

**Product**

- `name`: required, not blank, at most 120 characters.
- `description`: optional, at most 500 characters; blank descriptions are stored as `null`.
- `price`: required, at least 0, at most 8 integer digits and 2 decimal places.
- `stock`: required, integer at least 0.

**Order**

- `userId` and `productId` must exist; missing IDs return 404.
- `quantity` is 1–1000 and cannot exceed product stock (409).
- New orders start as `PENDING`.
- Allowed transitions: `PENDING → PAID → SHIPPED`; cancellation is allowed before shipping.
- A shipped order cannot be cancelled (409). A shipped or cancelled order cannot be modified.
- Quantity cannot change after the order becomes `PAID`.
- Creating or cancelling an order does not modify product stock.

**Authentication**

- Register requires a non-blank name, unique valid email, and a password of 8–72 characters.
- Passwords are stored as BCrypt hashes; duplicate account email returns 409.
- Login with bad credentials returns 401.
- Refresh tokens rotate; reusing an old token returns 401.
- Access tokens expire after 15 minutes; refresh tokens after 7 days.

Example:

```bash
curl -i -X POST http://localhost:8080/api/users \
  -H "Content-Type: application/json" \
  -d '{"name":"John Doe","email":"john.doe@example.com","age":25}'
```

All errors use one shape:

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

## API specification (Week 4)

- Generated specification: [`docs/openapi.json`](docs/openapi.json) — 10 paths and 15 operations.
- Every operation documents its success and error status codes, request body schema, and the
  shared `ErrorResponse` schema.
- Swagger UI: `http://localhost:8080/swagger-ui.html` while the application is running.
- Raw OpenAPI JSON: `http://localhost:8080/v3/api-docs`.

To regenerate after changing controllers:

```bash
# with sample-api running on :8080
curl -s http://localhost:8080/v3/api-docs | python -m json.tool > docs/openapi.json
```

## 4. Run the tests and coverage

REST Assured tests start the application on a random port and use the local `sample_api`
database. They delete rows from `users`, `products`, `orders`, `accounts`, and `auth_sessions`
before and after each test, so do not point them at a database with data you want to keep.
PostgreSQL must be running.

Windows:

```powershell
cd sample-api
.\mvnw.cmd clean verify
```

Bash:

```bash
cd sample-api && ./mvnw clean verify
```

`verify` runs the 30 manual tests with the JaCoCo agent and generates the coverage report. Open
`sample-api/target/site/jacoco/index.html` in a browser, or read
`sample-api/target/site/jacoco/jacoco.csv`.

Current manual baseline: **30 tests, 94.24% line coverage, 78.72% branch coverage**. The full
breakdown and timing caveats are in [`docs/baseline.md`](docs/baseline.md).

`UserApiTest` contains the five required tests for `POST /api/users` (valid creation, blank
name, invalid email, age out of range, duplicate email). `UserCrudApiTest` and
`ProductApiTest` cover the remaining user/product CRUD endpoints. `OrderApiTest` covers order
creation, totals, stock conflicts, status transitions, cancellation rules, and error shape.
`AuthApiTest` covers register, login, refresh rotation, duplicate accounts, and 401/400 errors.
`ErrorResponseTest` verifies the unified 404 and 405 responses. `ManualBoundaryTest` adds the
six boundary cases (age 1/120, zero price/stock, order quantity 1/1000, and quantity 1001).

To run only the tests without the coverage report:

```powershell
.\mvnw.cmd clean test
```

To build without starting PostgreSQL, skip the integration tests:

```powershell
.\mvnw.cmd clean package -DskipTests
```

## Assistant backend: API Analyzer (Week 5)

`assistant-backend` runs on port **8081** and uses the separate `assistant_db` database. It uses
Swagger Parser 2.1.49 to read OpenAPI 3.0/3.1 specifications and store one row per operation.

| Method | Path | Purpose |
|--------|------|---------|
| POST | `/api/projects` | Create a testing project |
| POST | `/api/projects/{id}/specification` | Upload raw OpenAPI JSON; extracts and stores all operations |
| GET | `/api/projects/{id}/endpoints` | List extracted endpoints for the project |

Each extracted endpoint contains:

- `method` and `path`
- `parameters` (name, location, required, schema type)
- `requestSchema` (JSON schema, or `null` for operations without a body)
- `requiredFields`
- `responseStatuses`

Re-uploading a specification replaces the project's existing endpoint rows, so the operation is
idempotent. Invalid specifications return 400; an unknown project returns 404.

Example:

```bash
# Create a project
curl -s -X POST http://localhost:8081/api/projects \
  -H "Content-Type: application/json" \
  -d '{"name":"Sample API","description":"Week 5 analyzer test"}'

# Upload the generated spec (use the id returned above)
curl -s -X POST http://localhost:8081/api/projects/1/specification \
  -H "Content-Type: application/json" \
  --data-binary @docs/openapi.json

# List the extracted endpoints
curl -s http://localhost:8081/api/projects/1/endpoints
```

Assistant tests (7 analyzer + 6 project API + 3 project-generation + 7 AI/provider + 6 generation/parser + 8 validation + 3 execution + 5 evaluation + 7 error-handling = 52 automated tests):

```powershell
cd assistant-backend
.\mvnw.cmd test
```

## AI provider (Week 6)

- `AiProvider` defines the single `generateTests(String prompt)` contract.
- `GeminiAiProvider` is the default provider (`!mock-ai` profile). It calls:
  `POST /v1beta/models/{model}:generateContent` with the prompt in a JSON body and the API key
  in the `x-goog-api-key` header. The key never appears in URLs or logs.
- `MockAiProvider` (`mock-ai` profile) returns fixed JSON for tests and never calls the network.
- Every Gemini attempt is stored in `test_generations`: provider, model, prompt, request body,
  raw response, duration, status (`SUCCESS`, `RATE_LIMITED`, `ERROR`), and timestamp.
- Rate-limit responses (HTTP 429) and transient server errors (HTTP 5xx) are retried with
  exponential backoff; every attempt is persisted. A short delay is enforced between requests.
  A call that still fails after retries raises a clear `AiProviderException` instead of crashing
  the application.
- Timeouts, model name, base URL, retries, and delays are configuration, not code.

| Variable | Default | Purpose |
|----------|---------|---------|
| `GEMINI_API_KEY` | *(empty)* | Gemini API key. Required only for real calls; never commit it. |
| `GEMINI_MODEL` | `gemini-3.5-flash-lite` | Exact model name recorded with every generation. |
| `GEMINI_BASE_URL` | `https://generativelanguage.googleapis.com` | API base URL. |
| `GEMINI_TIMEOUT` | `30s` | Connect/read timeout. |
| `GEMINI_MAX_RETRIES` | `3` | Retries after an initial 429 or 5xx response. |
| `GEMINI_RETRY_INITIAL_DELAY` | `1s` | First exponential-backoff delay. |
| `GEMINI_RETRY_MAX_DELAY` | `8s` | Backoff cap. |
| `GEMINI_REQUEST_DELAY` | `1s` | Minimum spacing between request starts. |

The live smoke test is excluded from the normal suite by its class name and requires a key. A
live run returned `GEMINI_OK` with `gemini-3.5-flash-lite`:

```powershell
cd assistant-backend
$env:GEMINI_API_KEY = "<your-key>"
.\mvnw.cmd -Dtest=GeminiManualCall test
```

If Java reports `PKIX path building failed` while curl succeeds, Java does not trust your
organization's TLS root CA. Add the CA to a Java truststore (JDK `cacerts` plus the root CA) and
point `JAVA_TOOL_OPTIONS` at it; this is environment configuration and is not committed.

Without a key, the app and the full automated test suite still run; only the manual Gemini call
is skipped. Prompt templates and structured output are implemented in the AI Service section
below.

## AI Service: prompts and structured output (Week 7)

- Prompt template: `assistant-backend/src/main/resources/prompts/v1/generate-tests.txt`
- Response schema: `assistant-backend/src/main/resources/prompts/v1/test-definitions-schema.json`
- Prompt version: `v1`, recorded in `test_generations` and `test_cases`.

The v1 prompt tells Gemini to act as an experienced Java API tester and to cover positive,
missing-field, invalid-format, boundary, and duplicate/conflict cases. It forbids inventing
endpoints, fields, rules, or status codes. The provider sends the schema through Gemini’s
`responseMimeType: application/json` and `responseJsonSchema` options.

`AiService.generateForEndpoint(projectId, endpoint)`:

1. Renders the v1 prompt for exactly one endpoint.
2. Calls `AiProvider.generateTests(prompt, "v1")`.
3. Parses the JSON array into `TestDefinition` objects.
4. Saves each definition as a `TestCase` row with origin `CLOUD_AI`, validation status
   `PENDING`, review status `PENDING`, and prompt version `v1`.

Live verification (`StructuredGenerationManualCall`) generated for four endpoints, one request
per endpoint:

| Endpoint | Definitions |
|----------|------------:|
| `POST /api/users` | 5 |
| `POST /api/products` | 4 |
| `POST /api/orders` | 6 |
| `POST /api/auth/register` | 5 |
| **Result** | **4/4 parsed (100%), 20 saved** |

The four `test_generations` rows all have prompt version `v1`; the 20 `test_cases` rows are
`CLOUD_AI` / `PENDING` / `PENDING`.

Run the live structured-output check:

```powershell
cd assistant-backend
$env:GEMINI_API_KEY = "<your-key>"
$env:JAVA_TOOL_OPTIONS = "-Djavax.net.ssl.trustStore=C:\Users\DELL\.dsh\ca\java-cacerts-with-corp -Djavax.net.ssl.trustStorePassword=changeit"
.\mvnw.cmd -Dtest=StructuredGenerationManualCall test
```

There is now a REST workflow for generation, listing and review; see the next section.
Saved tests move from `PENDING` to `VALID`/`INVALID` and can be approved or rejected.

## Validation and review workflow (Week 8)

| Method | Path | Purpose |
|--------|------|---------|
| POST | `/api/projects/{id}/generate` | Generate one request per stored endpoint, validate, save all definitions |
| GET | `/api/projects/{id}/tests` | List generated tests with validation/review status and definition JSON |
| PUT | `/api/tests/{id}/review` | Approve or reject a test: `{"reviewStatus":"APPROVED"}` or `{"reviewStatus":"REJECTED"}` |

The generation response is a summary:

```json
{
  "projectId": 1,
  "endpointCount": 2,
  "generatedCount": 7,
  "validCount": 7,
  "invalidCount": 0,
  "failures": []
}
```

Validation rules:

- required fields, correct JSON types and a valid category (`POSITIVE`, `NEGATIVE`, `BOUNDARY`)
- method + endpoint must exist in the uploaded specification
- `expectedStatus` must be one of the statuses documented for that operation
- request body must be a JSON object and no larger than 16 KB
- duplicates (same method, endpoint, body and expected status) are detected using canonical JSON
- invalid and duplicate definitions are stored with `validationStatus=INVALID` and a clear
  `validationReason`; they are never deleted
- only `VALID` tests can be approved; invalid tests can only be rejected or left pending

Example:

```bash
# Generate for every endpoint in the project
curl -s -X POST http://localhost:8081/api/projects/1/generate

# List tests
curl -s http://localhost:8081/api/projects/1/tests

# Approve a valid test
curl -s -X PUT http://localhost:8081/api/tests/1/review \
  -H "Content-Type: application/json" \
  -d '{"reviewStatus":"APPROVED"}'
```

Live verification (`Week8FullChainManualCall`) used a two-endpoint specification:

```text
Generation summary: projectId=50, endpointCount=2, generatedCount=7,
                    validCount=7, invalidCount=0, failures=[]
```

All seven tests were stored as `CLOUD_AI` / `VALID`; one was approved. Invalid tests are kept
with reasons and cannot be approved, which is covered by the automated REST workflow test.

Generation is synchronous and loops over every endpoint, so a full 15-endpoint project takes
longer and can hit Gemini rate limits. Per-endpoint failures are returned in `failures` and do
not discard tests generated for other endpoints.

## Execution and results (Week 9)

| Method | Path | Purpose |
|--------|------|---------|
| POST | `/api/projects/{id}/execute` | Execute approved valid tests and return a run summary |
| GET | `/api/projects/{id}/results` | List execution rows for the project across runs |

Execution rules:

- only tests with `reviewStatus=APPROVED` and `validationStatus=VALID` are selected
- method + endpoint are checked again against the project allowlist before any request
- the sample API base URL is configuration (`http://localhost:8080` by default)
- each request has a configurable timeout (10s default)
- a maximum number of requests per run is enforced (100 default); excess approved tests are
  reported as `skipped`
- the sample API database is truncated before every run so data-dependent tests start clean
- expected vs actual status, duration, error message and result are stored in `test_executions`
- results are `PASSED`, `FAILED`, `INVALID`, or `ERROR`

Example:

```bash
curl -s -X POST http://localhost:8081/api/projects/1/execute
curl -s http://localhost:8081/api/projects/1/results
```

Live verification (`Week9ExecutionManualCall`) created two approved tests against the real
sample API: one expected `400` for an invalid email, and one deliberately wrong expectation of
`201`. Two runs gave identical counts:

```text
First run:  total=2, passed=1, failed=1, invalid=0, error=0
Second run: total=2, passed=1, failed=1, invalid=0, error=0
```

The actual statuses were `400` in both cases, so the correct test passed and the wrong
expectation failed. The timeout → `ERROR` path is covered by `ExecutionApiTest`, which runs
against a local slow stub with a 300ms timeout.

Reset is destructive: it truncates the sample API tables (users, products, orders, accounts,
auth sessions). Do not point the execution engine at a database containing valuable data.

## Coverage measurement (Week 10)

`scripts/run-coverage.sh` is the repeatable command:

```bash
PROJECT_ID=<project-id> ./scripts/run-coverage.sh
```

It requires a project with approved VALID tests. It:

1. starts PostgreSQL and builds the assistant;
2. runs the 30-test manual suite with `mvn clean verify`;
3. starts `sample-api` with the JaCoCo agent in TCP-server mode;
4. executes the approved AI suite through `POST /api/projects/{id}/execute`;
5. dumps the agent data with the JaCoCo CLI and generates HTML/XML/CSV reports;
6. stores both reports through `POST /api/projects/{id}/evaluation`;
7. reads them back from `GET /api/projects/{id}/evaluation`;
8. writes `docs/results/coverage.md` with overall and per-class comparisons.

Current results:

| Suite | Line coverage | Branch coverage |
|-------|--------------:|----------------:|
| Manual JUnit + REST Assured (30 tests) | **94.24%** | **78.72%** |
| Gemini AI suite (4 approved tests) | **31.70%** | **6.38%** |

The AI suite used here covered the product endpoints; the users endpoint generation hit a
transient Gemini 503, so this is the historical partial Week 10 suite. Week 12 repeated full
15-endpoint generation three times and replaced this comparison; see
[`docs/results/experiment.md`](docs/results/experiment.md).

Evaluation API:

| Method | Path | Purpose |
|--------|------|---------|
| POST | `/api/projects/{id}/evaluation` | Store/replace one approach report |
| GET | `/api/projects/{id}/evaluation` | Read stored manual and AI reports |

Reports are stored in `evaluation_reports` with approach, covered/missed lines, covered/missed
branches, percentages and timestamp. A new report for the same project and approach replaces
the previous one, so the endpoint reflects the current run.

Since Week 14 a report can also carry the effectiveness metrics that the dashboard shows:

| Field | Required | Meaning |
|-------|----------|---------|
| `approach` | yes | `MANUAL`, `CLOUD_AI` or `LOCAL_AI` |
| `lineCovered` / `lineMissed` | yes | JaCoCo line totals; the percentage is computed by the backend |
| `branchCovered` / `branchMissed` | yes | JaCoCo branch totals |
| `mutationKilled` / `mutationTotal` | together, optional | PIT kills and generated mutations; score = killed ÷ total |
| `defectsDetected` / `defectsTotal` | together, optional | controlled defects the suite failed on |
| validity rate | derived | share of `test_cases` for the matching origin with `validationStatus=VALID` |

`GET /api/projects/{id}/evaluation` returns every metric plus `generatedTests`, `validTests` and
`validityRate`; a metric that was never measured is `null` and the dashboard shows `n/a` instead
of a guessed value. Example:

```bash
curl -X POST http://localhost:8081/api/projects/1/evaluation \
  -H "Content-Type: application/json" \
  -d '{"approach":"MANUAL",
       "lineCovered":327,"lineMissed":20,
       "branchCovered":37,"branchMissed":10,
       "mutationKilled":43,"mutationTotal":48,
       "defectsDetected":6,"defectsTotal":6}'
```

Invalid metric payloads (for example `mutationKilled` without `mutationTotal`, or kills greater
than the total) return `400` with an explanatory `message`.

Generated reports:

- `docs/results/coverage.md`
- `docs/results/execution.json`
- `docs/results/evaluation.json`
- `sample-api/target/site/jacoco/index.html` (manual)
- `sample-api/target/site/jacoco-ai/index.html` (AI)

The script must start `sample-api` itself, so ports 8080 (sample API), 8081 (assistant) and 6300
(JaCoCo agent) must be free. The sample API database is reset by the execution engine; this is
destructive to local sample data.

## Mutation testing and controlled defects (Week 11)

PIT is configured in a Maven profile and targets three service classes:

```bash
cd sample-api
./mvnw -B -ntp -Pmutation test-compile org.pitest:pitest-maven:mutationCoverage
```

Target classes: `UserService`, `ProductService`, `OrderService`.
Target tests: user, product, order and manual boundary API tests.

| Metric | Result |
|--------|-------:|
| Generated mutations | 48 |
| Killed | 43 |
| Survived | 2 |
| No coverage | 3 |
| Mutation score | **89.58%** (PIT rounds to 90%) |
| Test strength | **96%** |
| PIT run time | ~20 seconds |

Per class: UserService 100%, ProductService 90.91%, OrderService 85.19%. The remaining
weaknesses are listed in [`docs/results/mutation.md`](docs/results/mutation.md).

Six controlled defects are stored as patch files in `docs/defects/`:

1. remove the user minimum-age validation
2. allow user age 121
3. return 400 instead of 409 for duplicate email
4. allow cancellation of a shipped order
5. remove the stock check
6. allow `PENDING` to jump to `SHIPPED`

Run the defect detector:

```bash
./scripts/run-defects.sh
```

It applies one patch at a time to `sample-api/src`, runs the manual JUnit 5 + REST Assured
suite, records `Detected: Yes/No`, and reverts the patch. It requires a clean source tree and
PostgreSQL. All **6/6 defects were detected**; the table is in
[`docs/results/defect-detection.md`](docs/results/defect-detection.md).

The defects are temporary test data and are never committed to the application source. Week 12
records the mutation and defect results in `docs/results/experiment.csv`; since Week 14 the same
numbers can also be stored in `evaluation_reports` and shown on the dashboard evaluation page.

## Full experiment (Week 12)

`scripts/run-experiment.py` runs the complete comparison and writes the raw data:

```bash
export GEMINI_API_KEY="<your-key>"
python scripts/run-experiment.py
```

It requires Docker/PostgreSQL, ports 8080, 8081 and 6300 free, a clean `sample-api/src`, and the
Java truststore variables when the corporate CA is needed. The runner:

1. builds the assistant;
2. runs the 30-test manual suite and JaCoCo, PIT and the six-defect runner (approach A);
3. creates three independent projects with the full 15-endpoint specification;
4. generates with Gemini three times, records failures and validation reasons, and auto-approves
   VALID tests for the experiment;
5. measures each AI suite with the JaCoCo agent and records execution results;
6. applies each controlled defect, rebuilds and restarts the sample API, and compares failing
   test IDs before/after the patch;
7. writes `docs/results/experiment.csv` and `docs/results/experiment-defects.csv`.

Failed generations are kept as rows, not discarded. Path templates such as `/api/users/{id}` are
executed with the controlled sample ID `1` because test definitions do not carry path-parameter
values. The AI mutation score is `NA`: PIT mutates Java classes and needs JUnit tests, while the
AI definitions are HTTP-level tests.

The resulting values and limitations are summarised in
[`docs/results/experiment.md`](docs/results/experiment.md).

## Experiment analysis (Week 15)

`scripts/analyze-experiment.py` turns the committed data into the evidence used by the
dissertation. It only reads `docs/results/experiment.csv`,
`docs/results/experiment-defects.csv` and `docs/results/defect-detection.md`; it never changes the
data.

```bash
python scripts/analyze-experiment.py
```

It requires Pillow for the charts (`python -m pip install pillow`). It produces:

- `docs/results/week15-summary.md` — data-quality checks, missing values, per-run table,
  per-approach means and ranges, outlier/spread analysis, defect matrix and figure links;
- `docs/results/charts/coverage-mutation.png`;
- `docs/results/charts/validity-and-defects.png`;
- `docs/results/charts/defect-detection-matrix.png`;
- `docs/results/charts/time-by-run.png`.

The script re-derives the totals before writing the summary: `generated = valid + invalid`,
`executed = passed + failed + invalid + error`, `defects_detected` equal to the `YES` rows of the
per-defect file, and so on. All 25 checks pass on the committed data; a failed check is printed and
marked `FAIL` in the summary.

Dissertation drafts live in `docs/dissertation/`:

| File | Content |
|------|---------|
| [`evaluation.md`](docs/dissertation/evaluation.md) | Evaluation chapter: method, results, analysis, data quality |
| [`limitations.md`](docs/dissertation/limitations.md) | Limitations: scope, measurement, design, data, environment |
| [`threats-to-validity.md`](docs/dissertation/threats-to-validity.md) | Construct, internal, external and conclusion validity |

Week 15 did not re-run the Gemini experiment: this environment has no `GEMINI_API_KEY`, and the
brief says the analysis must not change the data. The manual numbers were already reproduced
across Weeks 4, 10 and 12 (`docs/baseline.md`, `docs/results/coverage.md`,
`docs/results/experiment.csv`), and the three Gemini runs are the required repeats. The
re-run assessment and the failure taxonomy gap are recorded in `docs/progress.md`.

## Configuration

All settings have local development defaults. Override them with environment variables
(no secrets are committed):

| Variable            | Default                                          | Purpose |
|---------------------|--------------------------------------------------|---------|
| `SAMPLE_API_DB_URL` | `jdbc:postgresql://localhost:5432/sample_api`    | sample-api datasource / execution reset |
| `ASSISTANT_DB_URL`  | `jdbc:postgresql://localhost:5432/assistant_db`  | assistant-backend datasource |
| `SAMPLE_API_BASE_URL` | `http://localhost:8080`                        | base URL used by the execution engine |
| `SAMPLE_API_TIMEOUT` | `10s`                                          | per-request connect/read timeout |
| `ASSISTANT_CORS_ORIGINS` | `http://localhost:5173,http://127.0.0.1:5173` | allowed browser origins |
| `VITE_API_BASE_URL` | `http://localhost:8081`                         | backend URL used by the dashboard |
| `SAMPLE_API_MAX_REQUESTS` | `100`                                     | maximum tests executed in one run |
| `POSTGRES_USER`     | `postgres`                                       | database user (also read by Docker Compose) |
| `POSTGRES_PASSWORD` | `postgres`                                       | database password (also read by Docker Compose) |
| `POSTGRES_PORT`     | `5432`                                           | host port for PostgreSQL |

The default credentials are for local development only. Set `POSTGRES_PASSWORD` before
running anything outside a development machine.

Gemini settings are listed in the AI provider section above. The API key is read from
`GEMINI_API_KEY` and is never stored in this repository.

## Errors and troubleshooting (Week 14)

Every assistant API failure now uses one JSON shape, so the dashboard can show a readable message
instead of `Request failed with status 500`:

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

The dashboard prints `message` and adds a hint for the status code; `details` lists field errors
when a request body fails validation. Generation failures stay per endpoint: the generation
summary keeps the other endpoints' tests and lists the failed ones with a readable hint.

| What the dashboard shows | Likely cause | What to do |
|--------------------------|--------------|------------|
| `Could not reach the assistant API at http://localhost:8081` | backend not running or wrong `VITE_API_BASE_URL` | start `assistant-backend`, check the API label in the header |
| `Project not found: N` (404) | project deleted, or an old URL | go back to the project list and reload |
| `The request body is not valid JSON for this endpoint` | malformed JSON or an invalid enum value | send valid JSON (`reviewStatus` is `APPROVED`/`REJECTED`) |
| `Invalid request: name name must not be blank` | missing/blank required field | fix the form value; `details` lists every field error |
| `That OpenAPI document has no paths` (browser) | wrong file or an empty spec | upload `docs/openapi.json` or a spec with operations |
| `Specification ...` (400 from the backend) | malformed or unsupported OpenAPI document | validate the file; OpenAPI 3.0 and 3.1 JSON are supported |
| `Gemini rate limit exceeded after N attempt(s)` | free-tier quota | wait about a minute, generate fewer endpoints, raise `GEMINI_REQUEST_DELAY` |
| `GEMINI_API_KEY is not configured` | key missing in the backend environment | set `GEMINI_API_KEY` and restart the backend |
| `Gemini request failed after N attempt(s) with status 503` | provider unavailable or corporate TLS interception | retry; for TLS, point `JAVA_TOOL_OPTIONS` at a truststore with the root CA |
| `The assistant hit an unexpected error` (500) | backend bug or database problem | check the backend log; confirm PostgreSQL is running |
| `A dependency is unavailable` (503) | PostgreSQL, sample API or AI provider down | start the missing service and retry |

## Documentation

- [`docs/architecture.md`](docs/architecture.md) — planned architecture, components, data flow, decisions.
- [`docs/sample-api-rules.md`](docs/sample-api-rules.md) — all 15 endpoints, validation rules, error format, business rules.
- [`docs/openapi.json`](docs/openapi.json) — generated OpenAPI 3 specification.
- [`docs/baseline.md`](docs/baseline.md) — 30-test manual baseline and JaCoCo coverage.
- [`docs/results/coverage.md`](docs/results/coverage.md) — Week 10 manual vs Gemini coverage comparison.
- [`docs/defects.md`](docs/defects.md) — controlled defect set and patch application.
- [`docs/results/mutation.md`](docs/results/mutation.md) — PIT mutation report.
- [`docs/results/defect-detection.md`](docs/results/defect-detection.md) — defect detection table.
- [`docs/results/experiment.md`](docs/results/experiment.md) — full experiment design and interpretation.
- [`docs/results/experiment.csv`](docs/results/experiment.csv) — one row per approach and run.
- [`docs/results/experiment-defects.csv`](docs/results/experiment-defects.csv) — per-defect AI detection detail.
- [`docs/results/week15-summary.md`](docs/results/week15-summary.md) — validated summary tables, outliers, missing values and charts.
- [`docs/results/charts/`](docs/results/charts/) — coverage, validity/defects, defect-matrix and timing charts.
- [`docs/dissertation/evaluation.md`](docs/dissertation/evaluation.md) — evaluation chapter draft.
- [`docs/dissertation/limitations.md`](docs/dissertation/limitations.md) — limitations chapter draft.
- [`docs/dissertation/threats-to-validity.md`](docs/dissertation/threats-to-validity.md) — threats-to-validity chapter draft.
- [`docs/results/week13-ui-results.png`](docs/results/week13-ui-results.png) — dashboard result screenshot.
- [`docs/results/week14-evaluation.png`](docs/results/week14-evaluation.png) — evaluation page screenshot.
- [`docs/results/week14-error-state.png`](docs/results/week14-error-state.png) — readable error state screenshot.
- [`assistant-ui/README.md`](assistant-ui/README.md) — dashboard setup and workflow.
- [`docs/literature.md`](docs/literature.md) — notes on five LLM test-generation papers.
- [`docs/progress.md`](docs/progress.md) — weekly progress log and verification records.

## Verification

### Week 1

| Requirement | Status |
|-------------|--------|
| Monorepo with `sample-api`, `assistant-backend`, `docs` | Done |
| Two Spring Boot Maven projects (Web, JPA, Validation, PostgreSQL) | Done |
| `docker-compose.yml` with separate databases | Done |
| `docs/architecture.md`, `docs/progress.md`, `docs/literature.md` | Done |
| Both projects build with `mvn clean package` | Done |
| PostgreSQL starts with Docker | Done |
| Both apps connect to their database | Done |
| Repository pushed to GitHub | Done |

### Week 2

| Requirement | Status |
|-------------|--------|
| Users CRUD endpoints (`POST`, `GET`, `PUT`, `DELETE`) | Done |
| Products CRUD endpoints (`POST`, `GET`, `PUT`, `DELETE`) | Done |
| `POST /api/users`: name, email, age validation | Done — 400 on invalid input |
| Duplicate email rejected | Done — 409, case-insensitive |
| Five REST Assured tests for `POST /api/users` | Done — all pass |
| All endpoints work | Done — 7 integration tests pass; 30/30 manual curl checks pass |
| `mvn clean package` | BUILD SUCCESS with 7 tests |

### Week 3

| Requirement | Status |
|-------------|--------|
| Orders: create, get, update, cancel | Done — 8 REST Assured tests |
| Authentication: register, login, refresh token | Done — 7 REST Assured tests |
| Global exception handler with consistent JSON errors | Done — handler covers 400/401/404/405/409/500; tested for 400/401/404/405/409 |
| Consistent error body for 400, 404, 409 | Done — `timestamp`, `status`, `error`, `message`, `path`, `details` |
| 10–15 endpoints total | Done — exactly 15 |
| Business rules documented | Done — `docs/sample-api-rules.md` |
| All endpoints work | Done — 24 tests pass |
| `mvn clean package` | BUILD SUCCESS with 24 tests |
| Branch policy | Week 3 is on `develop`; `main` is unchanged |

### Week 4

| Requirement | Status |
|-------------|--------|
| springdoc-openapi added | Done — version 2.8.17 |
| Status codes and schemas documented with annotations | Done — every operation, DTO, and error schema |
| `docs/openapi.json` complete and accurate | Done — 10 paths, 15 operations, 12 schemas |
| 25–30 manual JUnit 5 + REST Assured tests | Done — 30 tests |
| Positive, negative, and boundary cases | Done — user/product/order/auth/error/boundary suites |
| JaCoCo configured | Done — agent + HTML/XML/CSV report |
| Manual suite passes | Done — 30 tests, 0 failures |
| Baseline coverage recorded | Done — 94.24% line, 78.72% branch in `docs/baseline.md` |
| JaCoCo report opens | Done — `sample-api/target/site/jacoco/index.html` |
| `mvn clean verify` | BUILD SUCCESS with 30 tests |
| Branch policy | Week 4 is on `develop`; `main` is unchanged |

### Week 5

| Requirement | Status |
|-------------|--------|
| Swagger Parser added to `assistant-backend` | Done — version 2.1.49 |
| `EndpointInfo` model | Done — method, path, parameters, request schema, required fields, response statuses |
| JPA entities and repositories for projects/endpoints | Done — `projects`, `api_endpoints` |
| Create project endpoint | Done — `POST /api/projects` |
| Upload specification endpoint | Done — raw OpenAPI JSON, replaces previous endpoints |
| List extracted endpoints | Done — `GET /api/projects/{id}/endpoints` |
| Upload sample spec stores all endpoints | Done — 15 operations stored |
| GET endpoints returns correct data | Done — project API tests cover count, schema, replacement, 404, and 400 |
| Unit tests using `docs/openapi.json` | Done — 4 analyzer tests parse the sample spec (7 analyzer tests total) |
| `mvn clean package` in assistant-backend | BUILD SUCCESS with 11 tests |
| Branch policy | Week 5 is on `develop`; `main` is unchanged |

### Week 6

| Requirement | Status |
|-------------|--------|
| `AiProvider`, `MockAiProvider`, `GeminiAiProvider` | Done |
| Gemini HTTP call with Spring `RestClient` | Done — `x-goog-api-key` header, JSON request |
| API key from `GEMINI_API_KEY` | Done — env placeholder only; no key committed |
| Model, base URL, timeout, max retries in `application.yml` | Done |
| Exponential backoff on HTTP 429 | Done — tested with a local stub |
| Short delay between requests | Done — configurable request pacing |
| Save every request and raw response in `test_generations` | Done — every attempt persisted with status and duration |
| Rate-limit failure does not crash the app | Done — `AiProviderException`; tested |
| Automated tests avoid the real Gemini API | Done — `MockAiProvider` and a local HTTP stub |
| Manual Gemini call returns text | Done — live call returned `GEMINI_OK` with `gemini-3.5-flash-lite` |
| `mvn clean package` in assistant-backend | BUILD SUCCESS with 18 automated tests |
| Branch policy | Week 6 is on `develop`; `main` is unchanged |

### Week 7

| Requirement | Status |
|-------------|--------|
| Prompt templates under `resources/prompts/v1` | Done — `generate-tests.txt` and `test-definitions-schema.json` |
| Prompt version recorded in each generation | Done — `prompt_version` = `v1` |
| JSON schema for test definitions | Done — array of test-definition objects |
| Gemini structured output | Done — `responseMimeType` + `responseJsonSchema` |
| Prompt rules: positive, missing-field, invalid-format, boundary, duplicate | Done — explicit v1 prompt rules |
| No invented endpoints/rules | Instructed explicitly in prompt; semantic correctness still evaluated later |
| One endpoint per AI request | Done — `AiService.generateForEndpoint` |
| Generate for 3–4 endpoints | Done — 4 endpoints live |
| At least 90% responses parse as valid JSON | Done — **4/4 (100%)** |
| Results saved | Done — 20 `test_cases` rows, origin `CLOUD_AI`, validation `PENDING` |
| `mvn test` and package in assistant-backend | 23 automated tests pass; BUILD SUCCESS |
| Manual structured-output check | `StructuredGenerationManualCall` — PASS |
| Branch policy | Week 7 is on `develop`; `main` is unchanged |

### Week 8

| Requirement | Status |
|-------------|--------|
| Validation Engine with clear reasons | Done — structural, allowlist, status, size and duplicate checks |
| `test_cases` origin/validation/review statuses | Done — existing entity extended with `validationReason` |
| `POST /api/projects/{id}/generate` | Done — one AI request per endpoint, then validate/save |
| `GET /api/projects/{id}/tests` | Done — returns definition JSON, validation/review status and reason |
| `PUT /api/tests/{id}/review` | Done — APPROVED/REJECTED; only VALID tests can be approved |
| Invalid tests kept with reasons | Done — stored as INVALID, never deleted; tested |
| Duplicate definitions marked and skipped | Done — canonical JSON duplicate detection; tested |
| Unsupported endpoints/methods rejected | Done — project endpoint allowlist; tested |
| Undocumented status rejected | Done — documented-status allowlist; tested |
| Unit tests: valid, invalid, duplicate, unsupported | Done — 8 validator tests |
| Full REST chain: spec → analysis → Gemini → validation → saved tests | Done — live 2-endpoint run: 7 generated, 7 valid, 0 failures |
| Review workflow through REST | Done — one test approved; invalid approval blocked |
| `mvn test` in assistant-backend | BUILD SUCCESS with 34 automated tests |
| Branch policy | Week 8 is on `develop`; `main` is unchanged |

### Week 9

| Requirement | Status |
|-------------|--------|
| Approved `test_cases` converted to REST Assured requests | Done |
| Sample API base URL / endpoint allowlist / timeout / request limit | Done — configurable |
| Expected vs actual status, duration, result stored | Done — `test_executions` |
| PASSED / FAILED / INVALID / ERROR results | Done — all four tested |
| Reset sample API database before every run | Done — JDBC truncate |
| `POST /api/projects/{id}/execute` | Done |
| `GET /api/projects/{id}/results` | Done |
| Deliberately wrong expectation shows FAILED | Done — live run |
| Timeout shows ERROR | Done — slow stub with 300ms timeout |
| Results repeatable across two runs | Done — identical live counts |
| `mvn test` in assistant-backend | BUILD SUCCESS with 36 automated tests |
| Branch policy | Week 9 is on `develop`; `main` is unchanged |

### Week 10

| Requirement | Status |
|-------------|--------|
| JaCoCo agent attached while AI tests execute | Done — TCP-server agent + CLI dump |
| Extract line/branch coverage per class and overall | Done — `docs/results/coverage.md` |
| Compare with manual baseline | Done — manual 94.24%/78.72%; AI 31.70%/6.38% |
| Store results in `evaluation_reports` | Done — 2 reports for project 91 |
| `GET /api/projects/{id}/evaluation` | Done — returns manual and AI reports |
| `scripts/run-coverage.sh` | Done — one command runs both suites |
| Coverage numbers saved to `docs/results/coverage.md` | Done |
| `mvn test` in assistant-backend | BUILD SUCCESS with 38 automated tests |
| Branch policy | Week 10 is on `develop`; `main` is unchanged |

### Week 11

| Requirement | Status |
|-------------|--------|
| Configure PIT on a small service set | Done — UserService, ProductService, OrderService |
| PIT mutation score for the manual suite | Done — **89.58%** (43/48), test strength 96% |
| 5–8 controlled defects as patches | Done — 6 patch files |
| Document defects | Done — `docs/defects.md` |
| Script applies/runs/reverts each defect | Done — `scripts/run-defects.sh` |
| Defect-detection table works for manual suite | Done — **6/6 detected** |
| `mvn test` in assistant-backend | BUILD SUCCESS with 38 automated tests |
| Branch policy | Week 11 is on `develop`; `main` is unchanged |

### Week 12

| Requirement | Status |
|-------------|--------|
| Run manual and Gemini approaches with same environment/DB/defects | Done — `scripts/run-experiment.py` |
| Repeat Gemini generation at least 3 times | Done — three independent full-spec runs |
| Record schema-valid/unsupported/duplicate counts | Done — every row in `experiment.csv` |
| Record generation/execution/development time | Done — including auto-approval time |
| One row per approach and run | Done — manual + three Gemini rows |
| Include failed generations and model/prompt version | Done — columns retained; no final endpoint failures |
| Manual baseline | 94.24%/78.72%, 89.58% mutation, 6/6 defects |
| Gemini result | 58.12%/16.06% average coverage, 1/6 defects per run |
| `mvn test` in assistant-backend | BUILD SUCCESS with **40** automated tests |
| Branch policy | Week 12 is on `develop`; `main` is unchanged |

### Week 13

| Requirement | Status |
|-------------|--------|
| Create React/Vite dashboard in `/assistant-ui` | Done — React 19 + Vite 8 |
| Enable backend CORS for the dev server | Done — `WebConfig`, `ASSISTANT_CORS_ORIGINS` |
| Project list/create page | Done — `GET/POST /api/projects` plus detail |
| Spec upload, endpoints, generate, review, run, results pages | Done |
| REST API only; no frontend business logic | Done — single `src/api.js` |
| User can upload a spec and see results in the UI | Done — browser smoke flow with mock AI |
| `npm run build` | BUILD SUCCESS |
| `mvn test` in assistant-backend | BUILD SUCCESS with **42** tests |
| Branch policy | Week 13 committed locally on `develop`; not pushed |

The browser smoke screenshot is [`docs/results/week13-ui-results.png`](docs/results/week13-ui-results.png).

### Week 14

| Requirement | Status |
|-------------|--------|
| Evaluation page with coverage, mutation, defects and validity | Done — `EvaluationPage` with bar charts and a comparison table |
| Simple charts and tables | Done — CSS bars per approach plus a metric table |
| Clear errors for rate limits, invalid specs and provider failures | Done — one JSON error shape, `ErrorNotice` hints, per-endpoint generation hints |
| Loading states | Done — `Loading` components, disabled refresh/run buttons, `aria-busy` panels |
| Input validation | Done — project name length, JSON/OpenAPI checks, 2 MB spec limit, review guards |
| README with setup steps (Docker, environment variables, run commands) | Done — setup, configuration, errors and troubleshooting sections |
| Assistant unit tests | Done — `mvn test`: **52 tests pass** |
| Frontend build | Done — `npm run build` |
| New person can set up and run from the README | Done — verified against a running PostgreSQL, both apps and the dashboard |
| Branch policy | Week 14 committed on `develop` and pushed |

The evaluation page screenshot is [`docs/results/week14-evaluation.png`](docs/results/week14-evaluation.png)
and the readable error state is [`docs/results/week14-error-state.png`](docs/results/week14-error-state.png).

### Week 15

| Requirement | Status |
|-------------|--------|
| Re-run any experiment that had problems | Assessed: no run was invalid; the AI runs cannot be repeated without `GEMINI_API_KEY`, and the manual numbers reproduce across Weeks 4, 10 and 12. Recorded in `docs/progress.md` |
| Summary tables from `experiment.csv` (mean and range) | Done — `docs/results/week15-summary.md`, generated by `scripts/analyze-experiment.py` |
| Charts as images | Done — four PNGs in `docs/results/charts/` |
| Analyse why each approach performed as it did | Done — evaluation chapter, Section 5.4 |
| Evaluation chapter | Done — [`docs/dissertation/evaluation.md`](docs/dissertation/evaluation.md) |
| Limitations chapter | Done — [`docs/dissertation/limitations.md`](docs/dissertation/limitations.md) |
| Threats-to-validity chapter | Done — [`docs/dissertation/threats-to-validity.md`](docs/dissertation/threats-to-validity.md) |
| Every claim backed by a number in a data file | Done — each table names its CSV columns or source document |
| Data left unchanged | Done — the analysis script is read-only for the CSV files |
| Data-quality checks | Done — **25/25 checks pass**; missing values and outliers reported |
| Branch policy | Week 15 committed on `develop` and pushed |

The analysis produced these summary values (see `week15-summary.md` for the full tables):

| Metric | Manual | Gemini mean (range) |
|--------|-------:|--------------------:|
| Line coverage | 94.24% | 58.12% (56.48–59.08) |
| Branch coverage | 78.72% | 16.06% (14.89–17.02) |
| Mutation score | 89.58% | n/a |
| Validity rate | 100.00% (by construction) | 92.75% (91.80–93.22) |
| Defects detected | 6/6 | 1/6 per run |
| Generation time | n/a | 39.27 s (34.73–42.09) |

See [`docs/results/experiment.md`](docs/results/experiment.md) for the experiment design,
[`docs/results/week15-summary.md`](docs/results/week15-summary.md) for the validated numbers and
[`docs/progress.md`](docs/progress.md) for exact commands and observed output. PIT currently
covers the selected service classes rather than every application class.
