#!/usr/bin/env python3
"""Week 15 analysis: summary tables and charts for the manual vs Gemini experiment.

Reads (never writes):
    docs/results/experiment.csv
    docs/results/experiment-defects.csv
    docs/results/defect-detection.md   (manual defect results)

Writes:
    docs/results/week15-summary.md
    docs/results/charts/coverage-mutation.png
    docs/results/charts/validity-and-defects.png
    docs/results/charts/defect-detection-matrix.png
    docs/results/charts/time-by-run.png

Requires Pillow for the charts (`pip install pillow`). Everything else is stdlib.

Usage:
    python scripts/analyze-experiment.py
"""

from __future__ import annotations

import csv
import statistics
import sys
from pathlib import Path

try:
    from PIL import Image, ImageDraw, ImageFont
except ImportError:  # pragma: no cover - guidance instead of a traceback
    sys.exit(
        "Pillow is required for the charts. Install it with: python -m pip install pillow"
    )

ROOT = Path(__file__).resolve().parents[1]
CSV_PATH = ROOT / "docs" / "results" / "experiment.csv"
DEFECTS_CSV_PATH = ROOT / "docs" / "results" / "experiment-defects.csv"
DEFECTS_MD_PATH = ROOT / "docs" / "results" / "defect-detection.md"
SUMMARY_PATH = ROOT / "docs" / "results" / "week15-summary.md"
CHART_DIR = ROOT / "docs" / "results" / "charts"

APPROACH_ORDER = ["MANUAL", "CLOUD_AI", "LOCAL_AI"]
APPROACH_LABELS = {
    "MANUAL": "Manual suite",
    "CLOUD_AI": "Gemini",
    "LOCAL_AI": "Local model",
}
RUN_LABELS = {
    "manual-1": "Manual",
    "gemini-run-1-p131": "Gemini run 1",
    "gemini-run-2-p132": "Gemini run 2",
    "gemini-run-3-p133": "Gemini run 3",
}

REQUIRED_COLUMNS = [
    "approach",
    "run_id",
    "model_name",
    "prompt_version",
    "tests_generated",
    "schema_valid_count",
    "unsupported_count",
    "duplicate_count",
    "schema_invalid_count",
    "valid_tests",
    "invalid_tests",
    "approved_tests",
    "passed",
    "failed",
    "execution_invalid",
    "execution_error",
    "line_coverage",
    "branch_coverage",
    "mutation_score",
    "defects_detected",
    "generation_seconds",
    "execution_seconds",
    "development_seconds",
    "generation_failures",
    "failed_endpoints",
    "notes",
]

INTEGER_COLUMNS = [
    "tests_generated",
    "schema_valid_count",
    "unsupported_count",
    "duplicate_count",
    "schema_invalid_count",
    "valid_tests",
    "invalid_tests",
    "approved_tests",
    "passed",
    "failed",
    "execution_invalid",
    "execution_error",
    "defects_detected",
    "generation_failures",
]

FLOAT_COLUMNS = [
    "line_coverage",
    "branch_coverage",
    "mutation_score",
    "generation_seconds",
    "execution_seconds",
    "development_seconds",
]

MISSING = {"", "na", "n/a", "none", "null", "-"}

COLORS = {
    "line": "#3157d5",
    "branch": "#157a4a",
    "mutation": "#6c3ca2",
    "validity": "#157a4a",
    "defects": "#b42338",
    "generation": "#3157d5",
    "execution": "#c98a10",
    "development": "#157a4a",
    "axis": "#65708a",
    "grid": "#dde3ef",
    "ink": "#172033",
    "muted": "#65708a",
    "bad": "#b42338",
    "good": "#157a4a",
}

FONT_REGULAR = "C:/Windows/Fonts/segoeui.ttf"
FONT_SEMIBOLD = "C:/Windows/Fonts/seguisb.ttf"


# ---------------------------------------------------------------------------
# Loading and validation
# ---------------------------------------------------------------------------

def parse_number(value):
    if value is None:
        return None
    text = str(value).strip()
    if text.lower() in MISSING:
        return None
    try:
        return float(text)
    except ValueError:
        return None


def load_experiment():
    with CSV_PATH.open(newline="", encoding="utf-8") as handle:
        reader = csv.DictReader(handle)
        missing_columns = [column for column in REQUIRED_COLUMNS if column not in reader.fieldnames]
        if missing_columns:
            raise SystemExit(f"experiment.csv is missing columns: {', '.join(missing_columns)}")
        rows = []
        for raw in reader:
            if not raw.get("run_id"):
                continue
            row = {
                "approach": raw["approach"].strip(),
                "run_id": raw["run_id"].strip(),
                "model_name": raw["model_name"].strip(),
                "prompt_version": raw["prompt_version"].strip(),
                "notes": raw.get("notes", "").strip(),
                "failed_endpoints": raw.get("failed_endpoints", "").strip(),
                "numbers": {},
            }
            for column in INTEGER_COLUMNS + FLOAT_COLUMNS:
                row["numbers"][column] = parse_number(raw.get(column))
            rows.append(row)
    return rows


def load_defect_rows():
    with DEFECTS_CSV_PATH.open(newline="", encoding="utf-8") as handle:
        return list(csv.DictReader(handle))


def load_manual_defects():
    """Read the manual 6/6 table from defect-detection.md without changing it."""
    detected = {}
    if not DEFECTS_MD_PATH.exists():
        return detected
    for line in DEFECTS_MD_PATH.read_text(encoding="utf-8").splitlines():
        if not line.startswith("|") or "patch" not in line:
            continue
        cells = [cell.strip() for cell in line.strip().strip("|").split("|")]
        if len(cells) < 5:
            continue
        patch = cells[0].strip("`")
        detected[patch] = cells[3].lower().startswith("yes")
    return detected


# ---------------------------------------------------------------------------
# Metrics
# ---------------------------------------------------------------------------

def ratio(part, whole):
    if part is None or whole in (None, 0):
        return None
    return 100.0 * part / whole


def row_metrics(row):
    numbers = row["numbers"]
    generated = numbers["tests_generated"]
    approved = numbers["approved_tests"]
    defects = numbers["defects_detected"]
    # The manual row records 0 generation seconds because there is no AI step; display it as n/a.
    generation_seconds = numbers["generation_seconds"]
    if row["approach"] == "MANUAL" and generation_seconds == 0:
        generation_seconds = None
    return {
        "line_coverage": numbers["line_coverage"],
        "branch_coverage": numbers["branch_coverage"],
        "mutation_score": numbers["mutation_score"],
        "validity_rate": ratio(numbers["valid_tests"], generated),
        "pass_rate": ratio(numbers["passed"], approved),
        "defect_rate": ratio(defects, 6),
        "defects_detected": defects,
        "generation_seconds": generation_seconds,
        "execution_seconds": numbers["execution_seconds"],
        "development_seconds": numbers["development_seconds"],
        "tests_generated": generated,
        "valid_tests": numbers["valid_tests"],
        "duplicate_count": numbers["duplicate_count"],
    }


def summarize(values):
    clean = [value for value in values if value is not None]
    if not clean:
        return None
    return {
        "n": len(clean),
        "mean": statistics.fmean(clean),
        "median": statistics.median(clean),
        "min": min(clean),
        "max": max(clean),
        "stdev": statistics.pstdev(clean) if len(clean) > 1 else 0.0,
    }


def fmt(value, digits=2, suffix=""):
    if value is None:
        return "n/a"
    if digits == 0:
        return f"{value:.0f}{suffix}"
    return f"{value:.{digits}f}{suffix}"


def fmt_range(summary, digits=2, suffix=""):
    if summary is None:
        return "n/a"
    return f"{summary['mean']:.{digits}f}{suffix} ({summary['min']:.{digits}f}–{summary['max']:.{digits}f})"


# ---------------------------------------------------------------------------
# Charts
# ---------------------------------------------------------------------------

def font(size, semibold=False):
    path = FONT_SEMIBOLD if semibold else FONT_REGULAR
    try:
        return ImageFont.truetype(path, size)
    except OSError:
        return ImageFont.load_default()


def text_width(draw, text, text_font):
    box = draw.textbbox((0, 0), text, font=text_font)
    return box[2] - box[0]


def draw_title(draw, title, subtitle, width):
    draw.text((60, 36), title, font=font(26, True), fill=COLORS["ink"])
    draw.text((60, 76), subtitle, font=font(14), fill=COLORS["muted"])
    draw.line((60, 106, width - 60, 106), fill=COLORS["grid"], width=1)


def draw_axis(draw, left, top, right, bottom, maximum, step, unit=""):
    body = font(13)
    for value in range(0, maximum + 1, step):
        y = bottom - (value / maximum) * (bottom - top)
        draw.line((left, y, right, y), fill=COLORS["grid"], width=1)
        label = f"{value}{unit}"
        draw.text((left - 12 - text_width(draw, label, body), y - 8), label, font=body,
                  fill=COLORS["muted"])


def draw_bar(draw, x, top, width, height, color, value_text=None):
    if height > 0:
        draw.rounded_rectangle((x, top, x + width, top + height), radius=5, fill=color)
    if value_text:
        body = font(13, True)
        draw.text((x + width / 2 - text_width(draw, value_text, body) / 2, top - 22),
                  value_text, font=body, fill=COLORS["ink"])


def grouped_bar_chart(path, title, subtitle, categories, series, maximum, step,
                      unit="%", height=720, width=1200, note=None):
    """categories: list of str; series: list of (name, color, [values]) with None = n/a."""
    image = Image.new("RGB", (width, height), "white")
    draw = ImageDraw.Draw(image)
    draw_title(draw, title, subtitle, width)

    left, right = 110, width - 60
    top = 190
    bottom = height - (140 if note else 90)
    draw.line((left, bottom, right, bottom), fill=COLORS["axis"], width=2)
    draw_axis(draw, left, top, right, bottom, maximum, step, unit)

    group_width = (right - left) / len(categories)
    bar_width = min(56, (group_width - 40) / max(1, len(series)))
    legend_y = 122
    legend_x = left
    label_font = font(14, True)

    for name, color, _values in series:
        draw.rounded_rectangle((legend_x, legend_y - 8, legend_x + 14, legend_y + 6), radius=3,
                               fill=color)
        draw.text((legend_x + 22, legend_y - 9), name, font=font(13), fill=COLORS["muted"])
        legend_x += 30 + text_width(draw, name, font(13)) + 26

    for index, category in enumerate(categories):
        center = left + group_width * index + group_width / 2
        draw.text((center - text_width(draw, category, label_font) / 2, bottom + 14),
                  category, font=label_font, fill=COLORS["ink"])
        start = center - (len(series) * bar_width) / 2
        for series_index, (_name, color, values) in enumerate(series):
            value = values[index]
            if value is None:
                body = font(13, True)
                text = "n/a"
                draw.text((start + series_index * bar_width + bar_width / 2
                           - text_width(draw, text, body) / 2, bottom - 24),
                          text, font=body, fill=COLORS["muted"])
                continue
            bar_height = (min(value, maximum) / maximum) * (bottom - top)
            x = start + series_index * bar_width
            draw_bar(draw, x + 4, bottom - bar_height, bar_width - 8, bar_height, color,
                     f"{value:.2f}" if unit == "%" else f"{value:.2f}")

    if note:
        draw.text((60, height - 46), note, font=font(12), fill=COLORS["muted"])
    image.save(path)


def validity_and_defects_chart(path, rows):
    width, height = 1200, 620
    image = Image.new("RGB", (width, height), "white")
    draw = ImageDraw.Draw(image)
    draw_title(draw, "Validity and fault detection",
               "Structural validity = valid definitions / generated; defects = controlled defects detected / 6",
               width)

    labels = [RUN_LABELS.get(row["run_id"], row["run_id"]) for row in rows]
    panels = [
        ("Validity rate", [row_metrics(row)["validity_rate"] for row in rows],
         COLORS["validity"], 100),
        ("Defects detected", [row_metrics(row)["defect_rate"] for row in rows],
         COLORS["defects"], 100),
    ]
    panel_width = (width - 180) / 2
    body = font(13)
    label_font = font(13, True)

    for panel_index, (panel_title, values, color, maximum) in enumerate(panels):
        left = 80 + panel_index * (panel_width + 40)
        right = left + panel_width
        top, bottom = 170, height - 110
        draw.text((left, 132), panel_title, font=font(16, True), fill=COLORS["ink"])
        draw.line((left, bottom, right, bottom), fill=COLORS["axis"], width=2)
        for step in range(0, maximum + 1, 20):
            y = bottom - (step / maximum) * (bottom - top)
            draw.line((left, y, right, y), fill=COLORS["grid"], width=1)
            draw.text((left - 10 - text_width(draw, f"{step}%", body), y - 8), f"{step}%",
                      font=body, fill=COLORS["muted"])
        bar_width = (right - left) / len(values) - 18
        for index, value in enumerate(values):
            x = left + 9 + index * (bar_width + 18)
            if value is None:
                draw.text((x, bottom - 24), "n/a", font=label_font, fill=COLORS["muted"])
            else:
                bar_height = (min(value, maximum) / maximum) * (bottom - top)
                draw_bar(draw, x, bottom - bar_height, bar_width, bar_height, color,
                         f"{value:.1f}%")
            draw.text((x + bar_width / 2 - text_width(draw, labels[index], font(11)) / 2,
                       bottom + 12), labels[index], font=font(11), fill=COLORS["ink"])

    image.save(path)


def defect_matrix_chart(path, defect_labels, columns, cells):
    """cells: dict[column_index][defect_index] = True/False/None."""
    width = 1200
    row_height = 58
    height = 210 + row_height * len(defect_labels)
    image = Image.new("RGB", (width, height), "white")
    draw = ImageDraw.Draw(image)
    draw_title(draw, "Controlled defect detection",
               "Did the suite fail because of this defect? Yes = a new failing test after the patch",
               width)

    left, right = 470, width - 60
    top = 160
    column_width = (right - left) / len(columns)
    header_font = font(13, True)
    cell_font = font(18, True)
    label_font = font(13)

    for index, column in enumerate(columns):
        x = left + index * column_width + column_width / 2
        draw.text((x - text_width(draw, column, header_font) / 2, top - 32), column,
                  font=header_font, fill=COLORS["muted"])

    for row_index, label in enumerate(defect_labels):
        y = top + row_index * row_height
        if row_index % 2 == 0:
            draw.rectangle((60, y, right, y + row_height), fill="#fbfcff")
        draw.text((70, y + row_height / 2 - 9), label, font=label_font, fill=COLORS["ink"])
        for column_index in range(len(columns)):
            value = cells[column_index][row_index]
            center_x = left + column_index * column_width + column_width / 2
            center_y = y + row_height / 2
            if value is None:
                text, color, background = "n/a", COLORS["muted"], "#eef2fa"
            elif value:
                text, color, background = "yes", COLORS["good"], "#e4f6ed"
            else:
                text, color, background = "no", COLORS["bad"], "#fce8eb"
            draw.rounded_rectangle((center_x - 28, center_y - 17, center_x + 28, center_y + 17),
                                   radius=8, fill=background)
            draw.text((center_x - text_width(draw, text, font(13, True)) / 2, center_y - 9), text,
                      font=font(13, True), fill=color)

    image.save(path)


def time_chart(path, rows):
    categories = [RUN_LABELS.get(row["run_id"], row["run_id"]) for row in rows]
    generation = [row_metrics(row)["generation_seconds"] for row in rows]
    execution = [row_metrics(row)["execution_seconds"] for row in rows]
    development = [row_metrics(row)["development_seconds"] for row in rows]
    series = [
        ("Generation (s)", COLORS["generation"], generation),
        ("Execution (s)", COLORS["execution"], execution),
        ("Development (s)", COLORS["development"], development),
    ]
    grouped_bar_chart(
        path,
        "Recorded time per run",
        "Manual execution is the full mvn clean verify time; Gemini execution is the request run only",
        categories,
        series,
        maximum=45,
        step=5,
        unit="s",
        note="Generation and development time are n/a for the manual suite: authoring spanned Weeks 2–4 and was not instrumented.",
    )


# ---------------------------------------------------------------------------
# Main
# ---------------------------------------------------------------------------

def main():
    rows = load_experiment()
    defect_rows = load_defect_rows()
    manual_defects = load_manual_defects()

    rows.sort(key=lambda row: (APPROACH_ORDER.index(row["approach"])
                               if row["approach"] in APPROACH_ORDER else 99,
                               row["run_id"]))

    CHART_DIR.mkdir(parents=True, exist_ok=True)
    metrics = {row["run_id"]: row_metrics(row) for row in rows}

    # --- missing values -----------------------------------------------------
    missing = []
    for column in INTEGER_COLUMNS + FLOAT_COLUMNS:
        absent = [row["run_id"] for row in rows if row["numbers"].get(column) is None]
        if absent:
            missing.append((column, absent))
    blank_failures = [row["run_id"] for row in rows if not row["failed_endpoints"]]

    # --- consistency checks -------------------------------------------------
    defects_by_run = {}
    for defect in defect_rows:
        run_id = defect["experiment_run_id"]
        defects_by_run.setdefault(run_id, []).append(defect)

    checks = []

    def add_check(name, ok, detail):
        checks.append((name, ok, detail))

    for row in rows:
        numbers = row["numbers"]
        run_id = row["run_id"]
        add_check(
            "generated = valid + invalid",
            numbers["valid_tests"] + numbers["invalid_tests"] == numbers["tests_generated"],
            f"{run_id}: {numbers['valid_tests']:.0f} + {numbers['invalid_tests']:.0f} = "
            f"{numbers['valid_tests'] + numbers['invalid_tests']:.0f}, generated "
            f"{numbers['tests_generated']:.0f}",
        )
        add_check(
            "generated = schema-valid + schema-invalid + unsupported",
            numbers["schema_valid_count"] + numbers["schema_invalid_count"]
            + numbers["unsupported_count"] == numbers["tests_generated"],
            f"{run_id}: {numbers['schema_valid_count']:.0f} + "
            f"{numbers['schema_invalid_count']:.0f} + {numbers['unsupported_count']:.0f}",
        )
        add_check(
            "approved = valid",
            numbers["approved_tests"] == numbers["valid_tests"],
            f"{run_id}: approved {numbers['approved_tests']:.0f}, valid {numbers['valid_tests']:.0f}",
        )
        add_check(
            "executed = passed + failed + invalid + error",
            numbers["passed"] + numbers["failed"] + numbers["execution_invalid"]
            + numbers["execution_error"] == numbers["approved_tests"],
            f"{run_id}: {numbers['passed']:.0f} + {numbers['failed']:.0f} + "
            f"{numbers['execution_invalid']:.0f} + {numbers['execution_error']:.0f} = "
            f"{numbers['passed'] + numbers['failed'] + numbers['execution_invalid'] + numbers['execution_error']:.0f}",
        )
        if run_id in defects_by_run:
            detected = sum(1 for defect in defects_by_run[run_id]
                           if defect["detected"].strip().upper() == "YES")
            add_check(
                "defects_detected matches defect detail",
                detected == numbers["defects_detected"],
                f"{run_id}: detail {detected}, CSV {numbers['defects_detected']:.0f}",
            )
            add_check(
                "six defect rows per run",
                len(defects_by_run[run_id]) == 6,
                f"{run_id}: {len(defects_by_run[run_id])} rows",
            )
        if numbers["generation_seconds"] is not None and numbers["development_seconds"] is not None:
            add_check(
                "development >= generation",
                numbers["development_seconds"] >= numbers["generation_seconds"],
                f"{run_id}: development {numbers['development_seconds']:.2f}s, "
                f"generation {numbers['generation_seconds']:.2f}s",
            )

    # --- aggregates ---------------------------------------------------------
    metric_names = [
        ("line_coverage", "Line coverage", "%"),
        ("branch_coverage", "Branch coverage", "%"),
        ("mutation_score", "Mutation score", "%"),
        ("validity_rate", "Validity rate", "%"),
        ("pass_rate", "Pass rate", "%"),
        ("defect_rate", "Defect detection", "%"),
        ("generation_seconds", "Generation time", "s"),
        ("execution_seconds", "Execution time", "s"),
        ("development_seconds", "Development time", "s"),
    ]
    approaches = []
    for approach in APPROACH_ORDER:
        group = [row for row in rows if row["approach"] == approach]
        if not group:
            continue
        approaches.append((approach, group))

    aggregates = {}
    for approach, group in approaches:
        aggregates[approach] = {
            name: summarize([metrics[row["run_id"]][name] for row in group])
            for name, _label, _unit in metric_names
        }

    # --- outliers -----------------------------------------------------------
    outliers = []
    spreads = []
    for approach, group in approaches:
        if len(group) < 3:
            continue
        for name, label, _unit in metric_names:
            values = [metrics[row["run_id"]][name] for row in group]
            summary = aggregates[approach][name]
            if summary is None:
                continue
            spreads.append((summary["max"] - summary["min"], label, approach, summary))
            for row in group:
                value = metrics[row["run_id"]][name]
                if value is None:
                    continue
                if abs(value - summary["mean"]) > 2 * summary["stdev"] and summary["stdev"] > 0:
                    outliers.append((label, approach, row["run_id"], value, summary))

    spreads.sort(reverse=True)

    # --- charts -------------------------------------------------------------
    category_rows = rows
    categories = [RUN_LABELS.get(row["run_id"], row["run_id"]) for row in category_rows]
    coverage_series = [
        ("Line coverage", COLORS["line"],
         [metrics[row["run_id"]]["line_coverage"] for row in category_rows]),
        ("Branch coverage", COLORS["branch"],
         [metrics[row["run_id"]]["branch_coverage"] for row in category_rows]),
        ("Mutation score", COLORS["mutation"],
         [metrics[row["run_id"]]["mutation_score"] for row in category_rows]),
    ]
    grouped_bar_chart(
        CHART_DIR / "coverage-mutation.png",
        "Coverage and mutation score",
        "Percentage per run; mutation score is only measured for the manual (JUnit) suite",
        categories,
        coverage_series,
        maximum=100,
        step=20,
        unit="%",
        note="Gemini mutation score is n/a: PIT mutates Java classes and needs JUnit tests, not HTTP definitions.",
    )

    validity_and_defects_chart(CHART_DIR / "validity-and-defects.png", rows)

    columns = ["Manual"] + [RUN_LABELS.get(row["run_id"], row["run_id"])
                            for row in rows if row["approach"] == "CLOUD_AI"]
    ai_runs = [row for row in rows if row["approach"] == "CLOUD_AI"]
    defect_labels = []
    matrix = {}
    if defect_rows:
        order = []
        for defect in defect_rows:
            if defect["defect"] not in order:
                order.append(defect["defect"])
        labels_by_patch = {defect["defect"]: defect["description"] for defect in defect_rows}
        for patch in order:
            number = patch.split("-")[0]
            description = labels_by_patch.get(patch, patch)
            defect_labels.append(f"{number}. {description}")

        matrix[0] = [manual_defects.get(patch) for patch in order]
        for column_index, row in enumerate(ai_runs, start=1):
            by_patch = {defect["defect"]: defect["detected"].strip().upper() == "YES"
                        for defect in defects_by_run.get(row["run_id"], [])}
            matrix[column_index] = [by_patch.get(patch) for patch in order]

    defect_matrix_chart(CHART_DIR / "defect-detection-matrix.png", defect_labels, columns, matrix)
    time_chart(CHART_DIR / "time-by-run.png", rows)

    # --- markdown -----------------------------------------------------------
    lines = []
    add = lines.append

    add("# Week 15 summary — manual vs Gemini")
    add("")
    add("Generated by `scripts/analyze-experiment.py` from "
        "[`experiment.csv`](experiment.csv), [`experiment-defects.csv`](experiment-defects.csv) "
        "and [`defect-detection.md`](defect-detection.md). The script only reads those files; "
        "the data was not changed.")
    add("")
    add("## Data quality")
    add("")
    add("### Missing or blank values")
    add("")
    if missing:
        add("| Column | Rows |")
        add("|--------|------|")
        for column, absent in missing:
            add(f"| `{column}` | {', '.join(absent)} |")
    else:
        add("No missing values in the required columns.")
    add("")
    add(f"`failed_endpoints` is blank for {len(blank_failures)} of {len(rows)} rows, which means "
        "no endpoint failed during generation (not a missing metric). `NA` marks a metric that was "
        "not measured, not a zero. The manual row records `generation_seconds = 0` because there "
        "is no AI generation step; the summary shows it as n/a.")
    add("")
    add("### Consistency checks")
    add("")
    add("| Check | Result | Detail |")
    add("|-------|--------|--------|")
    for name, ok, detail in checks:
        add(f"| {name} | {'PASS' if ok else 'FAIL'} | {detail} |")
    add("")

    add("## Runs")
    add("")
    add("| Run | Approach | Model | Prompt | Generated | Valid | Invalid | Approved | Passed | Failed | Line | Branch | Mutation | Defects |")
    add("|-----|----------|-------|--------|----------:|------:|--------:|---------:|-------:|-------:|-----:|-------:|---------:|--------:|")
    for row in rows:
        numbers = row["numbers"]
        metric = metrics[row["run_id"]]
        add(
            f"| {row['run_id']} | {row['approach']} | {row['model_name']} | "
            f"{row['prompt_version']} | {numbers['tests_generated']:.0f} | "
            f"{numbers['valid_tests']:.0f} | {numbers['invalid_tests']:.0f} | "
            f"{numbers['approved_tests']:.0f} | {numbers['passed']:.0f} | "
            f"{numbers['failed']:.0f} | {fmt(metric['line_coverage'])} | "
            f"{fmt(metric['branch_coverage'])} | {fmt(metric['mutation_score'])} | "
            f"{numbers['defects_detected']:.0f}/6 |"
        )
    add("")

    add("## Per-approach summary (mean and range)")
    add("")
    add("Mean and minimum–maximum across the runs of each approach. Manual has n = 1, so its "
        "range is a single value.")
    add("")
    header = "| Metric | " + " | ".join(APPROACH_LABELS.get(approach, approach) for approach, _ in approaches) + " |"
    add(header)
    add("|--------|" + "|".join([":---:" for _ in approaches]) + "|")
    for name, label, unit in metric_names:
        cells = []
        for approach, group in approaches:
            summary = aggregates[approach][name]
            cells.append(fmt_range(summary, suffix=unit))
        add(f"| {label} | " + " | ".join(cells) + " |")
    add("")
    add("Notes: the validity rate is `valid_tests / tests_generated`; the pass rate is "
        "`passed / approved_tests`; defect detection is `defects_detected / 6`. Manual validity "
        "and pass rate are 100% by construction (the hand-written suite compiles and passes); "
        "the Gemini values come from the validation engine and the execution engine. The manual "
        "execution time is the full `mvn clean verify` wall time, while the Gemini execution "
        "time is the execution engine's request run, so execution time is not directly "
        "comparable.")
    add("")

    add("## Outliers and spread")
    add("")
    if outliers:
        add("| Metric | Approach | Run | Value | Mean ± 2σ |")
        add("|--------|----------|-----|------:|-----------|")
        for label, approach, run_id, value, summary in outliers:
            add(f"| {label} | {approach} | {run_id} | {value:.2f} | "
                f"{summary['mean']:.2f} ± {2 * summary['stdev']:.2f} |")
    else:
        add("No run exceeds the 2σ threshold for any metric, so there is no statistical outlier "
            "in the three Gemini runs. With n = 3 this test has very little power; the table "
            "below reports the actual spread instead.")
    add("")
    if spreads:
        add("Largest run-to-run spreads in the Gemini approach:")
        add("")
        add("| Metric | Spread | Mean | Min | Max |")
        add("|--------|-------:|-----:|----:|----:|")
        for spread, label, approach, summary in spreads[:5]:
            add(f"| {label} | {spread:.2f} | {summary['mean']:.2f} | {summary['min']:.2f} | "
                f"{summary['max']:.2f} |")
        add("")
    add("Run 3 generated two more definitions than runs 1 and 2 and one more duplicate, which "
        "explains its slightly lower validity rate and the small coverage differences.")
    add("")

    add("## Defect detection matrix")
    add("")
    if defect_labels:
        add("| Defect | " + " | ".join(columns) + " |")
        add("|--------|" + "|".join([":---:" for _ in columns]) + "|")
        for defect_index, label in enumerate(defect_labels):
            cells = []
            for column_index in range(len(columns)):
                value = matrix[column_index][defect_index]
                cells.append("n/a" if value is None else ("yes" if value else "no"))
            add(f"| {label} | " + " | ".join(cells) + " |")
    else:
        add("No defect detail rows found.")
    add("")

    add("## Charts")
    add("")
    add("![Coverage and mutation score](charts/coverage-mutation.png)")
    add("")
    add("![Validity and defect detection](charts/validity-and-defects.png)")
    add("")
    add("![Defect detection matrix](charts/defect-detection-matrix.png)")
    add("")
    add("![Recorded time per run](charts/time-by-run.png)")
    add("")

    add("## How to reproduce")
    add("")
    add("```bash")
    add("python scripts/analyze-experiment.py")
    add("```")
    add("")
    add("The script checks that the sums in the CSV agree with each other and that "
        "`defects_detected` matches the per-defect detail. If a check fails, the summary is "
        "still written but the failed row is marked FAIL.")
    add("")

    SUMMARY_PATH.write_text("\n".join(lines), encoding="utf-8")

    failed_checks = [name for name, ok, _detail in checks if not ok]
    print(f"Wrote {SUMMARY_PATH.relative_to(ROOT)}")
    print(f"Charts: {', '.join(sorted(path.name for path in CHART_DIR.glob('*.png')))}")
    print(f"Consistency checks: {len(checks) - len(failed_checks)}/{len(checks)} passed")
    if failed_checks:
        print("FAILED: " + ", ".join(failed_checks))
        return 1
    if len(rows) < 2:
        print("Only one data row; aggregates are trivial.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
