#!/usr/bin/env bash
#
# Week 10 repeatable coverage run.
#
# Usage:
#   PROJECT_ID=1 ./scripts/run-coverage.sh
#   ./scripts/run-coverage.sh 1
#
# Requires:
#   - Docker Desktop with PostgreSQL running (the script starts the compose service)
#   - an assistant project with at least one approved VALID test
#   - JDK 17+, Maven Wrapper, curl and Python
#
# It runs the manual sample-api suite, starts sample-api with the JaCoCo agent,
# executes the approved AI suite through the assistant, and writes:
#   docs/results/coverage.md
#   docs/results/execution.json
#   docs/results/evaluation.json
# It also stores both coverage reports in evaluation_reports.

set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PROJECT_ID="${1:-${PROJECT_ID:-}}"
ASSISTANT_URL="${ASSISTANT_URL:-http://localhost:8081}"
SAMPLE_API_URL="${SAMPLE_API_URL:-http://localhost:8080}"
JACOCO_VERSION="${JACOCO_VERSION:-0.8.16}"
PYTHON="${PYTHON:-python}"

if [ -z "$PROJECT_ID" ]; then
  echo "Usage: PROJECT_ID=<project-id> ./scripts/run-coverage.sh [project-id]"
  exit 1
fi

AGENT_JAR="$HOME/.m2/repository/org/jacoco/org.jacoco.agent/$JACOCO_VERSION/org.jacoco.agent-$JACOCO_VERSION-runtime.jar"
CLI_JAR="$HOME/.m2/repository/org/jacoco/org.jacoco.cli/$JACOCO_VERSION/org.jacoco.cli-$JACOCO_VERSION-nodeps.jar"
MANUAL_XML="$ROOT/sample-api/target/site/jacoco/jacoco.xml"
AI_EXEC="$ROOT/sample-api/target/jacoco-ai.exec"
AI_REPORT="$ROOT/sample-api/target/site/jacoco-ai"
AI_XML="$AI_REPORT/jacoco.xml"
RESULTS_DIR="$ROOT/docs/results"
EXECUTION_JSON="$RESULTS_DIR/execution.json"
EVALUATION_JSON="$RESULTS_DIR/evaluation.json"
COVERAGE_MD="$RESULTS_DIR/coverage.md"

SAMPLE_PID=""
ASSISTANT_PID=""
STARTED_ASSISTANT=0

fail() {
  echo "ERROR: $*" >&2
  exit 1
}

to_win_path() {
  if command -v cygpath >/dev/null 2>&1; then
    cygpath -w "$1"
  else
    printf '%s' "$1"
  fi
}

cleanup() {
  if [ -n "${SAMPLE_PID}" ]; then
    kill "$SAMPLE_PID" 2>/dev/null || true
    wait "$SAMPLE_PID" 2>/dev/null || true
  fi
  if [ "${STARTED_ASSISTANT}" = "1" ] && [ -n "${ASSISTANT_PID}" ]; then
    kill "$ASSISTANT_PID" 2>/dev/null || true
    wait "$ASSISTANT_PID" 2>/dev/null || true
  fi
}
trap cleanup EXIT

wait_for_sample_api() {
  local i code
  for i in $(seq 1 60); do
    code=$(curl -s -o /dev/null -w "%{http_code}" "$SAMPLE_API_URL/v3/api-docs" || true)
    if [ "$code" = "200" ]; then
      return 0
    fi
    sleep 1
  done
  return 1
}

wait_for_assistant() {
  local i code
  for i in $(seq 1 60); do
    code=$(curl -s -o /dev/null -w "%{http_code}" "$ASSISTANT_URL/api/projects/$PROJECT_ID/tests" || true)
    if [ "$code" != "000" ]; then
      return 0
    fi
    sleep 1
  done
  return 1
}

parse_overall() {
  "$PYTHON" - "$1" <<'PY'
import sys
import xml.etree.ElementTree as ET

root = ET.parse(sys.argv[1]).getroot()
def counter(name):
    node = root.find("counter[@type='%s']" % name)
    if node is None:
        return 0, 0
    return int(node.get("covered", "0")), int(node.get("missed", "0"))
line_covered, line_missed = counter("LINE")
branch_covered, branch_missed = counter("BRANCH")
print(line_covered, line_missed, branch_covered, branch_missed)
PY
}

post_coverage() {
  local approach="$1" lc="$2" lm="$3" bc="$4" bm="$5"
  local body status
  body="{\"approach\":\"$approach\",\"lineCovered\":$lc,\"lineMissed\":$lm,\"branchCovered\":$bc,\"branchMissed\":$bm}"
  status=$(curl -sS -X POST "$ASSISTANT_URL/api/projects/$PROJECT_ID/evaluation" \
    -H "Content-Type: application/json" \
    -d "$body" \
    -o "$ROOT/assistant-backend/target/${approach}-evaluation.json" \
    -w "%{http_code}")
  if [ "$status" != "200" ]; then
    cat "$ROOT/assistant-backend/target/${approach}-evaluation.json" >&2 || true
    fail "Could not store $approach coverage (HTTP $status)"
  fi
}

mkdir -p "$RESULTS_DIR"

echo "== Week 10 coverage =="
echo "Project: $PROJECT_ID"
echo "Assistant: $ASSISTANT_URL"
echo "Sample API: $SAMPLE_API_URL"

# 1. Database
cd "$ROOT"
docker compose up -d >/dev/null
for i in $(seq 1 30); do
  health=$(docker inspect --format "{{.State.Health.Status}}" ai-testing-postgres 2>/dev/null || true)
  if [ "$health" = "healthy" ]; then
    break
  fi
  sleep 2
done
[ "${health:-}" = "healthy" ] || fail "PostgreSQL did not become healthy"

# 2. Start the assistant if it is not already running
code=$(curl -s -o /dev/null -w "%{http_code}" "$ASSISTANT_URL/api/projects/$PROJECT_ID/tests" || true)
if [ "$code" = "000" ]; then
  echo "Building and starting assistant backend..."
  (cd "$ROOT/assistant-backend" && ./mvnw -B -ntp clean package -DskipTests \
    > "$ROOT/assistant-backend/target/coverage-build.log" 2>&1)
  [ -f "$ROOT/assistant-backend/target/assistant-backend-0.0.1-SNAPSHOT.jar" ] \
    || fail "Assistant jar was not built"

  ASSISTANT_JAR_WIN="$(to_win_path "$ROOT/assistant-backend/target/assistant-backend-0.0.1-SNAPSHOT.jar")"
  java -jar "$ASSISTANT_JAR_WIN" \
    > "$ROOT/assistant-backend/target/coverage-assistant.log" 2>&1 &
  ASSISTANT_PID=$!
  STARTED_ASSISTANT=1
  wait_for_assistant || fail "Assistant backend did not start"
fi

code=$(curl -s -o "$ROOT/assistant-backend/target/coverage-tests.json" -w "%{http_code}" "$ASSISTANT_URL/api/projects/$PROJECT_ID/tests")
[ "$code" = "200" ] || fail "Project $PROJECT_ID was not found in the assistant (HTTP $code)"

APPROVED=$("$PYTHON" - "$ROOT/assistant-backend/target/coverage-tests.json" <<'PY'
import json, sys
tests = json.load(open(sys.argv[1], encoding="utf-8"))
print(sum(1 for t in tests if t.get("reviewStatus") == "APPROVED"
          and t.get("validationStatus") == "VALID"))
PY
)
[ "$APPROVED" -gt 0 ] || fail "Project has no approved VALID tests to execute"

# 4. Manual suite and JaCoCo
echo "Running manual coverage suite..."
cd "$ROOT/sample-api"
./mvnw -B -ntp clean verify > "$ROOT/sample-api/target/coverage-manual.log" 2>&1
[ -f "$MANUAL_XML" ] || fail "Manual JaCoCo XML was not produced"
read -r MANUAL_LC MANUAL_LM MANUAL_BC MANUAL_BM <<< "$(parse_overall "$MANUAL_XML")"

# 5. Start sample-api with the JaCoCo agent
if ! curl -s -o /dev/null "$SAMPLE_API_URL/v3/api-docs"; then
  :
else
  fail "sample-api is already running on $SAMPLE_API_URL; stop it before measuring AI coverage"
fi

[ -f "$AGENT_JAR" ] || fail "JaCoCo agent not found: $AGENT_JAR"
if [ ! -f "$CLI_JAR" ]; then
  echo "Downloading JaCoCo CLI..."
  (cd "$ROOT/sample-api" && ./mvnw -q dependency:get \
    -Dartifact="org.jacoco:org.jacoco.cli:$JACOCO_VERSION:jar:nodeps" \
    -Dtransitive=false > "$ROOT/sample-api/target/coverage-cli-download.log" 2>&1)
fi
[ -f "$CLI_JAR" ] || fail "JaCoCo CLI not found: $CLI_JAR"

rm -f "$AI_EXEC"
rm -rf "$AI_REPORT"
mkdir -p "$AI_REPORT"

echo "Starting sample-api with JaCoCo agent..."
AGENT_JAR_WIN="$(to_win_path "$AGENT_JAR")"
AI_EXEC_WIN="$(to_win_path "$AI_EXEC")"
SAMPLE_JAR_WIN="$(to_win_path "$ROOT/sample-api/target/sample-api-0.0.1-SNAPSHOT.jar")"
CLI_JAR_WIN="$(to_win_path "$CLI_JAR")"
java -javaagent:"$AGENT_JAR_WIN=output=tcpserver,address=localhost,port=6300,includes=com.example.sampleapi.*" \
  -jar "$SAMPLE_JAR_WIN" \
  > "$ROOT/sample-api/target/coverage-sample-api.log" 2>&1 &
SAMPLE_PID=$!
wait_for_sample_api || fail "sample-api did not start with the JaCoCo agent"

# 6. Execute the approved AI suite through the assistant
echo "Executing approved AI suite..."
code=$(curl -sS -X POST "$ASSISTANT_URL/api/projects/$PROJECT_ID/execute" \
  -o "$EXECUTION_JSON" -w "%{http_code}")
if [ "$code" != "200" ]; then
  cat "$EXECUTION_JSON" >&2 || true
  fail "Execution failed (HTTP $code)"
fi

# Dump coverage while the agent's TCP server is still running, then stop the app.
java -jar "$CLI_JAR_WIN" dump --address localhost --port 6300 --destfile "$AI_EXEC_WIN" \
  > "$ROOT/sample-api/target/coverage-dump.log" 2>&1
[ -s "$AI_EXEC" ] || fail "JaCoCo dump produced an empty coverage file"

kill "$SAMPLE_PID" 2>/dev/null || true
wait "$SAMPLE_PID" 2>/dev/null || true
SAMPLE_PID=""

# 7. Generate the AI coverage report
echo "Generating AI coverage report..."
CLASSFILES_WIN="$(to_win_path "$ROOT/sample-api/target/classes")"
SOURCEFILES_WIN="$(to_win_path "$ROOT/sample-api/src/main/java")"
AI_REPORT_WIN="$(to_win_path "$AI_REPORT")"
AI_XML_WIN="$(to_win_path "$AI_XML")"
AI_CSV_WIN="$(to_win_path "$AI_REPORT/jacoco.csv")"
java -jar "$CLI_JAR_WIN" report "$AI_EXEC_WIN" \
  --classfiles "$CLASSFILES_WIN" \
  --sourcefiles "$SOURCEFILES_WIN" \
  --html "$AI_REPORT_WIN" \
  --xml "$AI_XML_WIN" \
  --csv "$AI_CSV_WIN" \
  > "$ROOT/sample-api/target/coverage-cli.log" 2>&1
[ -f "$AI_XML" ] || fail "AI JaCoCo XML was not produced"
read -r AI_LC AI_LM AI_BC AI_BM <<< "$(parse_overall "$AI_XML")"

# 8. Store both reports in evaluation_reports
post_coverage "MANUAL" "$MANUAL_LC" "$MANUAL_LM" "$MANUAL_BC" "$MANUAL_BM"
post_coverage "CLOUD_AI" "$AI_LC" "$AI_LM" "$AI_BC" "$AI_BM"
curl -sS "$ASSISTANT_URL/api/projects/$PROJECT_ID/evaluation" > "$EVALUATION_JSON"

# 9. Write a human-readable comparison
"$PYTHON" - "$MANUAL_XML" "$AI_XML" "$COVERAGE_MD" "$PROJECT_ID" "$APPROVED" \
  "$EXECUTION_JSON" "$EVALUATION_JSON" <<'PY'
import datetime
import json
import sys
import xml.etree.ElementTree as ET

manual_xml, ai_xml, output, project_id, approved, execution_json, evaluation_json = sys.argv[1:8]

def counter(node, name):
    found = node.find("counter[@type='%s']" % name)
    if found is None:
        return 0, 0
    return int(found.get("covered", "0")), int(found.get("missed", "0"))

def overall(path):
    root = ET.parse(path).getroot()
    lc, lm = counter(root, "LINE")
    bc, bm = counter(root, "BRANCH")
    return (lc, lm, bc, bm)

def classes(path):
    root = ET.parse(path).getroot()
    result = {}
    for cls in root.iter("class"):
        name = cls.get("name", "").replace("/", ".")
        lc, lm = counter(cls, "LINE")
        bc, bm = counter(cls, "BRANCH")
        if lc + lm:
            result[name] = (lc, lm, bc, bm)
    return result

def pct(covered, missed):
    total = covered + missed
    return 100.0 * covered / total if total else 0.0

manual = overall(manual_xml)
ai = overall(ai_xml)
manual_classes = classes(manual_xml)
ai_classes = classes(ai_xml)
execution = json.load(open(execution_json, encoding="utf-8"))
evaluation = json.load(open(evaluation_json, encoding="utf-8"))

lines = []
lines.append("# Coverage results — Week 10\n")
lines.append(f"Date: {datetime.date.today().isoformat()}  ")
lines.append(f"Project ID: `{project_id}`  ")
lines.append(f"Approved AI tests: **{approved}**\n")
lines.append("## Overall coverage\n")
lines.append("| Suite | Line covered | Line total | Line % | Branch covered | Branch total | Branch % |")
lines.append("|-------|-------------:|-----------:|-------:|---------------:|-------------:|---------:|")
for label, data in (("Manual (JUnit + REST Assured)", manual), ("Gemini AI suite", ai)):
    lc, lm, bc, bm = data
    lines.append(f"| {label} | {lc} | {lc+lm} | {pct(lc,lm):.2f}% | {bc} | {bc+bm} | {pct(bc,bm):.2f}% |")

lines.append("\n## AI execution summary\n")
lines.append(f"- Run ID: `{execution.get('runId')}`")
lines.append(f"- Total executed: {execution.get('total')}")
lines.append(f"- Passed: {execution.get('passed')}")
lines.append(f"- Failed: {execution.get('failed')}")
lines.append(f"- Invalid: {execution.get('invalid')}")
lines.append(f"- Error: {execution.get('error')}")
lines.append(f"- Skipped: {execution.get('skipped')}")
lines.append(f"- Duration: {execution.get('durationMs')} ms")

lines.append("\n## Per-class comparison\n")
lines.append("| Class | Manual line | Manual branch | AI line | AI branch |")
lines.append("|-------|------------:|--------------:|--------:|----------:|")
for name in sorted(set(manual_classes) | set(ai_classes)):
    m = manual_classes.get(name)
    a = ai_classes.get(name)
    def fmt(data):
        if not data:
            return "—"
        lc, lm, bc, bm = data
        return f"{pct(lc,lm):.2f}% / {pct(bc,bm):.2f}%"
    m_line = f"{pct(m[0],m[1]):.2f}%" if m else "—"
    m_branch = f"{pct(m[2],m[3]):.2f}%" if m else "—"
    a_line = f"{pct(a[0],a[1]):.2f}%" if a else "—"
    a_branch = f"{pct(a[2],a[3]):.2f}%" if a else "—"
    lines.append(f"| `{name}` | {m_line} | {m_branch} | {a_line} | {a_branch} |")

lines.append("\n## Stored evaluation reports\n")
lines.append("| Approach | Line % | Branch % |")
lines.append("|----------|-------:|---------:|")
for report in evaluation:
    lines.append(f"| {report.get('approach')} | {report.get('lineCoverage'):.2f}% | {report.get('branchCoverage'):.2f}% |")

lines.append("\n## Reproduction\n")
lines.append("```bash")
lines.append(f"PROJECT_ID={project_id} ./scripts/run-coverage.sh")
lines.append("```")
lines.append("\nManual HTML report: `sample-api/target/site/jacoco/index.html`  ")
lines.append("AI HTML report: `sample-api/target/site/jacoco-ai/index.html`")

open(output, "w", encoding="utf-8", newline="\n").write("\n".join(lines) + "\n")
print(f"Manual: {pct(manual[0],manual[1]):.2f}% line / {pct(manual[2],manual[3]):.2f}% branch")
print(f"AI:     {pct(ai[0],ai[1]):.2f}% line / {pct(ai[2],ai[3]):.2f}% branch")
PY

echo
echo "Coverage report: $COVERAGE_MD"
echo "Evaluation endpoint: $ASSISTANT_URL/api/projects/$PROJECT_ID/evaluation"
