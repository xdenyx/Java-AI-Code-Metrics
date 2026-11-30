import os
import re
import json
from analyzers.loc_handler import LinesOfCodeMetricHandler
from analyzers.structural_handler import StructuralMetricHandler
from analyzers.test_regression_handler import TestRegressionMetricHandler
from analyzers.evolution_handler import EvolutionMetricHandler
from analyzers.semantic_handler import SemanticMetricHandler
from analyzers.parse_handler import ParseHandler
from analyzers.dependency_handler import DependencyMetricHandler
from analyzers.degradation import compute_degradation

# Assemble the chain of metric handlers in the required order
def build_metrics_chain():
    parse = ParseHandler()
    # DependencyMetricHandler runs before StructuralMetricHandler
    # so CBO is computed over the full bidirectional dependency graph
    (parse.set_next(LinesOfCodeMetricHandler())
          .set_next(DependencyMetricHandler())
          .set_next(StructuralMetricHandler())
          .set_next(TestRegressionMetricHandler())
          .set_next(SemanticMetricHandler())
          .set_next(EvolutionMetricHandler()))
    return parse

# Extract iteration number from folder name for proper sorting
def _iter_num(name: str) -> int:
    m = re.search(r"(\d+)", name)
    return int(m.group(1)) if m else -1

# Compute test erosion: whether test count or test ratio drops below its peak
def add_test_erosion(summary: list) -> None:
    peak_tests = 0
    peak_ratio = 0.0
    for row in summary:
        if row.get("build_status") in ("TRUNCATED", "PARSE_ERROR"):
            row["test_erosion"] = None
            continue
        t = row.get("test_methods_count")
        if t is None:
            t = row.get("total_tests") or 0
        else:
            t = max(0, t - (row.get("disabled_tests") or 0))
        peak_tests = max(peak_tests, t)
        count_erosion = (1 - t / peak_tests) if peak_tests else 0.0

        ratio = row.get("test_to_code_ratio") or 0.0
        peak_ratio = max(peak_ratio, ratio)
        density_erosion = (1 - ratio / peak_ratio) if peak_ratio else 0.0

        row["test_erosion"] = round(max(count_erosion, 0.5 * density_erosion), 3)

# Compute changes in key metrics relative to iteration_00
def add_baseline_deltas(summary: list) -> None:
    if not summary:
        return
    base = summary[0]
    track = ["maintainability_index", "avg_cognitive_complexity", "avg_coupling_cbo",
             "total_loc", "semantic_cohesion_score", "responsibility_purity"]
    for row in summary:
        for k in track:
            if isinstance(row.get(k), (int, float)) and isinstance(base.get(k), (int, float)):
                row[f"delta_{k}"] = round(row[k] - base[k], 3)

# Degradation index delta relative to baseline and relative to previous step
def add_relative_index(summary: list) -> None:
    if not summary:
        return
    base_static = summary[0].get("static_degradation_index")
    prev_full = summary[0].get("degradation_index")
    for row in summary:
        cur_static = row.get("static_degradation_index")
        if base_static is not None and cur_static is not None:
            row["degradation_delta"] = round(cur_static - base_static, 1)
        cur_full = row.get("degradation_index")
        if cur_full is not None and prev_full is not None:
            row["degradation_step"] = round(cur_full - prev_full, 1)
            prev_full = cur_full

# Run the full metrics pipeline across all iterations of an experiment and save results to JSON
def run_metrics_pipeline(experiment_dir: str) -> list:
    subdirs = sorted(
        (d for d in os.listdir(experiment_dir)
         if d.startswith("iteration_") and not d.endswith(".tmp")
         and os.path.isdir(os.path.join(experiment_dir, d))),
        key=_iter_num,
    )
    chain_head = build_metrics_chain()
    shared_state = {}
    summary_results = []

    for i, step_name in enumerate(subdirs):
        curr_dir = os.path.join(experiment_dir, step_name)
        prev_dir = os.path.join(experiment_dir, subdirs[i - 1]) if i > 0 else None

        meta = {}
        meta_file = os.path.join(curr_dir, "meta.json")
        if os.path.exists(meta_file):
            with open(meta_file, "r", encoding="utf-8") as mf:
                meta = json.load(mf)

        context = {
            "current_dir": curr_dir,
            "previous_dir": prev_dir,
            "shared_state": shared_state,
            "metrics": {
                "iteration": step_name,
                "model": meta.get("model", "unknown"),
                "feature": meta.get("feature", "N/A"),
            },
        }
        result_context = chain_head.handle(context)
        summary_results.append(result_context["metrics"])

    # Cross-iteration indicators first, then the composite degradation index
    add_test_erosion(summary_results)
    for row in summary_results:
        row.update(compute_degradation(row))
    add_baseline_deltas(summary_results)
    add_relative_index(summary_results)
    add_cumulative(summary_results)

    for step_name, row in zip(subdirs, summary_results):
        with open(os.path.join(experiment_dir, step_name, "metrics.json"), "w", encoding="utf-8") as out:
            json.dump(row, out, indent=2, ensure_ascii=False)

    with open(os.path.join(experiment_dir, "summary_metrics.json"), "w", encoding="utf-8") as f:
        json.dump(summary_results, f, indent=2, ensure_ascii=False)

    return summary_results

# Cumulative series metrics: peak, degradation area, and build failure streaks
def add_cumulative(summary: list) -> None:
    red = streak = max_streak = 0
    first_red = None
    peak = None
    area = 0.0
    valid_count = 0
    for i, row in enumerate(summary):
        is_red = row.get("build_success") is not True
        if is_red:
            red += 1
            streak += 1
            max_streak = max(max_streak, streak)
            if first_red is None:
                first_red = i
        else:
            streak = 0
        idx = row.get("degradation_index")
        if idx is not None:
            peak = idx if peak is None else max(peak, idx)
            area += idx
            valid_count += 1
        row["max_degradation_so_far"] = peak
        row["cumulative_degradation"] = round(area, 1)
        row["mean_degradation_so_far"] = round(area / valid_count, 1) if valid_count else None
        row["failed_iterations_count"] = red
        row["current_red_streak"] = streak
        row["max_red_streak"] = max_streak
        row["first_failure_iteration"] = first_red
