# Chapter 7 — Threats to validity

> Draft written in Week 15. The categories follow the standard construct / internal / external /
> conclusion structure; each threat names the evidence and, where one was applied, the mitigation.

## 7.1 How to read this chapter

The evaluation in Chapter 5 compares a 30-test manual suite with three Gemini-generated suites on
one Java Spring Boot API. The design controls as much as possible — same API, same database reset,
same six defects, same machine, same runner — but the conclusions are still bounded. This chapter
states where the measurements could be misleading and what was done about it.

## 7.2 Construct validity

Construct validity asks whether the measured variables represent the concepts in the research
question: coverage, fault detection, test validity and development time.

| Threat | Why it matters here | Evidence / mitigation |
|--------|---------------------|-----------------------|
| Coverage is only a proxy for test thoroughness | A test can execute a line without asserting anything about it | Reported together with mutation score (manual) and controlled-defect detection; the branch gap (78.72% vs 16.06%) is interpreted as weaker condition testing, not as "worse code" |
| Branch coverage is the more informative coverage metric | Line coverage can be high while conditions are never exercised | Both line and branch coverage are reported for every run (`experiment.csv`) |
| Mutation score exists for only one approach | PIT needs JUnit tests; AI definitions are HTTP requests | The manual score (89.58%, 43/48) is presented as a manual-suite property, never as an AI comparison; the asymmetry is listed as a limitation |
| The six-defect set may not represent real faults | A suite can be good at these six rules and poor elsewhere | Defects are documented one by one (`docs/defects.md`); detection is reported per defect, not only as 6/6, so the pattern (only the documented-status defect detected) is visible |
| "Validity" is structural | The assistant checks schema, allowlist, documented status and duplicates; it does not check semantic correctness | Chapter 5 reports 92.75% structural validity **and** 70.49% execution pass rate separately, and Section 5.4.6 explains why manual 100% is not the same construct |
| Pass rate is not an accuracy measure | A failed AI test may be a wrong expectation, not a defect | Failures are not counted as defects; defect detection uses patched builds and new failing test IDs only |
| Development time is hard to define | Authoring, generation, review and correction are different activities | Generation, execution and development are separate columns; manual authoring is `NA` rather than zero (`experiment.csv`) |
| "Effectiveness" could be reduced to one number | The research question has four dimensions | Chapter 5 answers each dimension separately and does not compute a single composite score |

## 7.3 Internal validity

Internal validity asks whether the observed differences are caused by the approach rather than by
confounding factors.

### 7.3.1 Factors that were controlled

- The same 15-operation specification (`docs/openapi.json`) and the same sample API were used for
  every run.
- The sample API database was truncated before each execution, so data-dependent tests start from
  the same state (`docs/results/experiment.md`).
- The same six defect patches were applied to the AI runs and to the manual suite.
- Generation used one model (`gemini-3.5-flash-lite`) and one prompt version (`v1`), recorded in
  every row.
- Both approaches were executed by committed scripts (`scripts/run-experiment.py`,
  `scripts/run-defects.sh`) on the same machine and toolchain.

### 7.3.2 Residual threats

| Threat | Effect | Mitigation / status |
|--------|--------|---------------------|
| Shared state between AI tests | A definition may pass or fail because an earlier definition changed the database; this is the most plausible explanation for detecting the duplicate-email defect | Acknowledged in Section 5.4.2; the manual suite is order-independent because each test arranges its own data. Execution order is not exported, so the effect is not quantified |
| AI tests are single request and path ID is fixed at `1` | Defects needing arranged state (04, 05, 06) cannot be tested by construction | Treated as a property of the approach, and called out as such; it reduces both coverage and defect detection for structural reasons |
| Auto-approval of valid definitions | Human review could remove wrong expectations; auto-approval leaves them in the suite | Documented as an experiment policy; approach D (AI + review) is future work |
| Manual suite is AI-assisted | The "manual" baseline is not pure human authoring, so development-time and quality comparisons are not human-versus-AI | `docs/baseline.md` §4 labels the baseline as AI-assisted; the evaluation compares artefact quality, not human effort |
| Different execution harnesses | Manual tests run under Maven/JUnit; AI tests run through the assistant's REST Assured engine and a database reset | Only pass/fail, coverage and defect detection are compared; execution-time values are explicitly marked non-comparable |
| Defect detection depends on a baseline | A defect counts only if it adds a new failing test, avoiding credit for tests that were already failing | Implemented in the Week 12 runner and visible in `experiment-defects.csv` (`baseline_failures`, `defect_failures`, `new_failures`) |
| Patch application and rebuild | A failed patch application or stale build would look like "not detected" | The runner requires a clean `sample-api/src`, applies and reverts each patch with `git apply`, and rebuilds before each defect run |
| Only one manual run | Manual results have no observed variance | The manual values reproduce the Week 4 and Week 10 measurements (94.24% / 78.72%), which supports stability |
| Week 10 partial AI suite | Its 31.70% / 6.38% could be confused with the experiment | Clearly marked as superseded in `docs/results/coverage.md` and not used in Chapter 5 |
| Timing measured inside a busy environment | Generation time can include rate-limit pacing; execution time can include JVM warm-up | Generation includes the configured `request-delay`; only generation/development times are compared descriptively |

## 7.4 External validity

External validity asks whether the findings generalise beyond this experiment.

| Threat | Scope | Comment |
|--------|-------|---------|
| One API, one domain | 15 operations, 347 lines, 47 branches | A larger or more complex API may change coverage and defect-detection results in either direction |
| One language and framework | Java 17 bytecode, Spring Boot 3.5, REST Assured, JaCoCo, PIT | Results for Node, Python or GraphQL APIs are not covered |
| One model | `gemini-3.5-flash-lite` | Other models, sizes or providers were not tested |
| One prompt | `v1` | Prompt wording is a known driver of LLM output; a different prompt could change boundary coverage |
| One configuration of the assistant | Single-request definitions, no operation descriptions in the prompt | Fixing either would change the measured behaviour; the evaluation measures this configuration |
| Small defect set | 6 patches | Detection percentages (6/6 vs 1/6) are coarse |
| Free-tier hosting | Rate limits, model availability | The experiment had no failed endpoint in the final runs, so quota pressure is not represented |
| No local model | Approach C skipped | The study says nothing about locally hosted models |
| Single environment | Windows 11, JDK 25, Docker, PostgreSQL 16 | Absolute times are machine-specific; relative comparisons are less affected |

## 7.5 Conclusion validity

Conclusion validity asks whether the stated conclusions follow from the data.

- **Sample size.** n = 3 for Gemini and n = 1 for the manual suite. Only descriptive statistics
  (mean and range) are reported. No significance test is claimed, and the 2σ outlier check in
  `week15-summary.md` is reported with an explicit warning that it has little power.
- **Variance.** Run-to-run spreads are small for coverage (line 2.60 points, branch 2.13 points)
  but larger for generation time (7.36 s) and development time (7.37 s). Coverage conclusions are
  therefore more stable than timing conclusions.
- **Ceiling effects.** The manual suite already reaches 94.24% line coverage on this API, leaving
  only 5.76 points of headroom; a coverage gap of 36.12 points is still large, but the manual
  ceiling limits how much better a competing suite could look on this metric.
- **Binary defect outcome.** Each defect is detected or not; with six defects, one difference moves
  the percentage by 16.67 points. The direction (6/6 vs 1/6 in every run) is consistent, but the
  magnitude is coarse.
- **Consistency of the AI result.** All three runs detected exactly one defect and missed the same
  five, and all three had 16–17 failures. The pattern is stable across repetitions, which supports
  the qualitative conclusion even with n = 3.
- **Data integrity.** The analysis script re-derived every total from the CSV and all 25 checks
  passed, so the reported numbers are internally consistent.

## 7.6 Reliability and reproducibility

| Threat | Status |
|--------|--------|
| LLM non-determinism | Three independent runs; model and prompt version recorded in every row; raw responses were stored in `test_generations` during the runs |
| Model drift | `gemini-3.5-flash-lite` is a hosted model identifier that Google can change; `gemini-2.5-flash` had already been retired for this key (`docs/progress.md`, Week 6) |
| Prompt drift | Prompt templates are versioned files under `resources/prompts/v1/` and the version is stored with every generation |
| Script drift | Experiment, defect and analysis scripts are committed (`scripts/`) and the analysis is deterministic from the CSV |
| Raw data availability | The repository keeps aggregated CSV files; per-test definitions and execution rows live only in the local database, which the assistant test suite clears |
| Environment dependency | The Java truststore, Docker setup and ports are documented in `README.md` and `docs/progress.md` |
| Manual comparison | The manual coverage numbers reproduce across three measurements (Weeks 4, 10 and 12); PIT and defect detection were measured once each |

## 7.7 Mitigations applied

| Mitigation | Where |
|------------|-------|
| Same environment, specification, database resets and defect set | `scripts/run-experiment.py`, `docs/results/experiment.md` |
| Repeat generation three times and report every run | `experiment.csv` |
| Keep invalid and duplicate definitions as data | `valid_tests`, `duplicate_count`, `test_cases` |
| Detect defects only through new failing test IDs | `experiment-defects.csv` (`new_failures`) |
| Export per-defect evidence and per-class coverage | `experiment-defects.csv`, `docs/results/mutation.md` |
| Validate the data before analysing it | `scripts/analyze-experiment.py` (25 consistency checks) |
| Report ranges, missing values and outliers explicitly | `docs/results/week15-summary.md` |
| Label the manual baseline as AI-assisted | `docs/baseline.md` §4 |
| State limitations instead of hiding them | Chapter 6 |

## 7.8 Residual risk and what would strengthen the study

The largest residual risks are (1) the single-request definition format, which suppresses AI defect
detection for stateful rules; (2) the prompt's missing operation descriptions, which removes
business-rule information the model could otherwise use; and (3) the small sample of one manual
run and three AI runs on one API. A stronger follow-up would:

1. add fixtures or multi-step definitions so generated tests can arrange state;
2. include operation descriptions in the prompt and re-run the same three-generation protocol;
3. measure a genuinely human-authored, human-timed baseline;
4. repeat the protocol on at least one larger API and a second model;
5. export per-test execution outcomes so the failure taxonomy can be quantified.

Until then, the defensible claim is the bounded one: on this sample API, with this model and
prompt, the manual suite achieved substantially higher line coverage (94.24% vs 58.12%), branch
coverage (78.72% vs 16.06%) and fault detection (6/6 vs 1/6), while the AI approach produced a
structurally valid 59–61-definition suite in about 35–42 seconds and detected one of the six
defects consistently.
