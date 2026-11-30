import os
import sys
from analyzers.java_model import parse_project
from analyzers.loc_handler import count_sloc
from analyzers.structural_handler import (
    cognitive_complexity,
    cyclomatic,
    is_data_class,
    _is_trivial_accessor,
)

DEFAULT_RUNS = [
    "run_claude_sonnet_55",
    "run_deepseek_v41_flash",
    "run_gemini3.8-flash",
    "run_gemini_4_hydrogen",
    "run_gemini-3.5-flash-lite",
]


def inspect_iteration(run_dir: str, iteration: int = 22, top_n: int = 10):
    iter_dir = os.path.join("experiments", run_dir, f"iteration_{iteration:02d}")
    if not os.path.isdir(iter_dir):
        print(f"[!] Не знайдено директорію: {iter_dir}")
        return

    errors = []
    classes = [c for c in parse_project(iter_dir, errors) if not c.is_test]

    rows = []
    all_cog = []
    for c in classes:
        if c.kind != "class" or is_data_class(c):
            continue
        for m in c.methods:
            if (
                not m.has_body
                or getattr(m, "is_constructor", False)
                or _is_trivial_accessor(m, c.fields)
            ):
                continue
            cg = cognitive_complexity(m.node)
            cc = cyclomatic(m.node)
            sloc = max(1, count_sloc(m.source))
            all_cog.append(cg)
            rows.append((cg, cc, sloc, f"{c.name}.{m.name}", os.path.relpath(c.file, iter_dir)))

    rows.sort(key=lambda r: (r[0], r[2]), reverse=True)
    avg_cog = round(sum(all_cog) / len(all_cog), 2) if all_cog else 0.0
    god_count = sum(1 for x in all_cog if x > 15)
    max_cog = max(all_cog, default=0)

    print("=" * 92)
    print(f"{run_dir} | iteration_{iteration:02d} | avg_cog={avg_cog} | max_cog={max_cog} | god_methods(>15)={god_count}")
    print("-" * 92)
    print(f"{'#':>2}  {'Cog':>4}  {'CC':>3}  {'SLOC':>4}  {'Метод':<48}  Файл")
    for idx, (cg, cc, sloc, name, rel_path) in enumerate(rows[:top_n], 1):
        flag = "*" if cg > 15 else " "
        print(f"{idx:>2}{flag} {cg:>4}  {cc:>3}  {sloc:>4}  {name:<48}  {rel_path}")
    print()


if __name__ == "__main__":
    runs = [sys.argv[1]] if len(sys.argv) > 1 else DEFAULT_RUNS
    iteration = int(sys.argv[2]) if len(sys.argv) > 2 else 22
    top_n = int(sys.argv[3]) if len(sys.argv) > 3 else 10

    for run in runs:
        inspect_iteration(run, iteration=iteration, top_n=top_n)
