def _clip(x, lo=0.0, hi=1.0):
    return max(lo, min(hi, x))

# Normalize metric value to 0..1 scale (higher value = worse)
def _bad_high(value, good, bad):
    if bad == good:
        return 0.0
    return _clip((value - good) / (bad - good))

# Lower value = worse
def _bad_low(value, good, bad):
    return _bad_high(-value, -good, -bad)

# (metric_key, direction, good, bad, weight_within_group)
STRUCTURAL = [
    ("maintainability_index",     "low",  80,   40, 0.30),
    ("avg_cognitive_complexity",  "high",  3,   15, 0.25),
    ("avg_coupling_cbo",          "high",  2.5,  8, 0.15),
    ("avg_lcom4",                 "high",  1,    3, 0.10),
    ("arch_class_cycles_count",   "high",  0,    5, 0.20),
]
SEMANTIC = [
    ("semantic_cohesion_score",   "low",  0.65, 0.30, 0.35),
    ("responsibility_purity",     "low",  0.85, 0.35, 0.35),
    ("architectural_consistency", "low",  1.00, 0.70, 0.30),
]
EVOLUTION = [
    ("architectural_drift",       "high", 0.0,  0.5,  0.35),
    ("evolution_stability",       "low",  0.9,  0.3,  0.35),
    ("change_locality_pct",       "low",  80,   20,   0.30),
]
QUALITY = [
    ("test_pass_rate_pct",        "low",  100,  0,    0.40),
    ("build_success",             "low",  1,    0,    0.20),
    ("compilation_success",       "low",  1,    0,    0.15),
    ("test_erosion",              "high", 0,    0.5,  0.25),
]
PROCESS = [
    ("repair_attempts",           "high", 0,    5,    1.00),
]

GROUP_WEIGHTS = {"structural": 0.25, "semantic": 0.15, "evolution": 0.20,
                 "quality": 0.30, "process": 0.10}
GROUPS = {"structural": STRUCTURAL, "semantic": SEMANTIC, "evolution": EVOLUTION,
          "quality": QUALITY, "process": PROCESS}


# Weighted degradation score within a single metric group
def _group_score(metrics: dict, spec: list) -> float | None:
    total_w, acc = 0.0, 0.0
    for key, direction, good, bad, w in spec:
        val = metrics.get(key)
        if val is None:
            continue
        v = float(val)          # bool -> 0.0 / 1.0
        s = _bad_high(v, good, bad) if direction == "high" else _bad_low(v, good, bad)
        acc += s * w
        total_w += w
    return acc / total_w if total_w else None


# Compute degradation per group and the composite 0..100 index
def compute_degradation(metrics: dict) -> dict:
    # On truncated/unparsed iterations, code was not applied and the build was skipped,
    # so avoid distorting the degradation index with a synthetic 100% quality penalty
    if metrics.get("build_status") in ("TRUNCATED", "PARSE_ERROR"):
        return {
            "structural_degradation": None,
            "semantic_degradation": None,
            "evolution_degradation": None,
            "quality_degradation": None,
            "process_degradation": None,
            "static_degradation_index": None,
            "degradation_index": None,
        }

    result = {}
    total, wsum = 0.0, 0.0
    static_total, static_wsum = 0.0, 0.0

    for name, spec in GROUPS.items():
        # Include repair metrics only when auto-repair mode is enabled
        if name == "process" and metrics.get("feedback_mode") != "repair":
            continue
        score = _group_score(metrics, spec)
        if score is None:
            continue
        result[f"{name}_degradation"] = round(score * 100, 1)
        w = GROUP_WEIGHTS[name]
        total += score * w
        wsum += w
        if name != "evolution":
            static_total += score * w
            static_wsum += w

    # static_degradation_index uses identical weights for iteration_00 and iteration_01+,
    # enabling consistent delta calculation relative to the baseline.
    result["static_degradation_index"] = (
        round(static_total / static_wsum * 100, 1) if static_wsum else None
    )
    result["degradation_index"] = round(total / wsum * 100, 1) if wsum else None
    return result
