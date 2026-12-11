#!/usr/bin/env bash
#
# Week 11 controlled-defect runner.
#
# Applies each patch from docs/defects to the sample-api source, runs the manual
# JUnit 5 + REST Assured suite, records whether the defect was detected, and reverts
# the patch. Source changes are always restored.
#
# Usage:
#   ./scripts/run-defects.sh
#
# Requires Docker Desktop/PostgreSQL and a clean sample-api/src tree.

set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
RESULTS_DIR="$ROOT/docs/results"
DEFECT_DIR="$ROOT/docs/defects"
RESULTS_FILE="$RESULTS_DIR/defect-detection.md"
CURRENT_PATCH=""

declare -A DESCRIPTIONS=(
  ["01-remove-user-age-minimum.patch"]="Remove the minimum age validation (age 0 becomes accepted)"
  ["02-allow-user-age-121.patch"]="Change the maximum age from 120 to 121"
  ["03-duplicate-email-wrong-status.patch"]="Return 400 instead of 409 for a duplicate email"
  ["04-allow-cancel-shipped-order.patch"]="Allow a shipped order to be cancelled"
  ["05-remove-stock-check.patch"]="Remove the order stock check"
  ["06-allow-pending-to-shipped.patch"]="Allow PENDING to jump directly to SHIPPED"
)

declare -A EXPECTED_TESTS=(
  ["01-remove-user-age-minimum.patch"]="UserApiTest.ageOutsideRangeReturns400"
  ["02-allow-user-age-121.patch"]="UserApiTest.ageOutsideRangeReturns400"
  ["03-duplicate-email-wrong-status.patch"]="UserApiTest.duplicateEmailReturns409"
  ["04-allow-cancel-shipped-order.patch"]="OrderApiTest.cannotCancelShippedOrder"
  ["05-remove-stock-check.patch"]="OrderApiTest.insufficientStockReturns409"
  ["06-allow-pending-to-shipped.patch"]="OrderApiTest.invalidStatusTransitionReturns409"
)

fail() {
  echo "ERROR: $*" >&2
  exit 1
}

cleanup() {
  if [ -n "$CURRENT_PATCH" ]; then
    git apply -R "$CURRENT_PATCH" 2>/dev/null || git checkout -- sample-api/src
  fi
}
trap cleanup EXIT

cd "$ROOT"
mkdir -p "$RESULTS_DIR"

if ! git diff --quiet -- sample-api/src; then
  fail "sample-api/src has uncommitted changes; commit/stash them before running defects"
fi

docker compose up -d >/dev/null
for i in $(seq 1 30); do
  health=$(docker inspect --format "{{.State.Health.Status}}" ai-testing-postgres 2>/dev/null || true)
  [ "$health" = "healthy" ] && break
  sleep 2
done
[ "${health:-}" = "healthy" ] || fail "PostgreSQL did not become healthy"

rows=""
detected_count=0
total_count=0

for patch in "$DEFECT_DIR"/*.patch; do
  id="$(basename "$patch")"
  description="${DESCRIPTIONS[$id]:-$id}"
  expected="${EXPECTED_TESTS[$id]:-manual suite}"

  health=$(docker inspect --format "{{.State.Health.Status}}" ai-testing-postgres 2>/dev/null || true)
  [ "$health" = "healthy" ] || fail "PostgreSQL stopped before $id"

  git apply --check "$patch" || fail "Patch does not apply cleanly: $id"
  git apply "$patch"
  CURRENT_PATCH="$patch"

  echo "Running manual suite with $id..."
  start=$(date +%s)
  log="$ROOT/sample-api/target/defect-${id%.patch}.log"
  if (cd "$ROOT/sample-api" && ./mvnw -B -ntp test) > "$log" 2>&1; then
    detected="NO"
    detected_text="No"
  else
    detected="YES"
    detected_text="Yes"
    detected_count=$((detected_count + 1))
  fi
  duration=$(( $(date +%s) - start ))
  total_count=$((total_count + 1))

  git apply -R "$patch" || fail "Could not revert $id; restore sample-api/src manually"
  CURRENT_PATCH=""

  rows+="| $id | $description | $expected | $detected_text | ${duration}s |\n"
  echo "  detected: $detected (${duration}s, log: sample-api/target/defect-${id%.patch}.log)"
done

if ! git diff --quiet -- sample-api/src; then
  fail "sample-api/src is not clean after the defect runs"
fi

{
  echo "# Controlled defect detection — manual suite"
  echo
  echo "Date: $(date +%Y-%m-%d)  "
  echo "Command: \`./scripts/run-defects.sh\`  "
  echo "Suite: manual JUnit 5 + REST Assured (sample-api)"
  echo
  echo "| Patch | Defect | Expected detecting test | Detected | Duration |"
  echo "|-------|--------|--------------------------|----------|----------|"
  printf "%b" "$rows"
  echo
  echo "Detected **$detected_count/$total_count** controlled defects."
  echo
  echo "Each patch was applied with \`git apply\`, the suite was run, and the patch was"
  echo "reverted with \`git apply -R\`. Test logs are in \`sample-api/target/defect-*.log\`."
} > "$RESULTS_FILE"

echo
echo "Detected $detected_count/$total_count defects."
echo "Report: $RESULTS_FILE"

[ "$detected_count" -eq "$total_count" ] || exit 1
