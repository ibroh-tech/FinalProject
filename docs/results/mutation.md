# PIT mutation report — Week 11

Date: 2026-12-11  
Command:

```bash
cd sample-api
./mvnw -B -ntp -Pmutation test-compile org.pitest:pitest-maven:mutationCoverage
```

PIT 1.30.2 with `pitest-junit5-plugin` 1.2.3, on JDK 25. Target classes:

- `com.example.sampleapi.user.UserService`
- `com.example.sampleapi.product.ProductService`
- `com.example.sampleapi.order.OrderService`

Target tests (the manual tests covering those services):

- `UserApiTest`
- `UserCrudApiTest`
- `ProductApiTest`
- `OrderApiTest`
- `ManualBoundaryTest`

## Overall result

| Metric | Value |
|--------|------:|
| Generated mutations | 48 |
| Killed | 43 |
| Survived | 2 |
| No coverage | 3 |
| **Mutation score (killed / generated)** | **89.58%** (PIT rounds to 90%) |
| Test strength (killed / covered mutants) | **95.56%** (PIT rounds to 96%) |
| PIT run time | ~20 seconds |

PIT summary:

```text
Generated 48 mutations Killed 43 (90%)
Mutations with no coverage 3. Test strength 96%
Ran 61 tests (1.27 tests per mutation)
```

## Per class

| Class | Killed | Survived | No coverage | Total | Mutation score |
|-------|-------:|---------:|------------:|------:|---------------:|
| `UserService` | 10 | 0 | 0 | 10 | 100.00% |
| `ProductService` | 10 | 0 | 1 | 11 | 90.91% |
| `OrderService` | 23 | 2 | 2 | 27 | 85.19% |
| **Total** | **43** | **2** | **3** | **48** | **89.58%** |

## Remaining weaknesses

- Two `OrderService` mutants survived and two had no coverage.
- One `ProductService` mutant had no coverage.
- The selected tests are strong for user creation/CRUD, but the order lifecycle still has
  branches that are not exercised (particularly around invalid transitions and edge cases).
- PIT was deliberately limited to three service classes; controller, DTO, auth and common
  classes were excluded to keep the run reasonable.

## Reports

- `sample-api/target/pit-reports/index.html`
- `sample-api/target/pit-reports/mutations.xml`
- `sample-api/target/pit-reports/mutations.csv`
- Per-class HTML under `sample-api/target/pit-reports/com.example.sampleapi.*`

This is a manual-suite mutation baseline. The AI suite's mutation score is not measured here;
Week 12's experiment focuses on the manual baseline, coverage, defect detection and validity
for the AI suite.
