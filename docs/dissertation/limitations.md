# Chapter 6 — Limitations

> Draft written in Week 15. Every limitation below is tied to a data file or to the implementation.

## 6.1 Experimental scope

### 6.1.1 A single system under test

The experiment uses one small sample API: 15 operations, 347 executable lines and 47 branches
(`docs/openapi.json`; [`coverage.md`](../results/coverage.md)). The API is deliberately simple and
written for this project. Results for a larger production API — with more endpoints, deeper
schemas, authentication flows, pagination, concurrency and side effects — are not established by
this experiment.

### 6.1.2 A small, hand-made defect set

Fault detection is measured with six controlled defects stored as patches in `docs/defects/`:
removing the age minimum, allowing age 121, returning 400 instead of 409 for a duplicate email,
allowing a shipped order to be cancelled, removing the stock check, and allowing
`PENDING → SHIPPED` (`docs/defects.md`;
[`experiment-defects.csv`](../results/experiment-defects.csv)). The set is intentionally small and
each defect maps to one rule. A suite that detects 6/6 therefore proves detection of these six
behaviours, not general fault-detection ability.

### 6.1.3 Three AI runs and one manual run

Approach B was repeated three times, as the plan required for LLM non-determinism, but the sample
is still tiny (n = 3). Approach A was executed once because a hand-written suite is deterministic.
Statistics in Chapter 5 are descriptive: means and ranges over three runs, with one manual
observation. No confidence intervals or significance tests are reported, and the 2σ outlier check
in [`week15-summary.md`](../results/week15-summary.md) has very little power with n = 3.

## 6.2 Measurement limitations

### 6.2.1 Coverage is not fault detection

JaCoCo line and branch coverage measure which code the tests executed, not whether they asserted
the right behaviour. The manual suite reaches 94.24% line / 78.72% branch coverage; the Gemini
mean is 58.12% / 16.06% (`experiment.csv`). High coverage is a necessary but not sufficient
condition for effective tests, which is why the experiment also measures mutation score and
controlled defects.

### 6.2.2 Mutation testing only exists for the manual suite

PIT mutates Java classes and needs JUnit tests. The Gemini approach produces HTTP-level definitions
executed by a Java engine, so its `mutation_score` is `NA` in all three runs
(`experiment.csv`). No mutation comparison between the approaches is therefore possible; the
Chapter 5 mutation result (89.58%, 43/48) characterises the manual suite only.

### 6.2.3 Validity and pass rate are not equivalent across approaches

The manual row records 30 valid tests out of 30 because the suite compiles and passes; it was never
submitted to the validation engine. Gemini validity (92.75% mean) is a structural measure from the
validation engine. The AI pass rate of 70.49% (`passed / approved_tests`) mixes correct
assertions, product behaviour and wrong AI expectations, so it cannot be read as an accuracy
score. The distinction is discussed in Section 5.4.6.

### 6.2.4 Failure reasons were not persisted

`experiment.csv` stores counts (`passed`, `failed`, `execution_invalid`, `execution_error`) but
not the per-test failure messages. The interpretation that most failures are wrong expectations
for a freshly reset database and for path ID `1` comes from the Week 12 run notes
(`docs/results/experiment.md`) and was observed during execution, but it cannot be re-derived from
a committed per-test data file. Any finer failure taxonomy would require re-running the
experiment with result export.

### 6.2.5 Execution and development time are not like-for-like

- The manual `execution_seconds` value (23.57 s) is the full `mvn clean verify` wall time,
  including the Maven build and JaCoCo instrumentation; the Gemini value (mean 1.17 s) is the
  execution engine's request run only.
- Manual `development_seconds` is `NA` because the suite was written across Weeks 2–4 without
  timing instrumentation. Gemini development time (mean 39.45 s) is generation plus automatic
  approval, not human review.
- The manual suite is also AI-assisted: it was produced with an AI coding agent across Weeks 2–4,
  and `docs/baseline.md` §4 states that the recorded authoring time is "agent wall-clock, not human
  developer time" and recommends labelling the baseline as AI-assisted. It is therefore not a pure
  human-authoring baseline, and its authoring time would not be a fair measure of human effort even
  if it had been recorded.

## 6.3 Design limitations of the approach under test

### 6.3.1 The definition format cannot arrange state

A `TestDefinition` is a single HTTP request
(`assistant-backend/src/main/java/com/example/assistant/testcase/TestDefinition.java`) and the
execution engine substitutes the sample ID `1` for path parameters
(`docs/results/experiment.md`). Tests that need a resource created, modified or deleted in a
previous step cannot be expressed. This structurally prevents the AI suite from testing the order
transition and stock defects (04, 05, 06) and makes duplicate-email detection dependent on state
left by earlier tests. Section 5.4.2 discusses the consequence for the results.

### 6.3.2 The prompt omits operation descriptions

`PromptTemplate` renders method, path, parameters, request schema, required fields and documented
statuses, but not the operation `description`
(`assistant-backend/src/main/java/com/example/assistant/generation/PromptTemplate.java`;
`resources/prompts/v1/generate-tests.txt`). Business rules that exist only in prose — such as the
order lifecycle in `docs/openapi.json` — never reach the model. This is a limitation of the
assistant as implemented, not only of the LLM.

### 6.3.3 Automatic approval removed human review

For comparability, the experiment auto-approved every structurally valid definition
(`docs/results/experiment.md`). The product workflow still requires manual review
(`PUT /api/tests/{id}/review`), but approach D ("AI tests after human review") was not measured.
The experiment therefore evaluates raw AI output, not the human-in-the-loop configuration the
dashboard supports.

### 6.3.4 One model and one prompt version

Every Gemini row records `model_name = gemini-3.5-flash-lite` and `prompt_version = v1`
(`experiment.csv`). No other model, prompt, temperature or provider was tested, and the optional
local Ollama approach (C) was not run. The model is a hosted alias that Google can change or
retire: `gemini-2.5-flash` had already become unavailable to this project key before Week 6
(`docs/progress.md`, Week 6 risks). Reports about "the AI approach" are therefore reports about
this model and this prompt.

### 6.3.5 Generation is one request per endpoint, synchronously

The assistant sends one Gemini request per operation and waits for all of them
(`ProjectGenerationService`). A 15-operation project takes roughly 35–42 seconds
(`generation_seconds`) and consumes free-tier quota; larger specifications would need batching,
queues or caching. The experiment did not measure token usage, cost, or behaviour under rate
limits, because no endpoint failed in the three recorded runs (`generation_failures = 0`).

## 6.4 Data and environment limitations

### 6.4.1 Data are aggregated, not per-test

The committed data files contain one row per run and one row per (run, defect) pair. Individual
test definitions and execution results are not part of the repository. The assistant database
stores them during a run (`test_cases`, `test_executions`, `test_generations`), but the local
development database is cleared by the assistant's own test suite and is not committed.

### 6.4.2 Single environment

All measurements came from one Windows 11 machine with JDK 25 running Java 17 bytecode, Docker
Desktop, PostgreSQL 16 and the corporate TLS truststore described in `docs/progress.md`
(Week 6 risks). Timing values in particular are machine-specific.

### 6.4.3 The sample API's own test database is reset

The execution engine truncates the sample API tables before every run
(`docs/results/experiment.md`). This makes runs repeatable but also removes the state that some
generated tests assumed. The reset is part of the design, and the resulting wrong expectations are
recorded as failures rather than filtered out.

### 6.4.4 Historical Week 10 numbers are not part of the comparison

`docs/results/coverage.md` reports a partial Gemini suite (4 approved tests, 31.70% line /
6.38% branch) from Week 10. Those numbers are superseded by the three full 15-operation runs in
`experiment.csv` and are not used in this evaluation; they remain in the repository as history.

## 6.5 Threats to the generalisation of the conclusion

The conclusion — manual testing outperformed this Gemini configuration on coverage, branch
coverage and fault detection, while the AI approach was much faster to produce a structurally
valid suite — is bounded by: one API, one model, one prompt, one language/framework, three AI
runs, six controlled defects, and a single environment. It is a case study, not a general law
about AI test generation. The threats-to-validity chapter analyses these boundaries in the
standard categories and lists the mitigations that were applied.
