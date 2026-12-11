# -*- coding: utf-8 -*-
"""
Week 12 experiment runner.

Runs:
  A: manual sample-api suite (coverage, PIT, defect detection)
  B: three Gemini generations for the full 15-endpoint sample spec, each with
     validation counts, auto-approval of valid tests, execution, coverage and
     defect detection.

Outputs:
  docs/results/experiment.csv
  docs/results/experiment-defects.csv

Usage (run from the repository root with GEMINI_API_KEY and JAVA_TOOL_OPTIONS set):
  python scripts/run-experiment.py
"""

import csv
import json
import os
import re
import shutil
import subprocess
import sys
import time
import urllib.error
import urllib.request
import xml.etree.ElementTree as ET
from datetime import datetime
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SAMPLE = ROOT / "sample-api"
ASSISTANT = ROOT / "assistant-backend"
DOCS = ROOT / "docs"
RESULTS = DOCS / "results"
EXPERIMENT_CSV = RESULTS / "experiment.csv"
DEFECT_CSV = RESULTS / "experiment-defects.csv"
SPEC = ROOT / "docs" / "openapi.json"

ASSISTANT_URL = os.environ.get("ASSISTANT_URL", "http://localhost:8081")
SAMPLE_URL = os.environ.get("SAMPLE_API_URL", "http://localhost:8080")
JACOCO_VERSION = "0.8.16"
AGENT_JAR = Path.home() / ".m2" / "repository" / "org" / "jacoco" / "org.jacoco.agent" / JACOCO_VERSION / f"org.jacoco.agent-{JACOCO_VERSION}-runtime.jar"
CLI_JAR = Path.home() / ".m2" / "repository" / "org" / "jacoco" / "org.jacoco.cli" / JACOCO_VERSION / f"org.jacoco.cli-{JACOCO_VERSION}-nodeps.jar"
SAMPLE_JAR = SAMPLE / "target" / "sample-api-0.0.1-SNAPSHOT.jar"
ASSISTANT_JAR = ASSISTANT / "target" / "assistant-backend-0.0.1-SNAPSHOT.jar"
WORK = ROOT / ".experiment-work"

DEFECTS = [
    ("01-remove-user-age-minimum.patch", "Remove minimum age validation"),
    ("02-allow-user-age-121.patch", "Allow age 121"),
    ("03-duplicate-email-wrong-status.patch", "Duplicate email returns 400"),
    ("04-allow-cancel-shipped-order.patch", "Allow cancelling shipped order"),
    ("05-remove-stock-check.patch", "Remove stock check"),
    ("06-allow-pending-to-shipped.patch", "Allow PENDING to SHIPPED"),
]

HEADERS = [
    "approach", "run_id", "model_name", "prompt_version", "tests_generated",
    "schema_valid_count", "unsupported_count", "duplicate_count", "schema_invalid_count",
    "valid_tests", "invalid_tests", "approved_tests", "passed", "failed",
    "execution_invalid", "execution_error", "line_coverage", "branch_coverage",
    "mutation_score", "defects_detected", "generation_seconds", "execution_seconds",
    "development_seconds", "generation_failures", "failed_endpoints", "notes",
]

DEFECT_HEADERS = [
    "experiment_run_id", "baseline_run_id", "defect", "description",
    "baseline_failures", "defect_failures", "new_failures", "detected",
]


def write_defect_csv(rows):
    with open(DEFECT_CSV, "w", encoding="utf-8", newline="") as handle:
        writer = csv.DictWriter(handle, fieldnames=DEFECT_HEADERS, lineterminator="\n")
        writer.writeheader()
        writer.writerows(rows)


def run(cmd, cwd=None, log=None, env=None, check=True):
    log_file = open(log, "w", encoding="utf-8") if log else subprocess.DEVNULL
    try:
        result = subprocess.run(cmd, cwd=cwd, env=env, stdout=log_file,
                                stderr=subprocess.STDOUT, text=True)
        if check and result.returncode != 0:
            raise RuntimeError(f"Command failed ({result.returncode}): {' '.join(map(str, cmd))}")
        return result
    finally:
        if log:
            log_file.close()


def mvn(module, args, log):
    wrapper = module / ("mvnw.cmd" if os.name == "nt" else "mvnw")
    cmd = (["cmd", "/c", str(wrapper)] if os.name == "nt" else [str(wrapper)]) + args
    return run(cmd, cwd=module, log=log)


def http_json(method, path, body=None, raw=False, timeout=900):
    data = None
    headers = {}
    if body is not None:
        if raw:
            data = body.encode("utf-8")
            headers["Content-Type"] = "application/json"
        else:
            data = json.dumps(body).encode("utf-8")
            headers["Content-Type"] = "application/json"
    request = urllib.request.Request(ASSISTANT_URL + path, data=data, method=method, headers=headers)
    try:
        with urllib.request.urlopen(request, timeout=timeout) as response:
            text = response.read().decode("utf-8")
            return json.loads(text) if text else None
    except urllib.error.HTTPError as error:
        text = error.read().decode("utf-8", errors="replace")
        raise RuntimeError(f"{method} {path} returned {error.code}: {text[:800]}")


def http_code(url, timeout=3):
    try:
        with urllib.request.urlopen(url, timeout=timeout) as response:
            return response.status
    except urllib.error.HTTPError as error:
        return error.code
    except Exception:
        return 0


def wait_url(url, expected=200, timeout=90):
    for _ in range(timeout):
        if http_code(url, timeout=2) == expected:
            return True
        time.sleep(1)
    return False


def wait_any(url, timeout=90):
    for _ in range(timeout):
        if http_code(url, timeout=2) != 0:
            return True
        time.sleep(1)
    return False


def psql(sql):
    result = subprocess.run(
        ["docker", "compose", "exec", "-T", "postgres", "psql", "-U", "postgres",
         "-d", "assistant_db", "-tA", "-c", sql],
        cwd=ROOT, capture_output=True, text=True, check=True)
    return result.stdout.strip()


def start_sample(agent, tag):
    log = WORK / f"experiment-sample-{tag}.log"
    cmd = ["java"]
    if agent:
        cmd.append(f"-javaagent:{AGENT_JAR}=output=tcpserver,address=localhost,port=6300,"
                   "includes=com.example.sampleapi.*")
    cmd += ["-jar", str(SAMPLE_JAR)]
    proc = subprocess.Popen(cmd, cwd=SAMPLE, stdout=open(log, "w", encoding="utf-8"),
                            stderr=subprocess.STDOUT)
    if not wait_url(SAMPLE_URL + "/v3/api-docs", 200, 90):
        stop_proc(proc)
        raise RuntimeError(f"sample-api did not start ({tag}); see {log}")
    return proc


def stop_proc(proc):
    if proc is None:
        return
    if proc.poll() is None:
        proc.terminate()
        try:
            proc.wait(timeout=10)
        except subprocess.TimeoutExpired:
            proc.kill()
            proc.wait(timeout=10)


def start_assistant(env):
    if http_code(ASSISTANT_URL + "/api/projects/0/tests") != 0:
        raise RuntimeError("assistant port 8081 is already in use; stop the running app first")
    log = WORK / "experiment-assistant.log"
    proc = subprocess.Popen(["java", "-jar", str(ASSISTANT_JAR)], cwd=ROOT, env=env,
                            stdout=open(log, "w", encoding="utf-8"), stderr=subprocess.STDOUT)
    if not wait_any(ASSISTANT_URL + "/api/projects/0/tests", 90):
        stop_proc(proc)
        raise RuntimeError(f"assistant did not start; see {log}")
    return proc


def parse_jacoco(path):
    root = ET.parse(path).getroot()
    def counter(name):
        node = root.find(f"counter[@type='{name}']")
        if node is None:
            return 0, 0
        return int(node.get("covered", 0)), int(node.get("missed", 0))
    lc, lm = counter("LINE")
    bc, bm = counter("BRANCH")
    return (lc, lm, bc, bm)


def pct(covered, missed):
    total = covered + missed
    return round(100.0 * covered / total, 2) if total else 0.0


def parse_pit():
    path = SAMPLE / "target" / "pit-reports" / "mutations.csv"
    if not path.exists():
        return None
    killed = total = 0
    with open(path, encoding="utf-8", newline="") as handle:
        for row in csv.reader(handle):
            if len(row) >= 6:
                total += 1
                if row[5] == "KILLED":
                    killed += 1
    return round(100.0 * killed / total, 2) if total else None


def parse_manual_defects():
    path = RESULTS / "defect-detection.md"
    if not path.exists():
        return 0
    match = re.search(r"Detected \*\*(\d+)/\d+\*\*", path.read_text(encoding="utf-8"))
    return int(match.group(1)) if match else 0


def coverage_report(exec_path, tag):
    html = SAMPLE / "target" / f"jacoco-experiment-{tag}"
    xml = html / "jacoco.xml"
    csv_path = html / "jacoco.csv"
    html.mkdir(parents=True, exist_ok=True)
    run(["java", "-jar", str(CLI_JAR), "dump", "--address", "localhost", "--port", "6300",
         "--destfile", str(exec_path)],
        cwd=SAMPLE, log=WORK / f"jacoco-dump-{tag}.log")
    run(["java", "-jar", str(CLI_JAR), "report", str(exec_path),
         "--classfiles", str(SAMPLE / "target" / "classes"),
         "--sourcefiles", str(SAMPLE / "src" / "main" / "java"),
         "--html", str(html), "--xml", str(xml), "--csv", str(csv_path)],
        cwd=SAMPLE, log=WORK / f"jacoco-report-{tag}.log")
    return parse_jacoco(xml)


def failure_set(project_id, run_id):
    results = http_json("GET", f"/api/projects/{project_id}/results")
    return {
        item["testCaseId"]
        for item in results
        if item.get("runId") == run_id and item.get("result") != "PASSED"
    }


def execute_and_results(project_id):
    summary = http_json("POST", f"/api/projects/{project_id}/execute")
    failures = failure_set(project_id, summary["runId"])
    return summary, failures


def approve_valid(project_id):
    psql(f"UPDATE test_cases SET review_status='APPROVED' "
         f"WHERE project_id={project_id} AND validation_status='VALID';")


def defect_detection(project_id, experiment_run_id, baseline_run_id,
                     baseline_failures, tag, defect_rows):
    detected = 0
    for patch_name, description in DEFECTS:
        patch = DOCS / "defects" / patch_name
        run(["git", "apply", "--check", str(patch)], cwd=ROOT)
        run(["git", "apply", str(patch)], cwd=ROOT)
        try:
            mvn(SAMPLE, ["-B", "-ntp", "package", "-DskipTests"],
                WORK / f"experiment-defect-build-{tag}-{patch_name}.log")
            proc = start_sample(False, f"{tag}-{patch_name}")
            try:
                summary, failures = execute_and_results(project_id)
            finally:
                stop_proc(proc)
            new_failures = failures - baseline_failures
            hit = len(new_failures) > 0
            if hit:
                detected += 1
            defect_rows.append({
                "experiment_run_id": experiment_run_id,
                "baseline_run_id": baseline_run_id,
                "defect": patch_name,
                "description": description,
                "baseline_failures": len(baseline_failures),
                "defect_failures": len(failures),
                "new_failures": len(new_failures),
                "detected": "YES" if hit else "NO",
            })
            write_defect_csv(defect_rows)
            print(f"    {patch_name}: {'DETECTED' if hit else 'not detected'}", flush=True)
        finally:
            run(["git", "apply", "-R", str(patch)], cwd=ROOT)
            if subprocess.run(["git", "status", "--porcelain", "--", "sample-api/src"],
                              cwd=ROOT, capture_output=True, text=True).stdout.strip():
                raise RuntimeError(f"source not clean after reverting {patch_name}")
    # Restore a clean jar for the next run/coverage measurement.
    mvn(SAMPLE, ["-B", "-ntp", "package", "-DskipTests"],
        WORK / f"experiment-clean-build-{tag}.log")
    return detected


def main():
    if not os.environ.get("GEMINI_API_KEY"):
        raise SystemExit("GEMINI_API_KEY is not set")
    if not SPEC.exists():
        raise SystemExit(f"missing specification: {SPEC}")
    if os.name == "nt" and not os.environ.get("JAVA_TOOL_OPTIONS"):
        truststore = Path.home() / ".dsh" / "ca" / "java-cacerts-with-corp"
        if truststore.exists():
            os.environ["JAVA_TOOL_OPTIONS"] = (
                f"-Djavax.net.ssl.trustStore={truststore} "
                "-Djavax.net.ssl.trustStorePassword=changeit")

    RESULTS.mkdir(parents=True, exist_ok=True)
    WORK.mkdir(parents=True, exist_ok=True)
    # Docker/PostgreSQL
    run(["docker", "compose", "up", "-d"], cwd=ROOT)
    for _ in range(30):
        health = subprocess.run(
            ["docker", "inspect", "--format", "{{.State.Health.Status}}", "ai-testing-postgres"],
            cwd=ROOT, capture_output=True, text=True).stdout.strip()
        if health == "healthy":
            break
        time.sleep(2)
    if health != "healthy":
        raise SystemExit("PostgreSQL is not healthy")

    if subprocess.run(["git", "status", "--porcelain", "--", "sample-api/src"],
                      cwd=ROOT, capture_output=True, text=True).stdout.strip():
        raise SystemExit("sample-api/src is not clean")

    if not CLI_JAR.exists():
        mvn(SAMPLE, ["-q", "dependency:get",
                     f"-Dartifact=org.jacoco:org.jacoco.cli:{JACOCO_VERSION}:jar:nodeps",
                     "-Dtransitive=false"],
            WORK / "experiment-cli-download.log")
    if not AGENT_JAR.exists() or not CLI_JAR.exists():
        raise SystemExit("JaCoCo agent or CLI jar is missing")

    print("Building assistant...")
    mvn(ASSISTANT, ["-B", "-ntp", "clean", "package", "-DskipTests"],
        WORK / "experiment-assistant-build.log")

    print("Running manual baseline coverage...")
    start = time.time()
    mvn(SAMPLE, ["-B", "-ntp", "clean", "verify"],
        WORK / "experiment-manual-verify.log")
    manual_seconds = round(time.time() - start, 2)
    manual_coverage = parse_jacoco(SAMPLE / "target" / "site" / "jacoco" / "jacoco.xml")

    print("Running manual PIT...")
    mvn(SAMPLE, ["-B", "-ntp", "-Pmutation", "test-compile",
                 "org.pitest:pitest-maven:mutationCoverage"],
        WORK / "experiment-pit.log")
    manual_mutation = parse_pit()

    print("Running manual defect detection...")
    bash = shutil.which("bash") or "bash"
    run([bash, str(ROOT / "scripts" / "run-defects.sh")], cwd=ROOT,
        log=WORK / "experiment-manual-defects.log")
    manual_defects = parse_manual_defects()

    manual_lc, manual_lm, manual_bc, manual_bm = manual_coverage
    rows = [{
        "approach": "MANUAL", "run_id": "manual-1", "model_name": "manual-suite",
        "prompt_version": "NA", "tests_generated": 30, "schema_valid_count": 30,
        "unsupported_count": 0, "duplicate_count": 0, "schema_invalid_count": 0,
        "valid_tests": 30, "invalid_tests": 0, "approved_tests": 30,
        "passed": 30, "failed": 0, "execution_invalid": 0, "execution_error": 0,
        "line_coverage": pct(manual_lc, manual_lm),
        "branch_coverage": pct(manual_bc, manual_bm),
        "mutation_score": manual_mutation, "defects_detected": manual_defects,
        "generation_seconds": 0, "execution_seconds": manual_seconds,
        "development_seconds": "NA", "generation_failures": 0, "failed_endpoints": "",
        "notes": "Manual suite from Weeks 2-4; authoring time not instrumented; "
                 "coverage from mvn verify; PIT from mutation profile; defects from runner.",
    }]

    with open(EXPERIMENT_CSV, "w", encoding="utf-8", newline="") as handle:
        writer = csv.DictWriter(handle, fieldnames=HEADERS, lineterminator="\n")
        writer.writeheader()
        writer.writerow(rows[0])
        handle.flush()
    write_defect_csv([])

    env = os.environ.copy()
    env["GEMINI_REQUEST_DELAY"] = env.get("GEMINI_REQUEST_DELAY", "2s")
    print("Starting assistant...")
    assistant = start_assistant(env)
    defect_rows = []
    try:
        spec_text = SPEC.read_text(encoding="utf-8")
        for run_number in range(1, 4):
            print(f"\n== Gemini run {run_number} ==")
            project = http_json("POST", "/api/projects", {
                "name": f"Week 12 Gemini run {run_number}",
                "description": "Full experiment"
            })
            project_id = project["id"]
            upload = http_json("POST", f"/api/projects/{project_id}/specification",
                               spec_text, raw=True)
            print(f"  endpoints: {upload['endpointCount']}")

            generation_start = time.time()
            summary = http_json("POST", f"/api/projects/{project_id}/generate")
            generation_seconds = round(time.time() - generation_start, 2)
            tests = http_json("GET", f"/api/projects/{project_id}/tests")
            print(f"  generated={summary['generatedCount']} valid={summary['validCount']} "
                  f"invalid={summary['invalidCount']} failures={len(summary['failures'])}")

            invalid_reasons = [t.get("validationReason") or "" for t in tests
                               if t.get("validationStatus") == "INVALID"]
            duplicate = unsupported = schema_invalid = 0
            for reason in invalid_reasons:
                if "Duplicate" in reason:
                    duplicate += 1
                elif "not in the uploaded specification" in reason or "not documented" in reason:
                    unsupported += 1
                else:
                    schema_invalid += 1
            schema_valid = summary["generatedCount"] - schema_invalid

            approval_start = time.time()
            approve_valid(project_id)
            approval_seconds = round(time.time() - approval_start, 2)
            approved = sum(1 for t in tests
                           if t.get("validationStatus") == "VALID")
            model_prompt = psql(
                "SELECT model_name || '|' || COALESCE(prompt_version,'') "
                "FROM test_generations ORDER BY id DESC LIMIT 1;")
            model_name, prompt_version = (model_prompt.split("|", 1)
                                          if "|" in model_prompt else
                                          (os.environ.get("GEMINI_MODEL", "gemini-3.5-flash-lite"), "v1"))

            row = {
                "approach": "CLOUD_AI", "run_id": f"gemini-run-{run_number}-p{project_id}",
                "model_name": model_name, "prompt_version": prompt_version,
                "tests_generated": summary["generatedCount"],
                "schema_valid_count": schema_valid, "unsupported_count": unsupported,
                "duplicate_count": duplicate, "schema_invalid_count": schema_invalid,
                "valid_tests": summary["validCount"], "invalid_tests": summary["invalidCount"],
                "approved_tests": approved, "passed": 0, "failed": 0,
                "execution_invalid": 0, "execution_error": 0,
                "line_coverage": 0.0, "branch_coverage": 0.0, "mutation_score": "NA",
                "defects_detected": 0, "generation_seconds": generation_seconds,
                "execution_seconds": 0.0,
                "development_seconds": round(generation_seconds + approval_seconds, 2),
                "generation_failures": len(summary["failures"]),
                "failed_endpoints": "; ".join(summary["failures"]),
                "notes": "Full 15-endpoint spec; valid tests auto-approved; mutation not measured."
            }

            if approved == 0:
                row["notes"] = "No approved tests; coverage/defects skipped. " + row["notes"]
                rows.append(row)
                with open(EXPERIMENT_CSV, "a", encoding="utf-8", newline="") as handle:
                    csv.DictWriter(handle, fieldnames=HEADERS, lineterminator="\n").writerow(row)
                continue

            print("  measuring baseline execution + AI coverage...")
            proc = start_sample(True, f"run{run_number}")
            try:
                exec_summary, baseline_failures = execute_and_results(project_id)
                exec_path = SAMPLE / "target" / f"experiment-ai-{run_number}.exec"
                coverage = coverage_report(exec_path, f"run{run_number}")
            finally:
                stop_proc(proc)

            row["passed"] = exec_summary["passed"]
            row["failed"] = exec_summary["failed"]
            row["execution_invalid"] = exec_summary["invalid"]
            row["execution_error"] = exec_summary["error"]
            row["execution_seconds"] = round(exec_summary["durationMs"] / 1000.0, 2)
            row["line_coverage"] = pct(coverage[0], coverage[1])
            row["branch_coverage"] = pct(coverage[2], coverage[3])

            print("  defect detection...")
            row["defects_detected"] = defect_detection(
                project_id, row["run_id"], exec_summary["runId"], baseline_failures,
                f"run{run_number}", defect_rows)

            rows.append(row)
            with open(EXPERIMENT_CSV, "a", encoding="utf-8", newline="") as handle:
                csv.DictWriter(handle, fieldnames=HEADERS, lineterminator="\n").writerow(row)
            print(f"  row written: passed={row['passed']} failed={row['failed']} "
                  f"line={row['line_coverage']} defects={row['defects_detected']}")
    finally:
        stop_proc(assistant)

    write_defect_csv(defect_rows)

    print(f"\nCSV: {EXPERIMENT_CSV}")
    print(f"Defect details: {DEFECT_CSV}")
    print("Manual:", rows[0]["line_coverage"], "/", rows[0]["branch_coverage"],
          "mutation", rows[0]["mutation_score"], "defects", rows[0]["defects_detected"])
    for row in rows[1:]:
        print(row["run_id"], "line", row["line_coverage"], "branch", row["branch_coverage"],
              "passed", row["passed"], "failed", row["failed"], "defects", row["defects_detected"])


if __name__ == "__main__":
    main()
