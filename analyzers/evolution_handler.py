import os
import difflib
from analyzers.base import MetricHandler
from core.prompt_builder import read_directory_files


# Measure graph drift: removing/rewiring existing edges weighs more than normal growth
def _arch_drift(prev_edges: set, curr_edges: set, prev_nodes: set) -> float:
    if not prev_edges and not curr_edges:
        return 0.0
    kept = len(prev_edges & curr_edges)
    removed = len(prev_edges - curr_edges)
    added = curr_edges - prev_edges
    rewired = sum(1 for u, v in added if u in prev_nodes and v in prev_nodes)
    growth = len(added) - rewired
    weighted_diff = removed + rewired + 0.25 * growth
    denom = kept + weighted_diff
    return round(weighted_diff / denom, 3) if denom else 0.0


# Strip empty lines and trailing whitespace so minor formatting does not skew the diff
def _norm_lines(text: str) -> list[str]:
    return [line.rstrip() for line in text.splitlines() if line.strip()]


_EMPTY_EVO = {
    "change_locality_pct": None, "files_changed_pct": None,
    "package_locality_pct": None, "lines_added": None,
    "lines_removed": None, "lines_churn": None,
    "architectural_drift": None, "package_drift": None,
    "evolution_stability": None,
}


class EvolutionMetricHandler(MetricHandler):
    def process(self, context: dict):
        m = context["metrics"]
        prev_dir = context.get("previous_dir")
        curr_dir = context["current_dir"]
        curr_edges = context.get("dep_edges", set())
        curr_nodes = context.get("dep_nodes", set())
        curr_pkg = context.get("pkg_edges", set())
        curr_pkg_nodes = context.get("pkg_nodes", set())

        state = context.setdefault("shared_state", {})
        prev_state = state.get("prev")

        # If generation was truncated or JSON failed to parse, files are copied from the previous step;
        # do not count them as "zero drift".
        if m.get("build_status") in ("TRUNCATED", "PARSE_ERROR"):
            m.update(_EMPTY_EVO)
            return

        # Update baseline graph state only when the current iteration has valid classes
        if curr_nodes or prev_state is None:
            state["prev"] = {
                "edges": curr_edges,
                "nodes": curr_nodes,
                "pkg": curr_pkg,
                "pkg_nodes": curr_pkg_nodes,
            }

        # Nothing to compare against on the first iteration
        if not prev_dir or not os.path.exists(prev_dir):
            m.update(_EMPTY_EVO)
            return

        prev_files = read_directory_files(prev_dir)
        curr_files = read_directory_files(curr_dir)
        keys = set(prev_files) | set(curr_files)

        added_l = removed_l = 0
        modified = created = deleted = 0
        stable_lines = prev_total = 0
        touched_prev_pkgs, prev_pkgs = set(), set()

        # Count added, removed, and unchanged lines per file between iterations
        for k in keys:
            pkg = os.path.dirname(k)
            old = _norm_lines(prev_files.get(k, ""))
            new = _norm_lines(curr_files.get(k, ""))
            if k in prev_files:
                prev_pkgs.add(pkg)
                prev_total += len(old)
            if k not in prev_files:
                created += 1
                added_l += len(new)
            elif k not in curr_files:
                deleted += 1
                removed_l += len(old)
                touched_prev_pkgs.add(pkg)
            elif old != new:
                modified += 1
                touched_prev_pkgs.add(pkg)
                sm = difflib.SequenceMatcher(None, old, new, autojunk=False)
                for tag, i1, i2, j1, j2 in sm.get_opcodes():
                    if tag in ("replace", "delete"):
                        removed_l += i2 - i1
                    if tag in ("replace", "insert"):
                        added_l += j2 - j1
                    if tag == "equal":
                        stable_lines += i2 - i1
            else:
                stable_lines += len(old)

        prev_files_count = max(1, len(prev_files))
        changed_existing = modified + deleted

        # Fraction of previous files that did not need to be rewritten
        m["change_locality_pct"] = round((1 - changed_existing / prev_files_count) * 100, 2)
        m["files_changed_pct"] = round(changed_existing / prev_files_count * 100, 2)
        m["package_locality_pct"] = round(
            (1 - len(touched_prev_pkgs) / max(1, len(prev_pkgs))) * 100, 2
        )
        m["lines_added"], m["lines_removed"] = added_l, removed_l
        m["lines_churn"] = added_l + removed_l

        # prev_total == stable_lines + removed_l; penalize new code more softly (0.35) since the project is expected to grow
        denom_lines = prev_total + 0.35 * added_l
        m["evolution_stability"] = round(stable_lines / denom_lines, 3) if denom_lines else None

        if prev_state and curr_nodes:
            m["architectural_drift"] = _arch_drift(
                prev_state["edges"], curr_edges, prev_state["nodes"]
            )
            m["package_drift"] = _arch_drift(
                prev_state["pkg"], curr_pkg, prev_state["pkg_nodes"]
            )
        else:
            m["architectural_drift"] = m["package_drift"] = None
