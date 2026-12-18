# Full experiment (Week 12)

This document explains how the manual and Gemini approaches were compared. The raw values are in
`docs/results/experiment.csv`; per-defect details are in `docs/results/experiment-defects.csv`.

Week 15 turned these files into the dissertation analysis: [`week15-summary.md`](week15-summary.md)
holds the validated summary tables and charts, and
[`../dissertation/evaluation.md`](../dissertation/evaluation.md) is the evaluation chapter.

## Setup

- System under test: the 15-endpoint Spring Boot sample API in `sample-api/`.
- Database: PostgreSQL `sample_api`, reset by the execution engine before each run.
- Defect set: the same six patch files in `docs/defects/` used in Week 11.
- Model: `gemini-3.5-flash-lite`, prompt version `v1`.
- Environment: Windows 11, JDK 25 running Java 17 bytecode, Maven Wrapper, Docker Desktop.
- The experiment was run from a clean `sample-api/src` tree; each defect patch was applied,
  compiled, measured, and reverted in the same session.

## Approach A — manual suite

The 30 JUnit 5 + REST Assured tests from Weeks 2–4 were executed with `mvn clean verify` for
JaCoCo coverage. PIT was run through the `mutation` Maven profile, and each controlled defect was
applied with `scripts/run-defects.sh`. The manual suite creates its own users, products and orders,
so it exercises the business rules rather than only endpoint availability.

Manual authoring time is recorded as `NA`: the suite was written across Weeks 2–4 and the earlier
authoring durations were not instrumented. This is a limitation, not a zero.

## Approach B — Gemini suite

Three independent projects were created from the full `docs/openapi.json` specification. For each
run the assistant:

1. generated test definitions for all 15 endpoints (one Gemini request per endpoint);
2. stored every parsed definition, including invalid and duplicate definitions;
3. classified invalid definitions by reason (schema-invalid, unsupported endpoint/status, or
   duplicate);
4. auto-approved all structurally valid definitions for the experiment;
5. executed the approved suite against the sample API with the JaCoCo agent attached;
6. applied each controlled defect, rebuilt and restarted the sample API, executed the suite, and
   compared the failing test IDs with the baseline failing IDs.

Auto-approval is an experiment policy to remove reviewer variance. The normal product workflow
still requires manual approval through `PUT /api/tests/{id}/review`.

Path templates are substituted with the sample ID `1` at execution time, because the test
definition schema does not carry path-parameter values. For example, `/api/users/{id}` is sent as
`/api/users/1`. The endpoint allowlist still checks the original template.

## Recorded metrics

Each row of `experiment.csv` contains:

- approach and run ID;
- model name and prompt version;
- definitions generated, schema-valid, unsupported, duplicate and schema-invalid counts;
- valid/invalid tests, approved tests, passed/failed/invalid/error execution results;
- line and branch coverage;
- mutation score (manual only; `NA` for Gemini);
- defects detected out of six;
- generation, execution and development seconds;
- failed endpoint generations and the failure messages;
- notes describing the run policy.

A failed generation is retained as data. Development time for Gemini is generation time plus
auto-approval time; no AI test corrections were applied, so correction time is zero in these runs.

## Results

| Approach / run | Generated | Valid | Failed endpoints | Passed | Failed | Line | Branch | Mutation | Defects |
|----------------|----------:|------:|-----------------:|-------:|-------:|-----:|-------:|---------:|--------:|
| Manual, run 1 | 30 | 30 | 0 | 30 | 0 | 94.24% | 78.72% | 89.58% | 6/6 |
| Gemini, run 1 | 59 | 55 | 0 | 39 | 16 | 56.48% | 16.28% | NA | 1/6 |
| Gemini, run 2 | 59 | 55 | 0 | 39 | 16 | 59.08% | 17.02% | NA | 1/6 |
| Gemini, run 3 | 61 | 56 | 0 | 39 | 17 | 58.79% | 14.89% | NA | 1/6 |

Timing:

| Approach / run | Generation (s) | Execution (s) | Development (s) |
|----------------|---------------:|--------------:|----------------:|
| Manual, run 1 | 0 | 23.57 | NA |
| Gemini, run 1 | 40.99 | 1.91 | 41.18 |
| Gemini, run 2 | 42.09 | 0.82 | 42.27 |
| Gemini, run 3 | 34.73 | 0.78 | 34.90 |

The Gemini rows averaged **58.12% line** and **16.06% branch** coverage. Manual coverage was
**94.24% line / 78.72% branch**. The manual suite detected all six controlled defects; every
Gemini run detected only the duplicate-email status defect (1/6).

Generation was stable in size (59, 59 and 61 definitions) and had no failed endpoint in the three
final runs. Four, four and five definitions respectively were invalid, all duplicates. The
`generation_failures` column remains in the CSV so a future run that loses an endpoint is visible.

The defect detail confirms the pattern: all three runs detected
`03-duplicate-email-wrong-status.patch` and missed the age, shipped-cancellation, stock and
status-transition defects. The manual suite has explicit assertions for those rules; the Gemini
suite mostly generated happy-path and CRUD checks.

## Interpretation notes

- Manual execution time in the CSV is the full `mvn clean verify` wall time; Gemini execution time
  is the execution engine's reported request run. They include different build overheads, so the
  execution-time comparison is indicative rather than exact.
- Gemini generated broad endpoint coverage but often expected success responses for IDs that do
  not exist in a freshly reset database. Those are counted as failures, not as product defects.
- A defect counts as detected only when the defect run introduces a failing test ID that was not
  failing in the baseline run. This avoids crediting a defect when the AI suite was already
  failing for unrelated reasons.
- PIT mutates Java classes and needs JUnit targets; the AI suite is a set of HTTP definitions, so
  its mutation score is `NA`.
- The manual suite remains the stronger fault detector because it encodes the business rules
  directly: age bounds, order transitions, stock checks and duplicate-email status.
