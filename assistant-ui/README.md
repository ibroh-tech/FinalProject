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

For local UI checks without Gemini, run the backend with the mock provider:

```bash
cd assistant-backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=mock-ai
```

The mock provider returns one definition per endpoint; the first valid definition can be approved
and executed against the sample API.

## Build

```bash
npm run build
```

The production bundle is written to `dist/` and is ignored by Git.
