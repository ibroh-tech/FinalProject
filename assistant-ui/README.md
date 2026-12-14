# Assistant UI

React + Vite dashboard for the AI testing assistant. It calls the Spring Boot REST API and keeps
all validation, generation and execution logic in the backend.

## Run

Start PostgreSQL, the sample API and the assistant backend first (from the repository root):

```bash
docker compose up -d
# terminal 1
cd sample-api && ./mvnw spring-boot:run
# terminal 2
cd assistant-backend && ./mvnw spring-boot:run
```

Then start the dashboard:

```bash
cd assistant-ui
npm install
npm run dev
```

Open `http://localhost:5173`. The backend CORS defaults allow `http://localhost:5173` and
`http://127.0.0.1:5173`; override `ASSISTANT_CORS_ORIGINS` on the backend if needed.

The browser uses `VITE_API_BASE_URL` (default `http://localhost:8081`). Copy `.env.example` to
`.env.local` to override it.

## Workflow

1. Create a project.
2. Upload an OpenAPI JSON specification.
3. Browse the extracted endpoints.
4. Generate tests for the project.
5. Approve or reject definitions.
6. Run approved tests against the sample API.
7. Inspect execution results and previous runs.
8. Compare coverage, mutation, defect and validity metrics on the evaluation page.

## Evaluation page

`/projects/{id}/evaluation` reads `GET /api/projects/{id}/evaluation` and shows one bar chart for
coverage, one for mutation/defect/validity, and a comparison table per approach (`MANUAL`,
`CLOUD_AI`, `LOCAL_AI`). A metric that was not measured shows `n/a`; the page never invents a
value.

Reports are written by the measurement scripts, not by the browser:

```bash
# coverage (manual + AI) through the JaCoCo script
PROJECT_ID=<project-id> ./scripts/run-coverage.sh

# add PIT and defect numbers to the same approach report
curl -X POST http://localhost:8081/api/projects/<project-id>/evaluation \
  -H "Content-Type: application/json" \
  -d '{"approach":"MANUAL","lineCovered":327,"lineMissed":20,
       "branchCovered":37,"branchMissed":10,
       "mutationKilled":43,"mutationTotal":48,
       "defectsDetected":6,"defectsTotal":6}'
```

Validity rate is derived by the backend from the project's generated tests, so it needs a project
that already has `test_cases`.

## Errors and loading states

Every API failure returns `{status, error, message, path, details}`. `src/errors.js` maps the
status to a short hint, and `src/components/ErrorNotice.jsx` renders the message, the field
details and a retry button. The most common messages:

| Message | Meaning |
|---------|---------|
| `Could not reach the assistant API…` | backend not running or wrong `VITE_API_BASE_URL` |
| `Project not found: N` | stale URL or deleted project |
| `That OpenAPI document has no paths` | browser-side spec check before upload |
| `Invalid request: …` | backend field validation; `details` lists each field |
| `Gemini rate limit exceeded …` | free-tier quota inside a generation summary |
| `GEMINI_API_KEY is not configured` | backend started without a key |

Long actions (generate, run, upload) disable their button and set `aria-busy` on the panel; list
pages render a spinner and keep the previous data while refreshing.

For local UI checks without Gemini, run the backend with the mock provider:

```bash
cd assistant-backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=mock-ai
```

The mock provider returns one definition per endpoint; the first valid definition can be approved
and executed against the sample API.

## Input validation

- Project names must be at least 3 and at most 120 characters; descriptions are at most 500.
- The specification picker rejects non-JSON files, JSON without `openapi`/`swagger`, documents
  without operations, and files larger than 2 MB before any request is sent.
- Approve is disabled for definitions that are not `VALID`; invalid tests can only be rejected.
- Run is disabled until at least one approved test exists.

## Build

```bash
npm run build
```

The production bundle is written to `dist/` and is ignored by Git.
