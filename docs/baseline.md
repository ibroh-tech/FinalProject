# Manual test baseline — Week 4

Date: 2026-11-30  
Project: `sample-api`  
Branch: `develop`

This document records the manual JUnit 5 + REST Assured suite and its JaCoCo coverage. It is the
baseline that the Gemini-generated suite will be compared against in Weeks 10–12.

## 1. Suite composition

The manual suite contains **30 tests**, all written by hand (with AI-agent assistance for code
entry) and executed as real HTTP requests against a randomly assigned port:

| Test class | Tests | Coverage focus |
|------------|------:|----------------|
| `UserApiTest` | 5 | `POST /api/users`: valid, blank name, invalid email, age boundaries, duplicate email |
| `UserCrudApiTest` | 1 | User get/update/delete flow |
| `ProductApiTest` | 1 | Product create/get/update/delete flow |
| `OrderApiTest` | 8 | Order creation, totals, stock conflict, status transitions, cancellation, 404, validation |
| `AuthApiTest` | 7 | Register, duplicate account, login, wrong password, refresh rotation, invalid refresh, password boundary |
| `ErrorResponseTest` | 2 | Unified 404 and 405 error bodies |
| `ManualBoundaryTest` | 6 | Age 1/120, zero price/stock, order quantity 1/1000, quantity 1001 rejection |
| **Total** | **30** | Positive, negative, boundary, and error-format cases |

All tests use the local `sample_api` PostgreSQL database and delete rows from the sample tables
around each test. They require Docker Compose to be running.

## 2. Command

```bash
cd sample-api
./mvnw clean verify
```

On Windows:

```powershell
cd sample-api
.\mvnw.cmd clean verify
```

`verify` runs the tests with the JaCoCo agent attached and produces:

- `target/site/jacoco/index.html` — browsable HTML report
- `target/site/jacoco/jacoco.xml` — machine-readable XML
- `target/site/jacoco/jacoco.csv` — class-level CSV
- `target/jacoco.exec` — raw execution data

Result: **30 tests, 0 failures, 0 errors, 0 skipped. BUILD SUCCESS.**

## 3. Coverage results

Measured from `target/site/jacoco/jacoco.csv` after the run above.

| Scope | Line covered | Line total | Line % | Branch covered | Branch total | Branch % |
|-------|-------------:|-----------:|-------:|---------------:|-------------:|---------:|
| **Overall** | **327** | **347** | **94.24%** | **37** | **47** | **78.72%** |
| `com.example.sampleapi.user` | 49 | 50 | 98.00% | 3 | 4 | 75.00% |
| `com.example.sampleapi.product` | 60 | 61 | 98.36% | 3 | 4 | 75.00% |
| `com.example.sampleapi.order` | 103 | 105 | 98.10% | 23 | 29 | 79.31% |
| `com.example.sampleapi.auth` | 76 | 82 | 92.68% | 7 | 8 | 87.50% |
| `com.example.sampleapi.common` | 38 | 46 | 82.61% | 1 | 2 | 50.00% |
| `com.example.sampleapi` (application class) | 1 | 3 | 33.33% | 0 | 0 | — |

### Main uncovered areas

- `GlobalExceptionHandler` — the generic 500 path, `DataIntegrityViolationException`, malformed
  JSON, and type-mismatch paths are not triggered by the suite (8 lines missed).
- `SampleApiApplication.main` — not called by `@SpringBootTest` (2 lines missed).
- `AuthSession` and `Account` — unused getters/constructor lines (6 lines missed).
- `OrderService` — 6 branches around invalid transition / quantity-change combinations not
  exercised; 2 lines missed.
- `UserService` and `ProductService` — one branch each (update duplicate-email and null-description
  variants not both exercised).
- `AuthService` — one branch not exercised (expired refresh session).

These gaps are acceptable for a first baseline and are recorded rather than hidden. Additional
negative tests can close them later.

## 4. Development-time log

| Activity | When | Duration |
|----------|------|----------|
| Week 4 implementation and OpenAPI annotations | 2026-11-30 11:41–11:44 | ~3 minutes agent wall-clock |
| 6 boundary tests added | 2026-11-30 11:41–11:44 | ~3 minutes agent wall-clock |
| Full 30-test verification + JaCoCo report | 2026-11-30 11:44 | 22 seconds build time |

Caveats:

- The 30-test suite is cumulative: 24 tests were written in Weeks 2–3 and 6 boundary tests in
  Week 4. Earlier per-test authoring times were not instrumented.
- The recorded time is **agent wall-clock**, not human developer time. It is not a fair proxy for
  the manual-development-time metric in the dissertation.
- For a defensible manual-vs-AI comparison, either re-measure a human writing the manual suite or
  clearly label the baseline as AI-assisted authoring and report that as a threat to validity.

## 5. How to reproduce

```bash
# From the repository root
docker compose up -d

cd sample-api
./mvnw clean verify

# Open the HTML report
#   target/site/jacoco/index.html
```

To see the numbers without a browser, read `target/site/jacoco/jacoco.csv`.
